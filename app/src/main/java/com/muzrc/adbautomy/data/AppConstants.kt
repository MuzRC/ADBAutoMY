package com.muzrc.adbautomy.data

object AppConstants {
    const val PREFS_NAME = "adbautomy_prefs"

    // Protokol kerjasama DevGuard <-> ADBAutoMY
    const val DEVGUARD_PACKAGE = "com.muzrc.devguard"
    const val ACTION_DEVGUARD_PAUSE = "com.muzrc.adbautomy.ACTION_PAUSE"
    const val ACTION_DEVGUARD_RESUME = "com.muzrc.adbautomy.ACTION_RESUME"
    const val EXTRA_PAUSE_MINUTES = "pause_minutes"
    const val EXTRA_PAUSE_REASON = "pause_reason"
    const val EXTRA_DISABLE_ADB_NOW = "disable_adb_now"
    const val DEFAULT_PAUSE_MINUTES = 15

    // Integrasi Auto-Start Shizuku melalui Broadcast Intent
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val SHIZUKU_ACTION_START = "moe.shizuku.privileged.api.START"
    const val SHIZUKU_EXTRA_AUTH = "auth"
    const val SHIZUKU_EXTRA_SOURCE = "source"
    const val SHIZUKU_SOURCE_PREFIX = "ADBAutoMY"
    const val SHIZUKU_AUTO_START_COOLDOWN_MS = 60_000L
    const val SHIZUKU_TRIGGER_DELAY_MS = 1_500L
    const val SHIZUKU_ACTION_WATCHDOG_PAUSE = "moe.shizuku.privileged.api.WATCHDOG_PAUSE"
    const val SHIZUKU_ACTION_WATCHDOG_RESUME = "moe.shizuku.privileged.api.WATCHDOG_RESUME"
    const val SHIZUKU_ACTION_WATCHDOG_EVENT = "moe.shizuku.privileged.api.WATCHDOG_EVENT"
    const val SHIZUKU_EXTRA_DURATION_MIN = "duration_min"
    const val SHIZUKU_EXTRA_REASON = "reason"
    const val SHIZUKU_EXTRA_AUTO_START = "auto_start"
    const val SHIZUKU_BACKUP_DELAY_MS = 12_000L

    // Konfigurasi Wireless Debugging & mDNS
    const val SETTING_ADB_WIFI_ENABLED = "adb_wifi_enabled"
    const val NSD_ADB_TLS_CONNECT = "_adb-tls-connect._tcp."
    const val MAX_LOG_ENTRIES = 50
    const val NSD_SCAN_TIMEOUT_MS = 12_000L

    // Notifikasi Foreground Service ringan
    const val MONITOR_CHANNEL_ID = "adbautomy_monitor_channel"
    const val MONITOR_NOTIFICATION_ID = 1001

    // Sumber rasmi In-App Updater (Fasa 4)
    const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/MuzRC/ADBAutoMY/main/version.json"

    // Arahan grant sekali melalui ADB
    const val ADB_GRANT_COMMAND =
        "adb shell pm grant com.muzrc.adbautomy android.permission.WRITE_SECURE_SETTINGS"
}
