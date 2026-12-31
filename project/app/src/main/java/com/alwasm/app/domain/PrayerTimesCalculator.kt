package com.alwasm.app.domain

import com.alwasm.app.data.model.AsrMadhhab
import com.alwasm.app.data.model.CalculationMethod
import com.alwasm.app.data.model.PrayerType
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.chrono.HijrahChronology
import java.time.temporal.ChronoField
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

data class MoonPhase(
    val name: String,
    val illumination: Int
)

data class DailyPrayerSchedule(
    val date: LocalDate,
    val times: Map<PrayerType, LocalTime>,
    val midnight: LocalTime,
    val lastThirdStart: LocalTime,
    val dayLengthHours: Double,
    val moon: MoonPhase
)

data class NextPrayerStatus(
    val nextPrayer: PrayerType,
    val nextPrayerTime: LocalTime,
    val remainingDuration: Duration,
    val isTomorrow: Boolean
)

/**
 * حساب مواقيت الصلاة وأطوار القمر مطابقاً تماماً لملف المرجع Astro.kt.
 * المعيار المصري: الفجر 19.5° والعشاء 17.5°، والعصر بالظل المثل.
 */
object PrayerTimesCalculator {

    private fun jd(d: LocalDate): Double = d.toEpochDay() + 2440587.5 + 0.5

