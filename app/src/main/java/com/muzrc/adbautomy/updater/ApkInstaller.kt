package com.muzrc.adbautomy.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FILE_MISSING,
    SKIPPED_DUPLICATE,
    FAILED
}

object ApkInstaller {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val dispatchLock = AtomicBoolean(false)

    @Volatile
    private var lastAutoInstallPath: String = ""

    @Volatile
    private var lastAutoInstallAtMs: Long = 0L

    fun canInstallPackages(context: Context): Boolean {
        return runCatching {
            context.applicationContext.packageManager.canRequestPackageInstalls()
        }.getOrDefault(false)
    }

    fun openUnknownSourcesSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun resetAutoInstallGuard() {
        lastAutoInstallPath = ""
        lastAutoInstallAtMs = 0L
        dispatchLock.set(false)
    }

    fun tryAutoInstallOnce(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return InstallLaunchResult.FILE_MISSING
        }

        if (!canInstallPackages(context)) {
            return InstallLaunchResult.NEEDS_PERMISSION
        }

        val now = System.currentTimeMillis()
        val path = apkFile.absolutePath
        if (path == lastAutoInstallPath && (now - lastAutoInstallAtMs) < 15_000L) {
            return InstallLaunchResult.SKIPPED_DUPLICATE
        }

        lastAutoInstallPath = path
        lastAutoInstallAtMs = now
        return launchInstallIntentNonBlocking(context.applicationContext, apkFile)
    }

    fun installManual(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return InstallLaunchResult.FILE_MISSING
        }

        if (!canInstallPackages(context)) {
            openUnknownSourcesSettings(context)
            return InstallLaunchResult.NEEDS_PERMISSION
        }

        return launchInstallIntentNonBlocking(context.applicationContext, apkFile)
    }

    fun createInstallIntent(context: Context, apkFile: File): Intent? {
        if (!apkFile.exists() || apkFile.length() <= 0L) return null
        val appContext = context.applicationContext
        val uri = runCatching {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )
        }.getOrNull() ?: return null

        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
    }

    private fun launchInstallIntentNonBlocking(
        appContext: Context,
        apkFile: File
    ): InstallLaunchResult {
        val intent = createInstallIntent(appContext, apkFile) ?: return InstallLaunchResult.FAILED

        if (!dispatchLock.compareAndSet(false, true)) {
            return InstallLaunchResult.SKIPPED_DUPLICATE
        }

        mainHandler.post {
            try {
                appContext.startActivity(intent)
            } catch (_: Exception) {
                // Dibiarkan selamat tanpa membekukan UI
            } finally {
                mainHandler.postDelayed({
                    dispatchLock.set(false)
                }, 1_500L)
            }
        }
        return InstallLaunchResult.LAUNCHED
    }
}
