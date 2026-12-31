package com.alwasm.app.adhan

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.alwasm.app.AlWasmApplication
import com.alwasm.app.MainActivity
import com.alwasm.app.R
import com.alwasm.app.data.model.AdhanSoundMode
import com.alwasm.app.data.model.PrayerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class AdhanPlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    private var activeRingtone: Ringtone? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ADHAN -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START_ADHAN, ACTION_TEST_ADHAN -> {
                val prayerName = intent.getStringExtra(AdhanScheduler.EXTRA_PRAYER_NAME) ?: PrayerType.DHUHR.name
                val modeName = intent.getStringExtra(AdhanScheduler.EXTRA_SOUND_MODE) ?: AdhanSoundMode.FULL_ADHAN.name
                val locationName = intent.getStringExtra(AdhanScheduler.EXTRA_LOCATION_NAME) ?: "برقة"

                val prayer = runCatching { PrayerType.valueOf(prayerName) }.getOrDefault(PrayerType.DHUHR)
                val mode = runCatching { AdhanSoundMode.valueOf(modeName) }.getOrDefault(AdhanSoundMode.FULL_ADHAN)
                val isTest = intent.action == ACTION_TEST_ADHAN

                val notification = buildNotification(prayer, locationName, isTest)
                startForeground(NOTIFICATION_ID, notification)
                startSoundAndVibration(mode)
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(
        prayer: PrayerType,
        locationName: String,
        isTest: Boolean
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            1001,
            Intent(this, MainActivity::class.java).putExtra("open_tab", 1).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1002,
            Intent(this, AdhanPlaybackService::class.java).apply { action = ACTION_STOP_ADHAN },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isTest) {
            "تجربة مؤذن الوسم"
        } else {
            "حان الآن موعد صلاة ${prayer.labelAr}"
        }
        val body = "توقيت $locationName • اضغط لإيقاف التنبيه"

        return NotificationCompat.Builder(this, AlWasmApplication.CHANNEL_ADHAN_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.stop_adhan), stopIntent)
            .build()
    }

    private fun startSoundAndVibration(mode: AdhanSoundMode) {
        playbackJob?.cancel()
        stopRingtone()

        triggerGentleVibration()

        playbackJob = scope.launch {
            when (mode) {
                AdhanSoundMode.SILENT_NOTIFICATION -> {
                    delay(4000)
                }
                AdhanSoundMode.TAKBIR_ONLY -> {
                    playAdhanRecording(shortTakbir = true)
                }
                AdhanSoundMode.FULL_ADHAN -> {
                    playAdhanRecording(shortTakbir = false)
                }
                AdhanSoundMode.OFF -> Unit
            }
            stopPlaybackAndSelf()
        }
    }

    private var mediaPlayer: android.media.MediaPlayer? = null

    private suspend fun playAdhanRecording(shortTakbir: Boolean) {
        val settings = runCatching {
            (application as AlWasmApplication).container.settingsRepository.currentSettings()
        }.getOrNull()
        val resId = when (settings?.muezzin) {
            com.alwasm.app.data.model.Muezzin.MADINAH -> R.raw.adhan_madinah
            com.alwasm.app.data.model.Muezzin.MAKKAH -> R.raw.adhan_makkah
            com.alwasm.app.data.model.Muezzin.DOKALI -> R.raw.adhan_dokali
            else -> R.raw.adhan_abdulbasit
        }
        val volume = settings?.adhanVolume ?: 1f
        val done = kotlinx.coroutines.CompletableDeferred<Unit>()
        runCatching {
            mediaPlayer = android.media.MediaPlayer.create(this, resId)?.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setVolume(volume, volume)
                setOnCompletionListener { done.complete(Unit) }
                start()
            }
        }
        if (shortTakbir || settings?.muezzin == com.alwasm.app.data.model.Muezzin.TAKBIR) {
            delay(15_000)
        } else {
            done.await()
        }
    }

    private fun playSystemNotificationRingtone() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val ringtone = RingtoneManager.getRingtone(applicationContext, uri)
            ringtone?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            activeRingtone = ringtone
            ringtone?.play()
        }
    }

    /**
     * نغمة مؤذن هادئة مولدة برمجياً (تغني عن ملفات صوت خارجية كبيرة)
     */
    private fun playHarmonicChime(repeatCount: Int) {
        runCatching {
            val sampleRate = 22050
            val notesHz = listOf(440.0, 523.25, 587.33, 659.25)
            val noteDurationSec = 0.35
            val samplesPerNote = (sampleRate * noteDurationSec).toInt()
            val totalSamples = samplesPerNote * notesHz.size
            val pcm = ShortArray(totalSamples)

            notesHz.forEachIndexed { idx, freq ->
                val offset = idx * samplesPerNote
                for (i in 0 until samplesPerNote) {
                    val t = i.toDouble() / sampleRate
                    val env = sin(PI * i.toDouble() / samplesPerNote)
                    val sample = (sin(2.0 * PI * freq * t) * 0.45 +
                        sin(4.0 * PI * freq * t) * 0.15) * env
                    pcm[offset + i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            repeat(repeatCount) {
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((notesHz.size * noteDurationSec * 1000).toLong() + 300L)
                track.stop()
                track.reloadStaticData()
            }
            track.release()
        }
    }

    private fun triggerGentleVibration() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 300, 200, 450), -1)
            vibrator.vibrate(effect)
        }
    }

    private fun stopRingtone() {
        runCatching {
            activeRingtone?.stop()
            activeRingtone = null
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    private fun stopPlaybackAndSelf() {
        playbackJob?.cancel()
        stopRingtone()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopRingtone()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ADHAN = "com.alwasm.app.action.START_ADHAN"
        const val ACTION_TEST_ADHAN = "com.alwasm.app.action.TEST_ADHAN"
        const val ACTION_STOP_ADHAN = "com.alwasm.app.action.STOP_ADHAN"
        private const val NOTIFICATION_ID = 9001
    }
}
