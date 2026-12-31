package com.alwasm.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.alwasm.app.data.repository.SettingsRepository
import com.alwasm.app.data.repository.WaypointsRepository
import com.alwasm.app.data.repository.WeatherRepository
import com.alwasm.app.sensors.CompassSensorManager
import com.alwasm.app.sensors.LocationTracker

class AppContainer(context: Context) {
    val settingsRepository = SettingsRepository(context)
    val waypointsRepository = WaypointsRepository(context)
    val weatherRepository = WeatherRepository(context)
    val compassSensorManager = CompassSensorManager(context)
    val locationTracker = LocationTracker(context)
}

class AlWasmApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val adhanChannel = NotificationChannel(
                CHANNEL_ADHAN_ID,
                getString(R.string.notification_channel_adhan_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_adhan_desc)
                enableVibration(true)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDER_ID,
                getString(R.string.notification_channel_reminder_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notification_channel_reminder_desc)
            }

            nm.createNotificationChannel(adhanChannel)
            nm.createNotificationChannel(reminderChannel)
        }
    }

    companion object {
        const val CHANNEL_ADHAN_ID = "alwasm_adhan_channel"
        const val CHANNEL_REMINDER_ID = "alwasm_reminder_channel"
    }
}
