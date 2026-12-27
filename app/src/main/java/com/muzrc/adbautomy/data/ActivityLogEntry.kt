package com.muzrc.adbautomy.data

enum class LogLevel {
    INFO,
    SUCCESS,
    WARN,
    DEVGUARD
}

data class ActivityLogEntry(
    val timestampMs: Long,
    val level: LogLevel,
    val message: String
)
