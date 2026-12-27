package com.muzrc.adbautomy.updater

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.muzrc.adbautomy.MainActivity
import com.muzrc.adbautomy.R
import com.muzrc.adbautomy.data.LogLevel
import com.muzrc.adbautomy.data.PrefsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ApkDownloadService : Service() {

    private lateinit var prefs: PrefsManager
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val cancelRequested = AtomicBoolean(false)
    private val isBusy = AtomicBoolean(false)

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsManager(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_DOWNLOAD -> {
                cancelRequested.set(true)
                _state.value = _state.value.copy(
                    status = DownloadStatus.CANCELLED,
                    message = "Muat turun dibatalkan."
                )
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_DOWNLOAD -> {
                val url = intent.getStringExtra(EXTRA_DOWNLOAD_URL).orEmpty().trim()
                val version = intent.getStringExtra(EXTRA_TARGET_VERSION).orEmpty().trim()

                if (url.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                if (!isBusy.compareAndSet(false, true)) {
                    return START_NOT_STICKY
                }

                cancelRequested.set(false)
                ApkInstaller.resetAutoInstallGuard()

                _state.value = DownloadState(
                    status = DownloadStatus.PREPARING,
                    progressPercent = 0,
                    targetVersion = version,
                    message = "Menyambung ke GitHub Releases..."
                )

                startForegroundSafe(
                    buildProgressNotification(
                        title = "Muat turun ADBAutoMY v$version",
                        text = "Menyambung ke pelayan...",
                        progress = 0,
                        indeterminate = true
                    )
                )

                executor.execute {
                    performDownload(url, version)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        cancelRequested.set(true)
        releaseLocks()
        executor.shutdownNow()
        isBusy.set(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun performDownload(downloadUrl: String, version: String) {
        acquireLocks()
        val updatesDir = UpdateManager.getUpdatesDir(applicationContext)
        val safeVer = version.replace(Regex("[^0-9A-Za-z._-]"), "_").ifBlank { "latest" }
        val finalFile = File(updatesDir, "ADBAutoMY-v$safeVer.apk")
        val tempFile = File(updatesDir, "ADBAutoMY-v$safeVer.apk.tmp")

        var connection: HttpURLConnection? = null
        try {
            prefs.appendLog(LogLevel.INFO, "Memulakan muat turun kemas kini v$version.")
            UpdateManager.cleanupOldFiles(applicationContext)

            connection = openFollowingRedirects(downloadUrl, maxRedirects = 6)
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IllegalStateException("Pelayan memulangkan ralat HTTP $responseCode")
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L
            var lastUiUpdateMs = 0L
            var lastPercent = -1

            _state.value = DownloadState(
                status = DownloadStatus.DOWNLOADING,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = totalBytes,
                targetVersion = version,
                message = "Memuat turun kemas kini (terus berjalan walaupun skrin padam)..."
            )

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (cancelRequested.get()) {
                            throw InterruptedException("Dibatalkan oleh pengguna")
                        }
                        val bytesRead = input.read(buffer)
                        if (bytesRead == -1) break
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        val now = System.currentTimeMillis()
                        val percent = if (totalBytes > 0L) {
                            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }

                        val shouldNotify = (now - lastUiUpdateMs) >= 350L ||
                            (percent != lastPercent && (percent - lastPercent) >= 2) ||
                            percent == 100

                        if (shouldNotify) {
                            lastUiUpdateMs = now
                            lastPercent = percent
                            val progressLabel = formatBytesProgress(downloadedBytes, totalBytes)
                            _state.value = DownloadState(
                                status = DownloadStatus.DOWNLOADING,
                                progressPercent = percent,
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes,
                                targetVersion = version,
                                message = "Memuat turun $progressLabel"
                            )
                            updateProgressNotification(
                                buildProgressNotification(
                                    title = "Muat turun ADBAutoMY v$version",
                                    text = progressLabel,
                                    progress = percent,
                                    indeterminate = totalBytes <= 0L
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (cancelRequested.get()) {
                tempFile.delete()
                _state.value = DownloadState(
                    status = DownloadStatus.CANCELLED,
                    targetVersion = version,
                    message = "Muat turun dibatalkan."
                )
                return
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            prefs.appendLog(LogLevel.SUCCESS, "Muat turun APK v$version selesai.")

            val installResult = ApkInstaller.tryAutoInstallOnce(applicationContext, finalFile)
            val needsPermission = installResult == InstallLaunchResult.NEEDS_PERMISSION
            val finishMessage = when (installResult) {
                InstallLaunchResult.LAUNCHED ->
                    "Muat turun selesai. Pemasang sistem telah dibuka secara automatik."
                InstallLaunchResult.NEEDS_PERMISSION ->
                    "Muat turun selesai. Sila benarkan pemasangan aplikasi untuk memasang v$version."
                else ->
                    "Muat turun selesai. Tekan Pasang APK Tersimpan untuk memasang."
            }

            _state.value = DownloadState(
                status = DownloadStatus.COMPLETED,
                progressPercent = 100,
                downloadedBytes = finalFile.length(),
                totalBytes = finalFile.length(),
                targetVersion = version,
                apkPath = finalFile.absolutePath,
                message = finishMessage,
                autoInstallAttempted = true,
                needsInstallPermission = needsPermission
            )

            postCompletedNotification(version, finalFile, needsPermission)
        } catch (_: InterruptedException) {
            runCatching { tempFile.delete() }
            prefs.appendLog(LogLevel.INFO, "Muat turun kemas kini dibatalkan.")
            _state.value = DownloadState(
                status = DownloadStatus.CANCELLED,
                targetVersion = version,
                message = "Muat turun dibatalkan."
            )
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            val errMsg = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            prefs.appendLog(LogLevel.WARN, "Muat turun kemas kini gagal: $errMsg")
            _state.value = DownloadState(
                status = DownloadStatus.FAILED,
                targetVersion = version,
                message = "Muat turun gagal: $errMsg"
            )
        } finally {
            connection?.disconnect()
            releaseLocks()
            isBusy.set(false)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun openFollowingRedirects(startUrl: String, maxRedirects: Int): HttpURLConnection {
        var currentUrl = startUrl
        var redirects = 0
        while (redirects <= maxRedirects) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "ADBAutoMY-Updater")
                setRequestProperty("Accept", "application/octet-stream, */*")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Pautan ubah hala kosong.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return conn
            }
        }
        throw IllegalStateException("Terlalu banyak ubah hala rangkaian.")
    }

    private fun acquireLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "ADBAutoMY:ApkDownloadWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(20 * 60 * 1000L)
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm?.createWifiLock(lockMode, "ADBAutoMY:ApkDownloadWifiLock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
        wifiLock = null
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            UPDATE_CHANNEL_ID,
            "Kemas Kini ADBAutoMY",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Status muat turun dan pemasangan kemas kini aplikasi ADBAutoMY."
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildProgressNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            201,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, ApkDownloadService::class.java).apply {
            action = ACTION_CANCEL_DOWNLOAD
        }
        val cancelPending = PendingIntent.getService(
            this,
            202,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_adb)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(openPending)
            .addAction(0, "Batal", cancelPending)
            .build()
    }

    private fun postCompletedNotification(version: String, apkFile: File, needsPermission: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val tapIntent = if (!needsPermission) {
            ApkInstaller.createInstallIntent(this, apkFile)
        } else {
            null
        } ?: Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingTap = PendingIntent.getActivity(
            this,
            203,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_adb)
            .setContentTitle("Kemas Kini ADBAutoMY v$version Sedia")
            .setContentText(
                if (needsPermission) "Ketuk untuk benarkan pemasangan dan pasang v$version."
                else "Ketuk untuk memasang APK sekiranya tetingkap pemasangan tidak muncul."
            )
            .setAutoCancel(true)
            .setContentIntent(pendingTap)
            .build()

        nm.notify(UPDATE_DONE_NOTIFICATION_ID, notification)
    }

    private fun startForegroundSafe(notification: Notification) {
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            UPDATE_NOTIFICATION_ID,
            notification,
            fgsType
        )
    }

    private fun updateProgressNotification(notification: Notification) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(UPDATE_NOTIFICATION_ID, notification)
    }

    private fun formatBytesProgress(downloaded: Long, total: Long): String {
        val downMb = downloaded / (1024.0 * 1024.0)
        return if (total > 0L) {
            val totalMb = total / (1024.0 * 1024.0)
            val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
            String.format("%.2f / %.2f MB (%d%%)", downMb, totalMb, pct)
        } else {
            String.format("%.2f MB dimuat turun", downMb)
        }
    }

    companion object {
        const val UPDATE_CHANNEL_ID = "adbautomy_updater_channel"
        const val UPDATE_NOTIFICATION_ID = 2001
        const val UPDATE_DONE_NOTIFICATION_ID = 2002

        const val ACTION_START_DOWNLOAD = "com.muzrc.adbautomy.updater.START"
        const val ACTION_CANCEL_DOWNLOAD = "com.muzrc.adbautomy.updater.CANCEL"
        const val EXTRA_DOWNLOAD_URL = "download_url"
        const val EXTRA_TARGET_VERSION = "target_version"

        private val _state = MutableStateFlow(DownloadState())
        val state: StateFlow<DownloadState> = _state.asStateFlow()

        fun startDownload(context: Context, downloadUrl: String, targetVersion: String): Boolean {
            val intent = Intent(context, ApkDownloadService::class.java).apply {
                action = ACTION_START_DOWNLOAD
                putExtra(EXTRA_DOWNLOAD_URL, downloadUrl)
                putExtra(EXTRA_TARGET_VERSION, targetVersion)
            }
            return runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            }.getOrDefault(false)
        }

        fun cancelDownload(context: Context) {
            val intent = Intent(context, ApkDownloadService::class.java).apply {
                action = ACTION_CANCEL_DOWNLOAD
            }
            runCatching { context.startService(intent) }
        }
    }
}
