package com.muzrc.adbautomy.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.muzrc.adbautomy.data.LogLevel
import com.muzrc.adbautomy.data.PrefsManager
import com.muzrc.adbautomy.service.AppMonitorService

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val prefs = PrefsManager(context)
        if (!prefs.autoStartOnBoot) {
            return
        }

        val label = if (action == Intent.ACTION_BOOT_COMPLETED) {
            "Peranti dihidupkan semula"
        } else {
            "Aplikasi selesai dikemas kini"
        }

        val started = AppMonitorService.start(context)
        if (started) {
            prefs.appendLog(LogLevel.INFO, "$label — servis pemantauan dihidupkan automatik.")
        } else {
            prefs.appendLog(
                LogLevel.WARN,
                "$label — sistem menyekat mula latar belakang; buka aplikasi untuk aktifkan servis."
            )
        }
    }
}
