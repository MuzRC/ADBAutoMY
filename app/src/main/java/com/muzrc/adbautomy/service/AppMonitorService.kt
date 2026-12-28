package com.muzrc.adbautomy.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.muzrc.adbautomy.MainActivity
import com.muzrc.adbautomy.R
import com.muzrc.adbautomy.core.AdbHelper
import com.muzrc.adbautomy.core.AdbPortFinder
import com.muzrc.adbautomy.core.AdbToggleResult
import com.muzrc.adbautomy.core.ShizukuTriggerResult
import com.muzrc.adbautomy.data.AppConstants
import com.muzrc.adbautomy.data.LogLevel
import com.muzrc.adbautomy.data.PrefsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MonitorState(
    val isServiceRunning: Boolean = false,
    val isWifiConnected: Boolean = false,
    val isAdbWifiEnabled: Boolean = false,
    val localIpv4: String = "",
    val discoveredEndpoint: String = "",
    val isScanningPort: Boolean = false,
    val isPaused: Boolean = false,
    val pauseReason: String = "",
    val pauseUntilMs: Long = 0L
)

class AppMonitorService : Service() {

    private lateinit var prefs: PrefsManager
    private lateinit var portFinder: AdbPortFinder
    private var connectivityManager: ConnectivityManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var networkCallbackRegistered = false
    private var adbObserverRegistered = false
    private var watchdogEventReceiverRegistered = false
    private var unlockReceiverRegistered = false
    private var pendingShizukuRunnable: Runnable? = null
    private var pendingWatchdogBackupRunnable: Runnable? = null
    private var pendingBackupOnUnlock = false

    private val pauseExpiryRunnable = Runnable {
        prefs.clearPause()
        prefs.appendLog(LogLevel.DEVGUARD, "Tempoh jeda tamat — menyambung pemantauan automatik.")
        AdbHelper.sendShizukuWatchdogResume(
            context = applicationContext,
            prefs = prefs,
            reason = "Tamat Jeda",
            autoStart = false,
            triggerLabel = "Tamat Jeda"
        )
        evaluateNow("Tamat Jeda", bypassShizukuCooldown = true)
    }

