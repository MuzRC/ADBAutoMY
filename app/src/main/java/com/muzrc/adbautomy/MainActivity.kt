package com.muzrc.adbautomy

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.muzrc.adbautomy.core.AdbHelper
import com.muzrc.adbautomy.core.AdbToggleResult
import com.muzrc.adbautomy.core.ShizukuTriggerResult
import com.muzrc.adbautomy.data.AppConstants
import com.muzrc.adbautomy.data.LogLevel
import com.muzrc.adbautomy.data.PrefsManager
import com.muzrc.adbautomy.service.AppMonitorService
import com.muzrc.adbautomy.ui.MainScreen
import com.muzrc.adbautomy.ui.MainUiState
import com.muzrc.adbautomy.ui.components.UpdaterCard
import com.muzrc.adbautomy.ui.theme.AdbAutoTheme
import com.muzrc.adbautomy.updater.ApkDownloadService
import com.muzrc.adbautomy.updater.ApkInstaller
import com.muzrc.adbautomy.updater.DownloadStatus
import com.muzrc.adbautomy.updater.InstallLaunchResult
import com.muzrc.adbautomy.updater.UpdateCheckState
import com.muzrc.adbautomy.updater.UpdateCheckStatus
import com.muzrc.adbautomy.updater.UpdateManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PrefsManager

    private val isDarkThemeState = mutableStateOf(true)
    private val autoEnableState = mutableStateOf(true)
    private val autoStartBootState = mutableStateOf(true)
    private val autoStartShizukuState = mutableStateOf(true)
    private val isShizukuInstalledState = mutableStateOf(false)
    private val shizukuAuthTokenState = mutableStateOf("")
    private val hasWriteSecureState = mutableStateOf(false)
    private val isBatteryUnrestrictedState = mutableStateOf(false)
    private val hasNotificationPermState = mutableStateOf(true)
    private val isDevGuardInstalledState = mutableStateOf(false)
    private val liveWifiState = mutableStateOf(false)
    private val liveAdbState = mutableStateOf(false)
    private val liveIpState = mutableStateOf("")
    private val isPausedState = mutableStateOf(false)
    private val pauseReasonState = mutableStateOf("")
    private val logsState = mutableStateOf(emptyList<com.muzrc.adbautomy.data.ActivityLogEntry>())

    // Keadaan In-App Updater
    private val updateCheckState = mutableStateOf(UpdateCheckState())
    private val savedApkNameState = mutableStateOf<String?>(null)
    private val canInstallPackagesState = mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermState.value = granted || AdbHelper.isNotificationPermissionGranted(this)
        if (granted) {
            prefs.appendLog(LogLevel.SUCCESS, "Izin notifikasi dibenarkan.")
        }
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runOnUiThread {
            syncPrefsAndSystemSnapshot()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        prefs = PrefsManager(this)
        syncPrefsAndSystemSnapshot()

        if (prefs.autoEnableOnWifi && !AppMonitorService.state.value.isServiceRunning) {
            AppMonitorService.start(this)
        }

        setContent {
            val monitorState by AppMonitorService.state.collectAsState()
            val downloadState by ApkDownloadService.state.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }
            val coroutineScope = rememberCoroutineScope()

            var remainingPauseSeconds by remember {
                mutableLongStateOf(prefs.remainingPauseSeconds())
            }

            val effectivePaused = monitorState.isPaused || isPausedState.value

            LaunchedEffect(effectivePaused, monitorState.pauseUntilMs) {
                if (!effectivePaused) {
                    remainingPauseSeconds = 0L
                    return@LaunchedEffect
                }
                while (true) {
                    val left = prefs.remainingPauseSeconds()
                    remainingPauseSeconds = left
                    if (left <= 0L) {
                        syncPrefsAndSystemSnapshot()
                        break
                    }
                    delay(1_000L)
                }
            }

            LaunchedEffect(downloadState.status, downloadState.apkPath) {
                if (downloadState.status == DownloadStatus.COMPLETED) {
                    refreshUpdaterSnapshot()
                }
            }

            val darkTheme = isDarkThemeState.value
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }

            val wifiConnected = if (monitorState.isServiceRunning) {
                monitorState.isWifiConnected
            } else {
                liveWifiState.value
            }

            val adbEnabled = if (monitorState.isServiceRunning) {
                monitorState.isAdbWifiEnabled
            } else {
                liveAdbState.value
            }

            val localIp = monitorState.localIpv4.ifBlank { liveIpState.value }
            val endpoint = when {
                monitorState.discoveredEndpoint.isNotBlank() -> monitorState.discoveredEndpoint
                wifiConnected && adbEnabled -> prefs.lastKnownEndpoint
                else -> ""
            }

            val uiState = MainUiState(
                versionName = BuildConfig.VERSION_NAME,
                isDarkTheme = darkTheme,
                isServiceRunning = monitorState.isServiceRunning,
                isWifiConnected = wifiConnected,
                isAdbWifiEnabled = adbEnabled,
                isWirelessSupported = AdbHelper.isWirelessDebuggingSupported(),
                localIpv4 = localIp,
                discoveredEndpoint = endpoint,
                isScanningPort = monitorState.isScanningPort,
                autoEnableOnWifi = autoEnableState.value,
                autoStartOnBoot = autoStartBootState.value,
                autoStartShizuku = autoStartShizukuState.value,
                isShizukuInstalled = isShizukuInstalledState.value,
                shizukuAuthToken = shizukuAuthTokenState.value,
                isPaused = effectivePaused,
                pauseReason = monitorState.pauseReason.ifBlank { pauseReasonState.value },
                remainingPauseSeconds = remainingPauseSeconds,
                hasWriteSecureSettings = hasWriteSecureState.value,
                isBatteryUnrestricted = isBatteryUnrestrictedState.value,
                hasNotificationPermission = hasNotificationPermState.value,
                isDevGuardInstalled = isDevGuardInstalledState.value,
                logs = logsState.value
            )

            fun showToastMessage(msg: String) {
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(msg)
                }
            }

            AdbAutoTheme(darkTheme = darkTheme) {
                MainScreen(
                    state = uiState,
                    snackbarHostState = snackbarHostState,
                    onToggleService = {
                        if (monitorState.isServiceRunning) {
                            AppMonitorService.stop(this@MainActivity)
                            showToastMessage("Servis pemantauan dihentikan.")
                        } else {
                            AppMonitorService.start(this@MainActivity)
                            showToastMessage("Servis pemantauan dihidupkan.")
                        }
                    },
                    onToggleTheme = {
                        prefs.isDarkTheme = !prefs.isDarkTheme
                        syncPrefsAndSystemSnapshot()
                    },
                    onCopyConnect = { command ->
                        copyToClipboard("ADB Connect", command)
                        showToastMessage("Disalin: $command")
                    },
                    onRescanPort = {
                        AppMonitorService.scanPort(this@MainActivity)
                        showToastMessage("Mengimbas port Wireless Debugging...")
                    },
                    onManualToggleAdb = {
                        val target = !uiState.isAdbWifiEnabled
                        val res = AdbHelper.setAdbWifiEnabled(
                            context = this@MainActivity,
                            enabled = target,
                            prefs = prefs,
                            triggerLabel = "Manual"
                        )
                        syncPrefsAndSystemSnapshot()
                        when (res) {
                            AdbToggleResult.ENABLED_NOW -> {
                                AppMonitorService.scanPort(this@MainActivity)
                                showToastMessage("Wireless Debugging dihidupkan.")
                            }
                            AdbToggleResult.DISABLED_NOW -> {
                                showToastMessage("Wireless Debugging dimatikan.")
                            }
                            AdbToggleResult.SKIPPED_NO_WIFI -> {
                                showToastMessage("Sila sambung ke Wi-Fi terlebih dahulu.")
                            }
                            AdbToggleResult.MISSING_PERMISSION -> {
                                showToastMessage("Izin WRITE_SECURE_SETTINGS belum diberikan.")
                            }
                            else -> Unit
                        }
                    },
                    onAutoEnableChanged = { enabled ->
                        prefs.autoEnableOnWifi = enabled
                        prefs.appendLog(
                            LogLevel.INFO,
                            if (enabled) "Auto-On Wi-Fi diaktifkan." else "Auto-On Wi-Fi dimatikan."
                        )
                        if (enabled) {
                            AppMonitorService.evaluate(this@MainActivity)
                        }
                        syncPrefsAndSystemSnapshot()
                    },
                    onAutoStartBootChanged = { enabled ->
                        prefs.autoStartOnBoot = enabled
                        prefs.appendLog(
                            LogLevel.INFO,
                            if (enabled) "Auto-Mula Boot diaktifkan." else "Auto-Mula Boot dimatikan."
                        )
                        syncPrefsAndSystemSnapshot()
                    },
                    onAutoStartShizukuChanged = { enabled ->
                        prefs.autoStartShizuku = enabled
                        prefs.appendLog(
                            LogLevel.INFO,
                            if (enabled) "Auto-Start Shizuku diaktifkan." else "Auto-Start Shizuku dimatikan."
                        )
                        syncPrefsAndSystemSnapshot()
                    },
                    onSaveShizukuToken = { rawToken ->
                        val clean = rawToken.trim()
                        prefs.shizukuAuthToken = clean
                        prefs.appendLog(
                            LogLevel.INFO,
                            if (clean.isNotBlank()) "Token auth Shizuku disimpan."
                            else "Token auth Shizuku dikosongkan."
                        )
                        syncPrefsAndSystemSnapshot()
                        showToastMessage(
                            if (clean.isNotBlank()) "Token auth Shizuku berjaya disimpan."
                            else "Token auth Shizuku telah dikosongkan."
                        )
                    },
                    onPasteShizukuToken = {
                        val text = readFromClipboard()
                        if (text.isBlank()) {
                            showToastMessage("Papan keratan kosong.")
                        }
                        text
                    },
                    onTestShizukuStart = {
                        val res = AdbHelper.sendShizukuStartBroadcast(
                            context = this@MainActivity,
                            prefs = prefs,
                            triggerLabel = "Ujian Manual",
                            force = true
                        )
                        syncPrefsAndSystemSnapshot()
                        when (res) {
                            ShizukuTriggerResult.SENT ->
                                showToastMessage("Isyarat START dihantar ke Shizuku.")
                            ShizukuTriggerResult.SKIPPED_NOT_INSTALLED ->
                                showToastMessage("Aplikasi Shizuku tidak ditemui.")
                            ShizukuTriggerResult.SKIPPED_NO_TOKEN ->
                                showToastMessage("Sila tampal & simpan token auth Shizuku dahulu.")
                            else ->
                                showToastMessage("Gagal menghantar isyarat START ke Shizuku.")
                        }
                    },
                    onStartBankPause = {
                        AppMonitorService.pause(
                            context = this@MainActivity,
                            minutes = AppConstants.DEFAULT_PAUSE_MINUTES,
                            reason = "Mod Jeda Bank",
                            disableAdbNow = true
                        )
                        prefs.appendLog(
                            LogLevel.DEVGUARD,
                            "Mod Jeda Bank diaktifkan selama ${AppConstants.DEFAULT_PAUSE_MINUTES} minit."
                        )
                        syncPrefsAndSystemSnapshot()
                        showToastMessage("Mod Jeda Bank aktif 15 minit (ADB dimatikan).")
                    },
                    onResumeNow = {
                        AppMonitorService.resume(this@MainActivity)
                        syncPrefsAndSystemSnapshot()
                        showToastMessage("Pemantauan automatik disambung semula.")
                    },
                    onOpenDevGuard = {
                        if (!AdbHelper.openDevGuardApp(this@MainActivity)) {
                            showToastMessage("Aplikasi DevGuard tidak ditemui pada peranti ini.")
                        }
                    },
                    onOpenDeveloperOptions = {
                        if (!AdbHelper.openDeveloperOptions(this@MainActivity)) {
                            showToastMessage("Tidak dapat membuka tetapan Developer Options.")
                        }
                    },
                    onCopyGrantCommand = {
                        copyToClipboard("ADB Grant", AppConstants.ADB_GRANT_COMMAND)
                        showToastMessage("Arahan grant ADB disalin ke papan keratan.")
                    },
                    onOpenBatterySettings = {
                        AdbHelper.openBatteryOptimizationSettings(this@MainActivity)
                    },
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        }
                    },
                    onClearLogs = {
                        prefs.clearLogs()
                        syncPrefsAndSystemSnapshot()
                        showToastMessage("Log aktiviti telah dikosongkan.")
                    },
                    updaterSlot = {
                        UpdaterCard(
                            currentVersionName = BuildConfig.VERSION_NAME,
                            currentVersionCode = BuildConfig.VERSION_CODE,
                            checkState = updateCheckState.value,
                            downloadState = downloadState,
                            savedApkName = savedApkNameState.value,
                            canInstallPackages = canInstallPackagesState.value,
                            onCheckUpdate = {
                                coroutineScope.launch {
                                    updateCheckState.value = UpdateCheckState(
                                        status = UpdateCheckStatus.CHECKING,
                                        message = "Menyemak versi terkini di GitHub..."
                                    )
                                    val result = UpdateManager.checkForUpdate(BuildConfig.VERSION_CODE)
                                    updateCheckState.value = result
                                    refreshUpdaterSnapshot()
                                }
                            },
                            onStartDownload = { url, version ->
                                val started = ApkDownloadService.startDownload(
                                    context = this@MainActivity,
                                    downloadUrl = url,
                                    targetVersion = version
                                )
                                if (started) {
                                    showToastMessage("Muat turun v$version dimulakan di latar belakang.")
                                } else {
                                    showToastMessage("Gagal memulakan servis muat turun.")
                                }
                            },
                            onCancelDownload = {
                                ApkDownloadService.cancelDownload(this@MainActivity)
                                showToastMessage("Membatalkan muat turun...")
                            },
                            onInstallSavedApk = {
                                val file = UpdateManager.findSavedApk(this@MainActivity)
                                if (file == null) {
                                    refreshUpdaterSnapshot()
                                    showToastMessage("Fail APK tersimpan tidak ditemui.")
                                } else {
                                    when (ApkInstaller.installManual(this@MainActivity, file)) {
                                        InstallLaunchResult.LAUNCHED ->
                                            showToastMessage("Membuka pemasang APK...")
                                        InstallLaunchResult.NEEDS_PERMISSION ->
                                            showToastMessage("Sila benarkan pemasangan aplikasi untuk ADBAutoMY.")
                                        InstallLaunchResult.SKIPPED_DUPLICATE ->
                                            Unit
                                        else ->
                                            showToastMessage("Gagal melancarkan pemasang APK.")
                                    }
                                }
                            },
                            onOpenInstallPermission = {
                                ApkInstaller.openUnknownSourcesSettings(this@MainActivity)
                            }
                        )
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        prefs.registerListener(prefsListener)
    }

    override fun onResume() {
        super.onResume()
        syncPrefsAndSystemSnapshot()
        if (AppMonitorService.state.value.isServiceRunning &&
            liveWifiState.value &&
            liveAdbState.value
        ) {
            AppMonitorService.scanPort(this)
        }
    }

    override fun onStop() {
        prefs.unregisterListener(prefsListener)
        super.onStop()
    }

    private fun syncPrefsAndSystemSnapshot() {
        isDarkThemeState.value = prefs.isDarkTheme
        autoEnableState.value = prefs.autoEnableOnWifi
        autoStartBootState.value = prefs.autoStartOnBoot
        autoStartShizukuState.value = prefs.autoStartShizuku
        isShizukuInstalledState.value = AdbHelper.isShizukuInstalled(this)
        shizukuAuthTokenState.value = prefs.shizukuAuthToken
        hasWriteSecureState.value = AdbHelper.hasWriteSecureSettings(this)
        isBatteryUnrestrictedState.value = AdbHelper.isIgnoringBatteryOptimizations(this)
        hasNotificationPermState.value = AdbHelper.isNotificationPermissionGranted(this)
        isDevGuardInstalledState.value = AdbHelper.isDevGuardInstalled(this)
        liveWifiState.value = AdbHelper.isWifiConnected(this)
        liveAdbState.value = AdbHelper.isAdbWifiEnabled(this)
        liveIpState.value = AdbHelper.getLocalWifiIpv4(this).orEmpty()
        isPausedState.value = prefs.isPausedNow()
        pauseReasonState.value = prefs.pauseReason
        logsState.value = prefs.getLogs()
        refreshUpdaterSnapshot()
    }

    private fun refreshUpdaterSnapshot() {
        canInstallPackagesState.value = ApkInstaller.canInstallPackages(this)
        savedApkNameState.value = UpdateManager.findSavedApk(this)?.name
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun readFromClipboard(): String {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount <= 0) return ""
        return clip.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
    }
}
