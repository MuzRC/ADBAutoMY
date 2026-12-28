package com.muzrc.adbautomy.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.muzrc.adbautomy.data.AppConstants
import com.muzrc.adbautomy.data.LogLevel
import com.muzrc.adbautomy.data.PrefsManager
import java.net.Inet4Address

enum class AdbToggleResult {
    ALREADY_ENABLED,
    ENABLED_NOW,
    DISABLED_NOW,
    ALREADY_DISABLED,
    SKIPPED_AUTO_OFF,
    SKIPPED_PAUSED,
    SKIPPED_NO_WIFI,
    SKIPPED_UNSUPPORTED_ANDROID,
    MISSING_PERMISSION,
    FAILED
}

enum class ShizukuTriggerResult {
    SENT,
    SKIPPED_DISABLED,
    SKIPPED_NOT_INSTALLED,
    SKIPPED_NO_TOKEN,
    SKIPPED_PAUSED,
    SKIPPED_NO_WIFI,
    SKIPPED_ADB_OFF,
    SKIPPED_COOLDOWN,
    FAILED
}

object AdbHelper {

    fun isWirelessDebuggingSupported(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isNotificationPermissionGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isDevGuardInstalled(context: Context): Boolean =
        isPackageInstalled(context, AppConstants.DEVGUARD_PACKAGE)

    fun isShizukuInstalled(context: Context): Boolean =
        isPackageInstalled(context, AppConstants.SHIZUKU_PACKAGE)

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun isWifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun getLocalWifiIpv4(context: Context, specificNetwork: Network? = null): String? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val targetNetwork = specificNetwork ?: cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(targetNetwork) ?: return null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null

        val linkProps = cm.getLinkProperties(targetNetwork) ?: return null
        for (linkAddr in linkProps.linkAddresses) {
            val addr = linkAddr.address
            if (addr is Inet4Address && !addr.isLoopbackAddress) {
                return addr.hostAddress
            }
        }
        return null
    }