    private val watchdogEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action != AppConstants.SHIZUKU_ACTION_WATCHDOG_EVENT) return
            val event = intent.getStringExtra("event").orEmpty()
            val reason = intent.getStringExtra("reason").orEmpty()
            val adb = intent.getIntExtra("adb", -1)
            val dev = intent.getIntExtra("dev", -1)
            val tcpPort = intent.getIntExtra("tcpPort", -1)
            val wifi = intent.getBooleanExtra("wifi", false)
            val paused = intent.getBooleanExtra("paused", false)

            mainHandler.post {
                handleWatchdogEvent(event, reason, adb, dev, tcpPort, wifi, paused)
            }
        }
    }

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action != Intent.ACTION_USER_PRESENT) return
            mainHandler.post {
                if (!pendingBackupOnUnlock) return@post
                pendingBackupOnUnlock = false
                if (prefs.isPausedNow() || !prefs.autoStartShizuku) return@post
                AdbHelper.sendShizukuStartBroadcast(
                    context = applicationContext,
                    prefs = prefs,
                    triggerLabel = "Backup_Unlock",
                    force = false,
                    bypassCooldown = false
                )
            }
        }
    }

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val ip = AdbHelper.getLocalWifiIpv4(applicationContext, network).orEmpty()
            prefs.appendLog(
                LogLevel.INFO,
                if (ip.isNotBlank()) "Wi-Fi bersambung ($ip) — menyemak Wireless Debugging."
                else "Wi-Fi bersambung — menyemak Wireless Debugging."
            )
            // Lengahan ringan 800ms supaya tetapan rangkaian stabil sepenuhnya
            mainHandler.postDelayed({
                evaluateNow("Wi-Fi Bersambung")
            }, 800L)
        }

        override fun onLost(network: Network) {
            portFinder.stopScan(notifyFinished = false)
            prefs.appendLog(LogLevel.INFO, "Sambungan Wi-Fi terputus.")
            refreshStateAndNotification(clearEndpoint = true)
        }
    }

    private val adbSettingObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            val enabled = AdbHelper.isAdbWifiEnabled(applicationContext)
            if (enabled && AdbHelper.isWifiConnected(applicationContext)) {
                triggerPortScan()
            } else if (!enabled) {
                portFinder.stopScan(notifyFinished = false)
            }
            refreshStateAndNotification(clearEndpoint = !enabled)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsManager(applicationContext)
        portFinder = AdbPortFinder(applicationContext)
        connectivityManager =
            getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

        createNotificationChannel()
        startAsForeground()
        registerWifiCallback()
        registerAdbObserver()
        registerWatchdogAndUnlockReceivers()
        schedulePauseExpiryIfNeeded()

        prefs.appendLog(LogLevel.INFO, "Servis pemantauan latar belakang dimulakan.")
        refreshStateAndNotification(clearEndpoint = false)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()

        when (intent?.action) {
            ACTION_STOP_MONITOR -> {
                cancelPendingShizukuTrigger()
                cancelPendingWatchdogBackup(clearUnlockFlag = true)
                prefs.appendLog(LogLevel.INFO, "Servis pemantauan dihentikan oleh pengguna.")
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_SCAN_PORT -> {
                refreshStateAndNotification(clearEndpoint = false)
                if (AdbHelper.isAdbWifiEnabled(applicationContext) &&
                    AdbHelper.isWifiConnected(applicationContext)
                ) {
                    triggerPortScan()
                }
            }

            ACTION_PAUSE_MONITOR -> {
                val minutes = intent.getIntExtra(
                    AppConstants.EXTRA_PAUSE_MINUTES,
                    AppConstants.DEFAULT_PAUSE_MINUTES
                )
                val reason = intent.getStringExtra(AppConstants.EXTRA_PAUSE_REASON)
                    ?.takeIf { it.isNotBlank() }
                    ?: "Mod Jeda Bank"
                val disableAdb = intent.getBooleanExtra(AppConstants.EXTRA_DISABLE_ADB_NOW, false)

                cancelPendingShizukuTrigger()
                cancelPendingWatchdogBackup(clearUnlockFlag = true)
                prefs.lastShizukuTriggerMs = 0L
                prefs.setPauseMinutes(minutes, reason)
                val pauseSource = if (reason.contains("DevGuard", ignoreCase = true)) {
                    "DevGuard_Pause"
                } else {
                    "Mod_Jeda"
                }
                AdbHelper.sendShizukuWatchdogPause(
                    context = applicationContext,
                    prefs = prefs,
                    durationMinutes = minutes,
                    reason = reason,
                    triggerLabel = pauseSource
                )
                if (disableAdb) {
                    AdbHelper.setAdbWifiEnabled(
                        context = applicationContext,
                        enabled = false,
                        prefs = prefs,
                        triggerLabel = reason
                    )
                }
                schedulePauseExpiryIfNeeded()
                refreshStateAndNotification(clearEndpoint = disableAdb)
            }

            ACTION_RESUME_MONITOR -> {
                mainHandler.removeCallbacks(pauseExpiryRunnable)
                cancelPendingWatchdogBackup(clearUnlockFlag = true)
                prefs.clearPause()
                AdbHelper.sendShizukuWatchdogResume(
                    context = applicationContext,
                    prefs = prefs,
                    reason = "Sambung Semula",
                    autoStart = false,
                    triggerLabel = "Sambung Semula"
                )
                evaluateNow("Sambung Semula", bypassShizukuCooldown = true)
            }

            ACTION_EVALUATE_NOW, ACTION_START_MONITOR, null -> {
                schedulePauseExpiryIfNeeded()
                evaluateNow("Semakan Servis")
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        cancelPendingShizukuTrigger()
        cancelPendingWatchdogBackup(clearUnlockFlag = true)
        mainHandler.removeCallbacksAndMessages(null)
        portFinder.stopScan(notifyFinished = false)
        unregisterWifiCallback()
        unregisterAdbObserver()
        unregisterWatchdogAndUnlockReceivers()

        _state.value = _state.value.copy(
            isServiceRunning = false,
            isScanningPort = false
        )
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun evaluateNow(
        triggerLabel: String,
        bypassShizukuCooldown: Boolean = false
    ) {
        val result = AdbHelper.evaluateAutoEnable(
            context = applicationContext,
            prefs = prefs,
            triggerLabel = triggerLabel
        )
        refreshStateAndNotification(clearEndpoint = false)

        if (result == AdbToggleResult.SKIPPED_PAUSED || prefs.isPausedNow()) {
            cancelPendingShizukuTrigger()
            return
        }

        if (result == AdbToggleResult.ENABLED_NOW || result == AdbToggleResult.ALREADY_ENABLED) {
            // Tunggu sekejap selepas suis hidup supaya perkhidmatan mDNS sempat didaftarkan
            val delay = if (result == AdbToggleResult.ENABLED_NOW) 1_200L else 200L
            val bypass = bypassShizukuCooldown || (result == AdbToggleResult.ENABLED_NOW)
            mainHandler.postDelayed({
                if (prefs.isPausedNow()) return@postDelayed
                if (AdbHelper.isAdbWifiEnabled(applicationContext) &&
                    AdbHelper.isWifiConnected(applicationContext)
                ) {
                    triggerPortScan()
                }
                scheduleShizukuTrigger(triggerLabel, bypassCooldown = bypass)
            }, delay)
        } else {
            // Tiada Wi-Fi atau Wireless ADB tidak diaktifkan: tetap cuba hantar START
            // supaya Shizuku boleh hidup semula melalui Mod TCP (port 5555)
            scheduleShizukuTrigger(triggerLabel, bypassCooldown = bypassShizukuCooldown)
        }
    }

    private fun scheduleShizukuTrigger(
        triggerLabel: String,
        bypassCooldown: Boolean = false
    ) {
        if (!prefs.autoStartShizuku || prefs.isPausedNow()) {
            cancelPendingShizukuTrigger()
            return
        }
        cancelPendingShizukuTrigger()
        val task = Runnable {
            pendingShizukuRunnable = null
            AdbHelper.sendShizukuStartBroadcast(
                context = applicationContext,
                prefs = prefs,
                triggerLabel = triggerLabel,
                force = false,
                bypassCooldown = bypassCooldown
            )
        }
        pendingShizukuRunnable = task
        mainHandler.postDelayed(task, AppConstants.SHIZUKU_TRIGGER_DELAY_MS)
    }

    private fun cancelPendingShizukuTrigger() {
        pendingShizukuRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingShizukuRunnable = null
    }

    private fun handleWatchdogEvent(
        event: String,
        reason: String,
        adb: Int,
        dev: Int,
        tcpPort: Int,
        wifi: Boolean,
        paused: Boolean
    ) {
        when (event) {
            "RECOVERED" -> {
                val hadPending = pendingWatchdogBackupRunnable != null || pendingBackupOnUnlock
                cancelPendingWatchdogBackup(clearUnlockFlag = true)
                if (hadPending) {
                    prefs.appendLog(LogLevel.INFO, "Shizuku Smart Watchdog berjaya pulih sendiri.")
                }
            }

            "PAUSED" -> {
                cancelPendingWatchdogBackup(clearUnlockFlag = true)
            }

            "SKIPPED" -> {
                when (reason) {
                    "paused", "adb_disabled", "dev_opts_disabled", "no_tcp_no_wifi" -> {
                        cancelPendingWatchdogBackup(clearUnlockFlag = true)
                    }

                    "cooldown", "max_attempts" -> {
                        if (!prefs.isPausedNow() && !paused && prefs.autoStartShizuku &&
                            adb == 1 && dev == 1 && (tcpPort > 0 || wifi)
                        ) {
                            pendingBackupOnUnlock = true
                        }
                    }
                }
            }

            "CRASHED" -> {
                if (prefs.isPausedNow() || paused || !prefs.autoStartShizuku) {
                    cancelPendingWatchdogBackup(clearUnlockFlag = true)
                    return
                }
                if (adb == 1 && dev == 1 && (tcpPort > 0 || wifi)) {
                    scheduleWatchdogBackup(tcpPort = tcpPort, wifi = wifi)
                }
            }
        }
    }

    private fun scheduleWatchdogBackup(tcpPort: Int, wifi: Boolean) {
        cancelPendingWatchdogBackup(clearUnlockFlag = false)
        val task = Runnable {
            pendingWatchdogBackupRunnable = null
            if (prefs.isPausedNow() || !prefs.autoStartShizuku) return@Runnable
            if (!AdbHelper.isDevOptionsEnabled(applicationContext)) return@Runnable
            if (!AdbHelper.isUsbAdbEnabled(applicationContext) &&
                !AdbHelper.isAdbWifiEnabled(applicationContext)
            ) {
                return@Runnable
            }
            val result = AdbHelper.sendShizukuStartBroadcast(
                context = applicationContext,
                prefs = prefs,
                triggerLabel = "Backup_Watchdog",
                force = false,
                bypassCooldown = false
            )
            pendingBackupOnUnlock = (result == ShizukuTriggerResult.SENT ||
                result == ShizukuTriggerResult.SKIPPED_COOLDOWN ||
                result == ShizukuTriggerResult.FAILED)
        }
        pendingWatchdogBackupRunnable = task
        mainHandler.postDelayed(task, AppConstants.SHIZUKU_BACKUP_DELAY_MS)
        prefs.appendLog(
            LogLevel.INFO,
            "Shizuku CRASHED dikesan (tcp=$tcpPort, wifi=$wifi) — sandaran 12s sedia."
        )
    }

    private fun cancelPendingWatchdogBackup(clearUnlockFlag: Boolean) {
        pendingWatchdogBackupRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingWatchdogBackupRunnable = null
        if (clearUnlockFlag) {
            pendingBackupOnUnlock = false
        }
    }

    private fun triggerPortScan() {
        _state.value = _state.value.copy(isScanningPort = true)
        portFinder.startScan(
            onFound = { endpoint ->
                val formatted = endpoint.formatted
                val previous = prefs.lastKnownEndpoint
                prefs.lastKnownEndpoint = formatted
                if (previous != formatted) {
                    prefs.appendLog(LogLevel.SUCCESS, "Port ditemui: $formatted")
                }
                _state.value = _state.value.copy(
                    discoveredEndpoint = formatted,
                    isScanningPort = false
                )
                updateNotification()
                AdbHelper.sendShizukuStartBroadcast(
                    context = applicationContext,
                    prefs = prefs,
                    triggerLabel = "Port Ditemui",
                    force = false
                )
            },
            onFinished = {
                _state.value = _state.value.copy(isScanningPort = false)
                updateNotification()
            }
        )
    }

    private fun schedulePauseExpiryIfNeeded() {
        mainHandler.removeCallbacks(pauseExpiryRunnable)
        if (prefs.isPausedNow()) {
            val remainingMs = (prefs.pauseUntilMs - System.currentTimeMillis()).coerceAtLeast(1_000L)
            mainHandler.postDelayed(pauseExpiryRunnable, remainingMs)
        }
    }

    private fun registerWifiCallback() {
        if (networkCallbackRegistered) return
        val cm = connectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, wifiCallback)
            networkCallbackRegistered = true
        }
    }

    private fun unregisterWifiCallback() {
        if (!networkCallbackRegistered) return
        val cm = connectivityManager ?: return
        runCatching {
            cm.unregisterNetworkCallback(wifiCallback)
        }
        networkCallbackRegistered = false
    }

    private fun registerAdbObserver() {
        if (adbObserverRegistered) return
        runCatching {
            val uri = Settings.Global.getUriFor(AppConstants.SETTING_ADB_WIFI_ENABLED)
            contentResolver.registerContentObserver(uri, false, adbSettingObserver)
            adbObserverRegistered = true
        }
    }

    private fun unregisterAdbObserver() {
        if (!adbObserverRegistered) return
        runCatching {
            contentResolver.unregisterContentObserver(adbSettingObserver)
        }
        adbObserverRegistered = false
    }

    private fun registerWatchdogAndUnlockReceivers() {
        if (!watchdogEventReceiverRegistered) {
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    watchdogEventReceiver,
                    IntentFilter(AppConstants.SHIZUKU_ACTION_WATCHDOG_EVENT),
                    ContextCompat.RECEIVER_EXPORTED
                )
                watchdogEventReceiverRegistered = true
            }
        }
        if (!unlockReceiverRegistered) {
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    unlockReceiver,
                    IntentFilter(Intent.ACTION_USER_PRESENT),
                    ContextCompat.RECEIVER_EXPORTED
                )
                unlockReceiverRegistered = true
            }
        }
    }

    private fun unregisterWatchdogAndUnlockReceivers() {
        if (watchdogEventReceiverRegistered) {
            runCatching { unregisterReceiver(watchdogEventReceiver) }
            watchdogEventReceiverRegistered = false
        }
        if (unlockReceiverRegistered) {
            runCatching { unregisterReceiver(unlockReceiver) }
            unlockReceiverRegistered = false
        }
    }

    private fun refreshStateAndNotification(clearEndpoint: Boolean) {
        val wifiConnected = AdbHelper.isWifiConnected(applicationContext)
        val adbEnabled = AdbHelper.isAdbWifiEnabled(applicationContext)
        val localIp = if (wifiConnected) AdbHelper.getLocalWifiIpv4(applicationContext).orEmpty() else ""
        val paused = prefs.isPausedNow()
        val endpoint = when {
            clearEndpoint || !wifiConnected || !adbEnabled -> ""
            _state.value.discoveredEndpoint.isNotBlank() -> _state.value.discoveredEndpoint
            else -> prefs.lastKnownEndpoint
        }

        _state.value = _state.value.copy(
            isServiceRunning = true,
            isWifiConnected = wifiConnected,
            isAdbWifiEnabled = adbEnabled,
            localIpv4 = localIp,
            discoveredEndpoint = endpoint,
            isPaused = paused,
            pauseReason = if (paused) prefs.pauseReason else "",
            pauseUntilMs = if (paused) prefs.pauseUntilMs else 0L
        )
        updateNotification()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            AppConstants.MONITOR_CHANNEL_ID,
            "Pemantauan ADBAutoMY",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Menjalankan pemantauan Wi-Fi ringan untuk Wireless Debugging automatik."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val current = _state.value
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            current.isPaused -> "ADBAutoMY • Dijeda (${current.pauseReason.ifBlank { "DevGuard" }})"
            current.isAdbWifiEnabled && current.isWifiConnected -> "ADBAutoMY • Wireless ADB Aktif"
            current.isWifiConnected -> "ADBAutoMY • Memantau Wi-Fi"
            else -> "ADBAutoMY • Menunggu Wi-Fi"
        }

        val text = when {
            current.isPaused -> {
                val mins = ((prefs.remainingPauseSeconds() + 59) / 60).coerceAtLeast(1)
                "Auto-On digantung sementara (baki ~$mins min)."
            }
            current.isAdbWifiEnabled && current.discoveredEndpoint.isNotBlank() ->
                "adb connect ${current.discoveredEndpoint}"
            current.isAdbWifiEnabled && current.localIpv4.isNotBlank() ->
                "IP Wi-Fi: ${current.localIpv4} (ketuk untuk imbas port)"
            current.isWifiConnected -> "Wi-Fi bersambung • sedia auto-aktifkan ADB"
            prefs.autoStartShizuku -> "Tiada Wi-Fi • Auto-Start Shizuku (Mod TCP) sedia."
            else -> "Tiada sambungan Wi-Fi buat masa ini."
        }

        return NotificationCompat.Builder(this, AppConstants.MONITOR_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_adb)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingOpen)
            .build()
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            AppConstants.MONITOR_NOTIFICATION_ID,
            notification,
            fgsType
        )
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(AppConstants.MONITOR_NOTIFICATION_ID, buildNotification())
    }

    companion object {
        const val ACTION_START_MONITOR = "com.muzrc.adbautomy.service.START"
        const val ACTION_STOP_MONITOR = "com.muzrc.adbautomy.service.STOP"
        const val ACTION_EVALUATE_NOW = "com.muzrc.adbautomy.service.EVALUATE"
        const val ACTION_SCAN_PORT = "com.muzrc.adbautomy.service.SCAN_PORT"
        const val ACTION_PAUSE_MONITOR = "com.muzrc.adbautomy.service.PAUSE"
        const val ACTION_RESUME_MONITOR = "com.muzrc.adbautomy.service.RESUME"

        private val _state = MutableStateFlow(MonitorState())
        val state: StateFlow<MonitorState> = _state.asStateFlow()

        fun start(context: Context): Boolean {
            val intent = Intent(context, AppMonitorService::class.java).apply {
                action = ACTION_START_MONITOR
            }
            return startSafely(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AppMonitorService::class.java).apply {
                action = ACTION_STOP_MONITOR
            }
            runCatching { context.startService(intent) }
        }

        fun evaluate(context: Context): Boolean {
            val intent = Intent(context, AppMonitorService::class.java).apply {
                action = ACTION_EVALUATE_NOW
            }
            return startSafely(context, intent)
        }

        fun scanPort(context: Context): Boolean {
            val intent = Intent(context, AppMonitorService::class.java).apply {
                action = ACTION_SCAN_PORT
            }
            return startSafely(context, intent)
        }

        fun pause(
            context: Context,
            minutes: Int = AppConstants.DEFAULT_PAUSE_MINUTES,
            reason: String = "Mod Jeda Bank",
            disableAdbNow: Boolean = false
        ): Boolean {
            val intent = Intent(context, AppMonitorService::class.java).apply {
                action = ACTION_PAUSE_MONITOR
                putExtra(AppConstants.EXTRA_PAUSE_MINUTES, minutes)
                putExtra(AppConstants.EXTRA_PAUSE_REASON, reason)
                putExtra(AppConstants.EXTRA_DISABLE_ADB_NOW, disableAdbNow)
            }
            return startSafely(context, intent)
        }

        fun resume(context: Context): Boolean {
            val intent = Intent(context, AppMonitorService::class.java).apply {
                action = ACTION_RESUME_MONITOR
            }
            return startSafely(context, intent)
        }

        private fun startSafely(context: Context, intent: Intent): Boolean {
            return runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            }.getOrDefault(false)
        }
    }
}
