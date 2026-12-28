package com.muzrc.adbautomy.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.muzrc.adbautomy.core.AdbHelper
import com.muzrc.adbautomy.data.AppConstants
import com.muzrc.adbautomy.data.LogLevel
import com.muzrc.adbautomy.data.PrefsManager
import com.muzrc.adbautomy.service.AppMonitorService

class DevGuardReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val prefs = PrefsManager(context)

        when (action) {
            AppConstants.ACTION_DEVGUARD_PAUSE -> {
                val minutes = intent.getIntExtra(
                    AppConstants.EXTRA_PAUSE_MINUTES,
                    AppConstants.DEFAULT_PAUSE_MINUTES
                ).coerceIn(1, 180)
                val reason = intent.getStringExtra(AppConstants.EXTRA_PAUSE_REASON)
                    ?.takeIf { it.isNotBlank() }
                    ?: "Arahan DevGuard"
                val disableAdbNow = intent.getBooleanExtra(
                    AppConstants.EXTRA_DISABLE_ADB_NOW,
                    false
                )

                prefs.setPauseMinutes(minutes, reason)
                prefs.appendLog(
                    LogLevel.DEVGUARD,
                    "Dijeda selama $minutes minit ($reason)."
                )

                val handledByService = if (AppMonitorService.state.value.isServiceRunning) {
                    AppMonitorService.pause(
                        context = context,
                        minutes = minutes,
                        reason = reason,
                        disableAdbNow = disableAdbNow
                    )
                } else {
                    false
                }

                if (!handledByService) {
                    prefs.lastShizukuTriggerMs = 0L
                    AdbHelper.sendShizukuWatchdogPause(
                        context = context,
                        prefs = prefs,
                        durationMinutes = minutes,
                        reason = reason,
                        triggerLabel = "DevGuard_Pause"
                    )
                    if (disableAdbNow) {
                        AdbHelper.setAdbWifiEnabled(
                            context = context,
                            enabled = false,
                            prefs = prefs,
                            triggerLabel = reason
                        )
                    }
                }
            }

            AppConstants.ACTION_DEVGUARD_RESUME -> {
                prefs.clearPause()
                prefs.appendLog(
                    LogLevel.DEVGUARD,
                    "Isyarat sambung diterima daripada DevGuard."
                )

                val handledByService = if (AppMonitorService.state.value.isServiceRunning) {
                    AppMonitorService.resume(context)
                } else {
                    false
                }

                if (!handledByService) {
                    AdbHelper.sendShizukuWatchdogResume(
                        context = context,
                        prefs = prefs,
                        reason = "DevGuard Sambung",
                        autoStart = false,
                        triggerLabel = "DevGuard_Resume"
                    )
                    AdbHelper.evaluateAutoEnable(
                        context = context,
                        prefs = prefs,
                        triggerLabel = "DevGuard Sambung"
                    )
                    AdbHelper.sendShizukuStartBroadcast(
                        context = context,
                        prefs = prefs,
                        triggerLabel = "DevGuard_Resume",
                        force = false,
                        bypassCooldown = true
                    )
                }
            }
        }
    }
}
