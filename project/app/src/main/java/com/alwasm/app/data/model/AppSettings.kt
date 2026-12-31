package com.alwasm.app.data.model

import kotlinx.serialization.Serializable

enum class ThemePreference(val labelAr: String) {
    SYSTEM("نظام"),
    LIGHT("فاتح"),
    DARK("داكن")
}

enum class TemperatureUnit(val labelAr: String, val symbol: String) {
    CELSIUS("مئوية (°م)", "°م"),
    FAHRENHEIT("فهرنهايت (°ف)", "°ف")
}

enum class WindSpeedUnit(val labelAr: String, val symbol: String) {
    KMH("كم/ساعة", "كم/س"),
    KNOTS("عقدة بحرية", "عقدة"),
    MS("متر/ثانية", "م/ث")
}

enum class CoordinateFormat(val labelAr: String) {
    DECIMAL("عشري (DD)"),
    DMS("درجات ودقائق وثواني (DMS)")
}

enum class CalculationMethod(
    val labelAr: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaFixedMinutesAfterMaghrib: Int? = null
) {
    LIBYAN_AWQAF("الأوقاف الليبية (19.5° / 17.5°)", 19.5, 17.5),
    EGYPTIAN("الهيئة المصرية العامة للمساحة", 19.5, 17.5),
    MWL("رابطة العالم الإسلامي", 18.0, 17.0),
    UMM_AL_QURA("أم القرى (مكة المكرمة)", 18.5, 0.0, 90),
    ISNA("الجمعية الإسلامية بأمريكا الشمالية", 15.0, 15.0)
}

enum class AsrMadhhab(val labelAr: String, val shadowFactor: Int) {
    MAJORITY("الجمهور (المالكي / الشافعي / الحنبلي)", 1),
    HANAFI("المذهب الحنفي", 2)
}

@Serializable
enum class AdhanSoundMode(val labelAr: String) {
    FULL_ADHAN("أذان"),
    TAKBIR_ONLY("تكبير قصير"),
    SILENT_NOTIFICATION("إشعار صامت مع اهتزاز"),
    OFF("إيقاف")
}

@Serializable
enum class Muezzin(val labelAr: String) {
    MADINAH("المدينة المنورة"),
    MAKKAH("مكة المكرمة"),
    ABDULBASIT("عبد الباسط"),
    DOKALI("الدوكالي"),
    TAKBIR("تكبير قصير")
}

@Serializable
enum class PrayerType(
    val labelAr: String,
    val isObligatoryAdhan: Boolean
) {
    FAJR("الفجر", true),
    SUNRISE("الشروق", false),
    DHUHR("الظهر", true),
    ASR("العصر", true),
    MAGHRIB("المغرب", true),
    ISHA("العشاء", true)
}

data class AppSettings(
    val selectedCityId: String = "طبرق",
    val useGpsLocation: Boolean = false,
    val gpsLatitude: Double? = null,
    val gpsLongitude: Double? = null,
    val gpsAltitudeMeters: Double? = null,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val useDynamicColor: Boolean = false,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windSpeedUnit: WindSpeedUnit = WindSpeedUnit.KMH,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL,
    val calculationMethod: CalculationMethod = CalculationMethod.LIBYAN_AWQAF,
    val asrMadhhab: AsrMadhhab = AsrMadhhab.MAJORITY,
    val use24HourFormat: Boolean = false,
    val hijriDayOffset: Int = 0,
    val prePrayerReminderMinutes: Int = 10,
    val adhanEnabledGlobally: Boolean = true,
    val hapticQiblaFeedback: Boolean = true,
    val muezzin: Muezzin = Muezzin.ABDULBASIT,
    val adhanVolume: Float = 1f,
    val fontScale: Float = 1f,
    val prayerAdhanModes: Map<PrayerType, AdhanSoundMode> = mapOf(
        PrayerType.FAJR to AdhanSoundMode.FULL_ADHAN,
        PrayerType.DHUHR to AdhanSoundMode.FULL_ADHAN,
        PrayerType.ASR to AdhanSoundMode.FULL_ADHAN,
        PrayerType.MAGHRIB to AdhanSoundMode.FULL_ADHAN,
        PrayerType.ISHA to AdhanSoundMode.FULL_ADHAN
    )
)
