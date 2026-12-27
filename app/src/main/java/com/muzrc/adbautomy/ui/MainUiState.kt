package com.muzrc.adbautomy.ui

import com.muzrc.adbautomy.data.ActivityLogEntry

data class MainUiState(
    val versionName: String = "1.0.0",
    val isDarkTheme: Boolean = true,
    val isServiceRunning: Boolean = false,
    val isWifiConnected: Boolean = false,
    val isAdbWifiEnabled: Boolean = false,
    val isWirelessSupported: Boolean = true,
    val localIpv4: String = "",
    val discoveredEndpoint: String = "",
    val isScanningPort: Boolean = false,
    val autoEnableOnWifi: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val autoStartShizuku: Boolean = true,
    val isShizukuInstalled: Boolean = false,
    val shizukuAuthToken: String = "",
    val isPaused: Boolean = false,
    val pauseReason: String = "",
    val remainingPauseSeconds: Long = 0L,
    val hasWriteSecureSettings: Boolean = false,
    val isBatteryUnrestricted: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isDevGuardInstalled: Boolean = false,
    val logs: List<ActivityLogEntry> = emptyList()
)