    fun calculateForDate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId = ZoneId.systemDefault(),
        method: CalculationMethod = CalculationMethod.LIBYAN_AWQAF,
        madhhab: AsrMadhhab = AsrMadhhab.MAJORITY
    ): DailyPrayerSchedule {
        val tz = ZonedDateTime.of(date, LocalTime.NOON, zoneId).offset.totalSeconds / 3600.0
        val dd = jd(date) - 2451545.0
        val g = Math.toRadians((357.529 + 0.98560028 * dd) % 360)
        val q = (280.459 + 0.98564736 * dd) % 360
        val l = Math.toRadians((q + 1.915 * sin(g) + 0.020 * sin(2 * g)) % 360)
        val e = Math.toRadians(23.439 - 0.00000036 * dd)
        val ra = (Math.toDegrees(atan2(cos(e) * sin(l), cos(l))) / 15 + 24) % 24
        val decl = asin(sin(e) * sin(l))
        val eqt = q / 15 - ra
        val phi = Math.toRadians(latitude)
        val noon = 12 + tz - longitude / 15 - eqt

        fun t(angleDeg: Double): Double {
            val a = Math.toRadians(angleDeg)
            val c = (sin(a) - sin(phi) * sin(decl)) / (cos(phi) * cos(decl))
            return acos(c.coerceIn(-1.0, 1.0)) * 180 / PI / 15
        }

        val asrAngle = Math.toDegrees(atan(1.0 / (madhhab.shadowFactor + tan(abs(phi - decl)))))
        val fajrHours = noon - t(-method.fajrAngle)
        val sunriseHours = noon - t(-0.833)
        val dhuhrHours = noon
        val asrHours = noon + t(asrAngle)
        val maghribHours = noon + t(-0.833)
        val ishaHours = if (method.ishaFixedMinutesAfterMaghrib != null) {
            maghribHours + method.ishaFixedMinutesAfterMaghrib / 60.0
        } else {
            noon + t(-method.ishaAngle)
        }

        val nightDurationHours = fixHour(fajrHours - maghribHours)
        val midnightHours = fixHour(maghribHours + nightDurationHours / 2.0)
        val lastThirdHours = fixHour(maghribHours + (2.0 * nightDurationHours) / 3.0)

        val times = linkedMapOf(
            PrayerType.FAJR to hoursToLocalTime(fajrHours),
            PrayerType.SUNRISE to hoursToLocalTime(sunriseHours),
            PrayerType.DHUHR to hoursToLocalTime(dhuhrHours),
            PrayerType.ASR to hoursToLocalTime(asrHours),
            PrayerType.MAGHRIB to hoursToLocalTime(maghribHours),
            PrayerType.ISHA to hoursToLocalTime(ishaHours)
        )

        return DailyPrayerSchedule(
            date = date,
            times = times,
            midnight = hoursToLocalTime(midnightHours),
            lastThirdStart = hoursToLocalTime(lastThirdHours),
            dayLengthHours = maghribHours - sunriseHours,
            moon = moon(date)
        )
    }

    fun nextPrayer(
        now: LocalDateTime,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId = ZoneId.systemDefault(),
        method: CalculationMethod = CalculationMethod.LIBYAN_AWQAF,
        madhhab: AsrMadhhab = AsrMadhhab.MAJORITY
    ): NextPrayerStatus {
        val todaySchedule = calculateForDate(now.toLocalDate(), latitude, longitude, zoneId, method, madhhab)
        val currentTime = now.toLocalTime()

        for ((prayer, time) in todaySchedule.times) {
            if (time.isAfter(currentTime)) {
                val remaining = Duration.between(now, LocalDateTime.of(now.toLocalDate(), time))
                return NextPrayerStatus(
                    nextPrayer = prayer,
                    nextPrayerTime = time,
                    remainingDuration = remaining,
                    isTomorrow = false
                )
            }
        }

        val tomorrow = now.toLocalDate().plusDays(1)
        val tomorrowSchedule = calculateForDate(tomorrow, latitude, longitude, zoneId, method, madhhab)
        val fajrTomorrow = tomorrowSchedule.times.getValue(PrayerType.FAJR)
        val remaining = Duration.between(now, LocalDateTime.of(tomorrow, fajrTomorrow))
        return NextPrayerStatus(
            nextPrayer = PrayerType.FAJR,
            nextPrayerTime = fajrTomorrow,
            remainingDuration = remaining,
            isTomorrow = true
        )
    }

    fun moon(d: LocalDate): MoonPhase {
        val syn = 29.530588853
        val age = ((jd(d) - 2451550.1) % syn + syn) % syn
        val ill = ((1 - cos(2 * PI * age / syn)) / 2 * 100).roundToInt()
        val name = when {
            age < 1.85 -> "محاق"
            age < 5.54 -> "هلال متزايد"
            age < 9.23 -> "تربيع أول"
            age < 12.92 -> "أحدب متزايد"
            age < 16.61 -> "بدر"
            age < 20.30 -> "أحدب متناقص"
            age < 23.99 -> "تربيع أخير"
            age < 27.68 -> "هلال متناقص"
            else -> "محاق"
        }
        return MoonPhase(name, ill)
    }

    fun formatTime(time: LocalTime, use24: Boolean): String {
        val hh = time.hour
        val mm = time.minute
        return if (use24) {
            String.format(Locale.US, "%02d:%02d", hh, mm)
        } else {
            val h12 = if (hh % 12 == 0) 12 else hh % 12
            val amPm = if (hh < 12) "ص" else "م"
            String.format(Locale.US, "%d:%02d %s", h12, mm, amPm)
        }
    }

    fun formatDurationHours(hours: Double): String {
        val totalMinutes = (hours * 60).roundToInt().coerceAtLeast(0)
        val hh = totalMinutes / 60
        val mm = totalMinutes % 60
        return "${hh} س ${mm} د"
    }

    private fun hoursToLocalTime(h: Double): LocalTime {
        val m = ((h * 60).roundToInt() % 1440 + 1440) % 1440
        return LocalTime.of(m / 60, m % 60)
    }

    private fun fixHour(h: Double): Double {
        val mod = h % 24.0
        return if (mod < 0) mod + 24.0 else mod
    }
}

object HijriDateHelper {
    private val hijriMonthsAr = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )

    fun formatHijri(date: LocalDate, dayOffset: Int = 0): String {
        val adjusted = date.plusDays(dayOffset.toLong())
        val hijri = HijrahChronology.INSTANCE.date(adjusted)
        val day = hijri.get(ChronoField.DAY_OF_MONTH)
        val monthIdx = (hijri.get(ChronoField.MONTH_OF_YEAR) - 1).coerceIn(0, 11)
        val year = hijri.get(ChronoField.YEAR_OF_ERA)
        return "$day ${hijriMonthsAr[monthIdx]} $year هـ"
    }
}
