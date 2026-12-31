package com.alwasm.app.adhan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alwasm.app.AlWasmApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult = goAsync()
            val app = context.applicationContext as? AlWasmApplication
            if (app != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val settings = app.container.settingsRepository.currentSettings()
                        val location = app.container.settingsRepository.resolveActiveLocation(settings)
                        AdhanScheduler.scheduleUpcomingPrayers(context, settings, location)
                    } finally {
                        pendingResult.finish()
                    }
                }
            } else {
                pendingResult.finish()
            }
        }
    }
}
