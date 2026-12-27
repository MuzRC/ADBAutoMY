package com.muzrc.adbautomy.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(
            AppConstants.PREFS_NAME,
            Context.MODE_PRIVATE
        )

    var autoEnableOnWifi: Boolean
        get() = prefs.getBoolean(KEY_AUTO_ENABLE_WIFI, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_ENABLE_WIFI, value).apply()

    var autoStartOnBoot: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START_BOOT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_START_BOOT, value).apply()

    var autoStartShizuku: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START_SHIZUKU, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_START_SHIZUKU, value).apply()

    var shizukuAuthToken: String
        get() = prefs.getString(KEY_SHIZUKU_AUTH_TOKEN, "")?.trim() ?: ""
        set(value) = prefs.edit().putString(KEY_SHIZUKU_AUTH_TOKEN, value.trim()).apply()

    var lastShizukuTriggerMs: Long
        get() = prefs.getLong(KEY_LAST_SHIZUKU_TRIGGER_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SHIZUKU_TRIGGER_MS, value).apply()

    var isDarkTheme: Boolean
        get() = prefs.getBoolean(KEY_DARK_THEME, true)
        set(value) = prefs.edit().putBoolean(KEY_DARK_THEME, value).apply()

    var lastKnownEndpoint: String
        get() = prefs.getString(KEY_LAST_ENDPOINT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_ENDPOINT, value).apply()

    var lastKnownWifiName: String
        get() = prefs.getString(KEY_LAST_WIFI_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_WIFI_NAME, value).apply()

    var pauseUntilMs: Long
        get() = prefs.getLong(KEY_PAUSE_UNTIL_MS, 0L)
        private set(value) = prefs.edit().putLong(KEY_PAUSE_UNTIL_MS, value).apply()

    var pauseReason: String
        get() = prefs.getString(KEY_PAUSE_REASON, "") ?: ""
        private set(value) = prefs.edit().putString(KEY_PAUSE_REASON, value).apply()

    fun isPausedNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = pauseUntilMs
        if (until <= 0L) return false
        if (nowMs >= until) {
            clearPause()
            return false
        }
        return true
    }

    fun remainingPauseSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val diff = pauseUntilMs - nowMs
        return if (diff > 0L) (diff / 1000L) else 0L
    }

    fun setPauseMinutes(minutes: Int, reason: String) {
        val safeMinutes = minutes.coerceIn(1, 180)
        val until = System.currentTimeMillis() + (safeMinutes * 60_000L)
        prefs.edit()
            .putLong(KEY_PAUSE_UNTIL_MS, until)
            .putString(KEY_PAUSE_REASON, reason)
            .apply()
    }

    fun clearPause() {
        prefs.edit()
            .putLong(KEY_PAUSE_UNTIL_MS, 0L)
            .putString(KEY_PAUSE_REASON, "")
            .apply()
    }

    @Synchronized
    fun appendLog(level: LogLevel, message: String) {
        val current = getLogs().toMutableList()
        current.add(
            0,
            ActivityLogEntry(
                timestampMs = System.currentTimeMillis(),
                level = level,
                message = message.trim()
            )
        )
        val trimmed = current.take(AppConstants.MAX_LOG_ENTRIES)
        val jsonArray = JSONArray()
        for (entry in trimmed) {
            val obj = JSONObject().apply {
                put("t", entry.timestampMs)
                put("l", entry.level.name)
                put("m", entry.message)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString(KEY_ACTIVITY_LOGS, jsonArray.toString()).apply()
    }

    @Synchronized
    fun getLogs(): List<ActivityLogEntry> {
        val raw = prefs.getString(KEY_ACTIVITY_LOGS, null) ?: return emptyList()
        val result = mutableListOf<ActivityLogEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val ts = obj.optLong("t", 0L)
                val levelName = obj.optString("l", LogLevel.INFO.name)
                val level = runCatching { LogLevel.valueOf(levelName) }.getOrDefault(LogLevel.INFO)
                val msg = obj.optString("m", "")
                if (msg.isNotEmpty()) {
                    result.add(ActivityLogEntry(ts, level, msg))
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return result
    }

    @Synchronized
    fun clearLogs() {
        prefs.edit().remove(KEY_ACTIVITY_LOGS).apply()
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val KEY_AUTO_ENABLE_WIFI = "auto_enable_wifi"
        const val KEY_AUTO_START_BOOT = "auto_start_boot"
        const val KEY_AUTO_START_SHIZUKU = "auto_start_shizuku"
        const val KEY_SHIZUKU_AUTH_TOKEN = "shizuku_auth_token"
        const val KEY_LAST_SHIZUKU_TRIGGER_MS = "last_shizuku_trigger_ms"
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_LAST_ENDPOINT = "last_endpoint"
        const val KEY_LAST_WIFI_NAME = "last_wifi_name"
        const val KEY_PAUSE_UNTIL_MS = "pause_until_ms"
        const val KEY_PAUSE_REASON = "pause_reason"
        const val KEY_ACTIVITY_LOGS = "activity_logs_json"
    }
}