    fun isAdbWifiEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(
                context.contentResolver,
                AppConstants.SETTING_ADB_WIFI_ENABLED,
                0
            ) == 1
        }.getOrDefault(false)
    }

    fun setAdbWifiEnabled(
        context: Context,
        enabled: Boolean,
        prefs: PrefsManager? = null,
        triggerLabel: String = ""
    ): AdbToggleResult {
        if (!isWirelessDebuggingSupported()) {
            prefs?.appendLog(
                LogLevel.WARN,
                "Wireless Debugging asli memerlukan Android 11 ke atas."
            )
            return AdbToggleResult.SKIPPED_UNSUPPORTED_ANDROID
        }

        if (!hasWriteSecureSettings(context)) {
            prefs?.appendLog(
                LogLevel.WARN,
                "Izin WRITE_SECURE_SETTINGS belum diberikan melalui ADB."
            )
            return AdbToggleResult.MISSING_PERMISSION
        }

        if (enabled && !isWifiConnected(context)) {
            return AdbToggleResult.SKIPPED_NO_WIFI
        }

        val current = isAdbWifiEnabled(context)
        if (enabled && current) return AdbToggleResult.ALREADY_ENABLED
        if (!enabled && !current) return AdbToggleResult.ALREADY_DISABLED

        return try {
            val ok = Settings.Global.putInt(
                context.contentResolver,
                AppConstants.SETTING_ADB_WIFI_ENABLED,
                if (enabled) 1 else 0
            )
            if (ok) {
                if (enabled) {
                    val suffix = if (triggerLabel.isNotBlank()) " ($triggerLabel)" else ""
                    prefs?.appendLog(
                        LogLevel.SUCCESS,
                        "Wireless Debugging dihidupkan secara automatik$suffix."
                    )
                    AdbToggleResult.ENABLED_NOW
                } else {
                    val suffix = if (triggerLabel.isNotBlank()) " ($triggerLabel)" else ""
                    prefs?.appendLog(
                        LogLevel.INFO,
                        "Wireless Debugging dimatikan$suffix."
                    )
                    AdbToggleResult.DISABLED_NOW
                }
            } else {
                prefs?.appendLog(
                    LogLevel.WARN,
                    "Sistem menolak perubahan status Wireless Debugging."
                )
                AdbToggleResult.FAILED
            }
        } catch (se: SecurityException) {
            prefs?.appendLog(
                LogLevel.WARN,
                "Sekatan keselamatan: pastikan izin WRITE_SECURE_SETTINGS telah digrant."
            )
            AdbToggleResult.MISSING_PERMISSION
        } catch (e: Exception) {
            prefs?.appendLog(
                LogLevel.WARN,
                "Ralat menukar Wireless Debugging: ${e.message ?: e.javaClass.simpleName}"
            )
            AdbToggleResult.FAILED
        }
    }

    fun evaluateAutoEnable(
        context: Context,
        prefs: PrefsManager,
        triggerLabel: String
    ): AdbToggleResult {
        if (!prefs.autoEnableOnWifi) {
            return AdbToggleResult.SKIPPED_AUTO_OFF
        }
        if (prefs.isPausedNow()) {
            val minsLeft = ((prefs.remainingPauseSeconds() + 59) / 60).coerceAtLeast(1)
            val reason = prefs.pauseReason.ifBlank { "Mod Jeda" }
            prefs.appendLog(
                LogLevel.DEVGUARD,
                "Auto-On dilangkau ($reason • baki ~$minsLeft min)."
            )
            return AdbToggleResult.SKIPPED_PAUSED
        }
        if (!isWifiConnected(context)) {
            return AdbToggleResult.SKIPPED_NO_WIFI
        }
        return setAdbWifiEnabled(
            context = context,
            enabled = true,
            prefs = prefs,
            triggerLabel = triggerLabel
        )
    }

    fun sendShizukuStartBroadcast(
        context: Context,
        prefs: PrefsManager,
        triggerLabel: String = "",
        force: Boolean = false,
        bypassCooldown: Boolean = false
    ): ShizukuTriggerResult {
        if (!force) {
            if (!prefs.autoStartShizuku) {
                return ShizukuTriggerResult.SKIPPED_DISABLED
            }
            if (prefs.isPausedNow()) {
                return ShizukuTriggerResult.SKIPPED_PAUSED
            }
            if (!bypassCooldown) {
                val elapsed = System.currentTimeMillis() - prefs.lastShizukuTriggerMs
                if (elapsed in 0L until AppConstants.SHIZUKU_AUTO_START_COOLDOWN_MS) {
                    return ShizukuTriggerResult.SKIPPED_COOLDOWN
                }
            }
        }

        if (!isShizukuInstalled(context)) {
            if (force) {
                prefs.appendLog(
                    LogLevel.WARN,
                    "Shizuku (${AppConstants.SHIZUKU_PACKAGE}) tidak ditemui pada peranti ini."
                )
            }
            return ShizukuTriggerResult.SKIPPED_NOT_INSTALLED
        }

        val token = prefs.shizukuAuthToken.trim()
        if (token.isBlank()) {
            prefs.appendLog(
                LogLevel.WARN,
                "Token auth Shizuku kosong — tampal token daripada Shizuku → Intents → Start."
            )
            return ShizukuTriggerResult.SKIPPED_NO_TOKEN
        }

        return try {
            val sourceTag = buildShizukuSourceTag(triggerLabel)
            val intent = Intent(AppConstants.SHIZUKU_ACTION_START).apply {
                setPackage(AppConstants.SHIZUKU_PACKAGE)
                putExtra(AppConstants.SHIZUKU_EXTRA_AUTH, token)
                putExtra(AppConstants.SHIZUKU_EXTRA_SOURCE, sourceTag)
            }
            context.sendBroadcast(intent)
            prefs.lastShizukuTriggerMs = System.currentTimeMillis()
            val wifiAndAdbReady = isWifiConnected(context) && isAdbWifiEnabled(context)
            val modeTag = if (wifiAndAdbReady) "Wi-Fi ADB" else "Mod TCP/Offline"
            val suffix = if (triggerLabel.isNotBlank()) {
                " ($triggerLabel • $modeTag)"
            } else {
                " ($modeTag)"
            }
            prefs.appendLog(
                LogLevel.SUCCESS,
                "Isyarat START dihantar ke Shizuku$suffix."
            )
            ShizukuTriggerResult.SENT
        } catch (e: Exception) {
            prefs.appendLog(
                LogLevel.WARN,
                "Gagal menghantar isyarat START ke Shizuku: ${e.message ?: e.javaClass.simpleName}"
            )
            ShizukuTriggerResult.FAILED
        }
    }

    private fun buildShizukuSourceTag(triggerLabel: String): String {
        val clean = triggerLabel.replace("|", "/").trim()
        return if (clean.isNotEmpty()) {
            "${AppConstants.SHIZUKU_SOURCE_PREFIX}:$clean"
        } else {
            AppConstants.SHIZUKU_SOURCE_PREFIX
        }
    }

    fun openDeveloperOptions(context: Context): Boolean {
        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(devIntent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimizationSettings(context: Context): Boolean {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(directIntent)
            true
        }.getOrElse {
            runCatching {
                val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(listIntent)
                true
            }.getOrDefault(false)
        }
    }

    fun openDevGuardApp(context: Context): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(
            AppConstants.DEVGUARD_PACKAGE
        )?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false

        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }
}
