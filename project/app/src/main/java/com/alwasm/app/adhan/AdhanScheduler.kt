package com.alwasm.app.adhan

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.alwasm.app.data.model.AdhanSoundMode
import com.alwasm.app.data.model.AppSettings
import com.alwasm.app.data.model.PrayerType
import com.alwasm.app.data.repository.ActiveLocationInfo
import com.alwasm.app.domain.PrayerTimesCalculator
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object AdhanScheduler {

    const val EXTRA_PRAYER_NAME = "extra_prayer_name"
    const val EXTRA_SOUND_MODE = "extra_sound_mode"
    const val EXTRA_IS_REMINDER = "extra_is_reminder"
    const val EXTRA_REMINDER_MINUTES = "extra_reminder_minutes"
    const val EXTRA_LOCATION_NAME = "extra_location_name"

    fun scheduleUpcomingPrayers(
        context: Context,
        settings: AppSettings,
        location: ActiveLocationInfo
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAllScheduled(context, alarmManager)

        if (!settings.adhanEnabledGlobally) return

        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        val today = LocalDate.now(zone)
        val daysToSchedule = listOf(today, today.plusDays(1))

        for ((dayOffset, date) in daysToSchedule.withIndex()) {
            val schedule = PrayerTimesCalculator.calculateForDate(
                date = date,
                latitude = location.latitude,
                longitude = location.longitude,
                zoneId = zone,
                method = settings.calculationMethod,
                madhhab = settings.asrMadhhab
            )

            for (prayer in PrayerType.entries.filter { it.isObligatoryAdhan }) {
                val mode = settings.prayerAdhanModes[prayer] ?: AdhanSoundMode.FULL_ADHAN
                if (mode == AdhanSoundMode.OFF) continue

                val prayerTime = schedule.times[prayer] ?: continue
                val triggerDateTime = LocalDateTime.of(date, prayerTime)
                if (triggerDateTime.isAfter(now.plusSeconds(15))) {
                    val requestCode = requestCodeFor(dayOffset, prayer, isReminder = false)
                    scheduleAlarm(
                        context = context,
                        alarmManager = alarmManager,
                        triggerAtMillis = triggerDateTime.atZone(zone).toInstant().toEpochMilli(),
                        requestCode = requestCode,
                        prayer = prayer,
                        mode = mode,
                        isReminder = false,
                        reminderMinutes = 0,
                        locationNameAr = location.displayNameAr
                    )
                }

                if (settings.prePrayerReminderMinutes > 0) {
                    val reminderTime = triggerDateTime.minusMinutes(settings.prePrayerReminderMinutes.toLong())
                    if (reminderTime.isAfter(now.plusSeconds(15))) {
                        val reqCode = requestCodeFor(dayOffset, prayer, isReminder = true)
                        scheduleAlarm(
                            context = context,
                            alarmManager = alarmManager,
                            triggerAtMillis = reminderTime.atZone(zone).toInstant().toEpochMilli(),
                            requestCode = reqCode,
                            prayer = prayer,
                            mode = AdhanSoundMode.SILENT_NOTIFICATION,
                            isReminder = true,
                            reminderMinutes = settings.prePrayerReminderMinutes,
                            locationNameAr = location.displayNameAr
                        )
                    }
                }
            }
        }
    }

    private fun scheduleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        requestCode: Int,
        prayer: PrayerType,
        mode: AdhanSoundMode,
        isReminder: Boolean,
        reminderMinutes: Int,
        locationNameAr: String
    ) {
        val intent = Intent(context, AdhanAlarmReceiver::class.java).apply {
            putExtra(EXTRA_PRAYER_NAME, prayer.name)
            putExtra(EXTRA_SOUND_MODE, mode.name)
            putExtra(EXTRA_IS_REMINDER, isReminder)
            putExtra(EXTRA_REMINDER_MINUTES, reminderMinutes)
            putExtra(EXTRA_LOCATION_NAME, locationNameAr)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canUseExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canUseExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun cancelAllScheduled(
        context: Context,
        alarmManager: AlarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    ) {
        for (dayOffset in 0..1) {
            for (prayer in PrayerType.entries.filter { it.isObligatoryAdhan }) {
                for (isReminder in listOf(false, true)) {
                    val intent = Intent(context, AdhanAlarmReceiver::class.java)
                    val pending = PendingIntent.getBroadcast(
                        context,
                        requestCodeFor(dayOffset, prayer, isReminder),
                        intent,
                        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                    )
                    if (pending != null) {
                        alarmManager.cancel(pending)
                        pending.cancel()
                    }
                }
            }
        }
    }

    private fun requestCodeFor(dayOffset: Int, prayer: PrayerType, isReminder: Boolean): Int {
        val base = 4000 + dayOffset * 100 + prayer.ordinal * 2
        return if (isReminder) base + 1 else base
    }
}
