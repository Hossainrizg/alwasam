package com.alwasm.app.adhan

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.alwasm.app.AlWasmApplication
import com.alwasm.app.MainActivity
import com.alwasm.app.R
import com.alwasm.app.data.model.AdhanSoundMode
import com.alwasm.app.data.model.PrayerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AdhanAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra(AdhanScheduler.EXTRA_PRAYER_NAME) ?: PrayerType.DHUHR.name
        val modeName = intent.getStringExtra(AdhanScheduler.EXTRA_SOUND_MODE) ?: AdhanSoundMode.FULL_ADHAN.name
        val isReminder = intent.getBooleanExtra(AdhanScheduler.EXTRA_IS_REMINDER, false)
        val reminderMinutes = intent.getIntExtra(AdhanScheduler.EXTRA_REMINDER_MINUTES, 10)
        val locationName = intent.getStringExtra(AdhanScheduler.EXTRA_LOCATION_NAME) ?: "برقة"

        val prayer = runCatching { PrayerType.valueOf(prayerName) }.getOrDefault(PrayerType.DHUHR)
        val mode = runCatching { AdhanSoundMode.valueOf(modeName) }.getOrDefault(AdhanSoundMode.FULL_ADHAN)

        if (isReminder) {
            postReminderNotification(context, prayer, reminderMinutes, locationName)
        } else {
            val serviceIntent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = AdhanPlaybackService.ACTION_START_ADHAN
                putExtra(AdhanScheduler.EXTRA_PRAYER_NAME, prayer.name)
                putExtra(AdhanScheduler.EXTRA_SOUND_MODE, mode.name)
                putExtra(AdhanScheduler.EXTRA_LOCATION_NAME, locationName)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        }

        // إعادة جدولة الصلوات القادمة
        val pendingResult = goAsync()
        val app = context.applicationContext as? AlWasmApplication
        if (app != null) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = app.container.settingsRepository.currentSettings()
                    val activeLocation = app.container.settingsRepository.resolveActiveLocation(settings)
                    AdhanScheduler.scheduleUpcomingPrayers(context, settings, activeLocation)
                } finally {
                    pendingResult.finish()
                }
            }
        } else {
            pendingResult.finish()
        }
    }

    private fun postReminderNotification(
        context: Context,
        prayer: PrayerType,
        minutes: Int,
        locationName: String
    ) {
        val openIntent = PendingIntent.getActivity(
            context,
            2001,
            Intent(context, MainActivity::class.java).putExtra("open_tab", 1).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, AlWasmApplication.CHANNEL_REMINDER_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("اقترب وقت صلاة ${prayer.labelAr}")
            .setContentText("متبقي $minutes دقيقة على الأذان حسب توقيت $locationName")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(3000 + prayer.ordinal, notification)
    }
}
