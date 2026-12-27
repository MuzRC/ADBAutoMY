package com.muzrc.adbautomy.updater

data class UpdateInfo(
    val latestVersion: String,
    val versionCode: Int,
    val releaseNotes: String,
    val downloadUrl: String
)

enum class UpdateCheckStatus {
    IDLE,
    CHECKING,
    UPDATE_AVAILABLE,
    UP_TO_DATE,
    ERROR
}

data class UpdateCheckState(
    val status: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val info: UpdateInfo? = null,
    val message: String = "",
    val checkedAtMs: Long = 0L
)

enum class DownloadStatus {
    IDLE,
    PREPARING,
    DOWNLOADING,
    COMPLETED,
    CANCELLED,
    FAILED
}

data class DownloadState(
    val status: DownloadStatus = DownloadStatus.IDLE,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val targetVersion: String = "",
    val apkPath: String = "",
    val message: String = "",
    val autoInstallAttempted: Boolean = false,
    val needsInstallPermission: Boolean = false
)
