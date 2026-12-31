package com.alwasm.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alwasm.app.data.model.AdhanSoundMode
import com.alwasm.app.data.model.AppSettings
import com.alwasm.app.data.model.AsrMadhhab
import com.alwasm.app.data.model.CalculationMethod
import com.alwasm.app.data.model.CoordinateFormat
import com.alwasm.app.data.model.CyrenaicaCities
import com.alwasm.app.data.model.PrayerType
import com.alwasm.app.data.model.TemperatureUnit
import com.alwasm.app.data.model.ThemePreference
import com.alwasm.app.data.model.WindSpeedUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "alwasm_settings")

data class ActiveLocationInfo(
    val displayNameAr: String,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Int,
    val isCoastal: Boolean,
    val isGps: Boolean
)

class SettingsRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val SELECTED_CITY_ID = stringPreferencesKey("selected_city_id")
        val USE_GPS = booleanPreferencesKey("use_gps_location")
        val GPS_LAT = doublePreferencesKey("gps_lat")
        val GPS_LON = doublePreferencesKey("gps_lon")
        val GPS_ALT = doublePreferencesKey("gps_alt")
        val THEME = stringPreferencesKey("theme_preference")
        val DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val WIND_UNIT = stringPreferencesKey("wind_unit")
        val COORD_FORMAT = stringPreferencesKey("coord_format")
        val CALC_METHOD = stringPreferencesKey("calc_method")
        val ASR_MADHHAB = stringPreferencesKey("asr_madhhab")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val HIJRI_OFFSET = intPreferencesKey("hijri_offset")
        val PRE_PRAYER_MINUTES = intPreferencesKey("pre_prayer_minutes")
        val ADHAN_ENABLED = booleanPreferencesKey("adhan_enabled_globally")
        val HAPTIC_QIBLA = booleanPreferencesKey("haptic_qibla")
        val MUEZZIN = stringPreferencesKey("muezzin")
        val ADHAN_VOLUME = floatPreferencesKey("adhan_volume")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val PRAYER_MODES = stringPreferencesKey("prayer_adhan_modes")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val defaultSettings = AppSettings()
        val modesJson = prefs[Keys.PRAYER_MODES]
        val decodedModes = if (modesJson != null) {
            runCatching { json.decodeFromString<Map<PrayerType, AdhanSoundMode>>(modesJson) }
                .getOrDefault(defaultSettings.prayerAdhanModes)
        } else {
            defaultSettings.prayerAdhanModes
        }

        AppSettings(
            selectedCityId = prefs[Keys.SELECTED_CITY_ID] ?: defaultSettings.selectedCityId,
            useGpsLocation = prefs[Keys.USE_GPS] ?: defaultSettings.useGpsLocation,
            gpsLatitude = prefs[Keys.GPS_LAT],
            gpsLongitude = prefs[Keys.GPS_LON],
            gpsAltitudeMeters = prefs[Keys.GPS_ALT],
            themePreference = enumOrDefault(prefs[Keys.THEME], defaultSettings.themePreference),
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: defaultSettings.useDynamicColor,
            temperatureUnit = enumOrDefault(prefs[Keys.TEMP_UNIT], defaultSettings.temperatureUnit),
            windSpeedUnit = enumOrDefault(prefs[Keys.WIND_UNIT], defaultSettings.windSpeedUnit),
            coordinateFormat = enumOrDefault(prefs[Keys.COORD_FORMAT], defaultSettings.coordinateFormat),
            calculationMethod = enumOrDefault(prefs[Keys.CALC_METHOD], defaultSettings.calculationMethod),
            asrMadhhab = enumOrDefault(prefs[Keys.ASR_MADHHAB], defaultSettings.asrMadhhab),
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: defaultSettings.use24HourFormat,
            hijriDayOffset = (prefs[Keys.HIJRI_OFFSET] ?: 0).coerceIn(-2, 2),
            prePrayerReminderMinutes = prefs[Keys.PRE_PRAYER_MINUTES] ?: 10,
            adhanEnabledGlobally = prefs[Keys.ADHAN_ENABLED] ?: true,
            hapticQiblaFeedback = prefs[Keys.HAPTIC_QIBLA] ?: true,
            muezzin = enumOrDefault(prefs[Keys.MUEZZIN], defaultSettings.muezzin),
            adhanVolume = prefs[Keys.ADHAN_VOLUME] ?: 1f,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1f,
            prayerAdhanModes = decodedModes
        )
    }

    suspend fun currentSettings(): AppSettings = settingsFlow.first()

    suspend fun selectCity(cityId: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SELECTED_CITY_ID] = cityId
            prefs[Keys.USE_GPS] = false
        }
    }

    suspend fun updateGpsLocation(lat: Double, lon: Double, alt: Double?, enableGps: Boolean = true) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.GPS_LAT] = lat
            prefs[Keys.GPS_LON] = lon
            if (alt != null) prefs[Keys.GPS_ALT] = alt
            prefs[Keys.USE_GPS] = enableGps
        }
    }

    suspend fun setUseGps(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_GPS] = enabled }
    }

    suspend fun setThemePreference(pref: ThemePreference) {
        context.settingsDataStore.edit { it[Keys.THEME] = pref.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.settingsDataStore.edit { it[Keys.TEMP_UNIT] = unit.name }
    }

    suspend fun setWindSpeedUnit(unit: WindSpeedUnit) {
        context.settingsDataStore.edit { it[Keys.WIND_UNIT] = unit.name }
    }

    suspend fun setCoordinateFormat(format: CoordinateFormat) {
        context.settingsDataStore.edit { it[Keys.COORD_FORMAT] = format.name }
    }

    suspend fun setCalculationMethod(method: CalculationMethod) {
        context.settingsDataStore.edit { it[Keys.CALC_METHOD] = method.name }
    }

    suspend fun setAsrMadhhab(madhhab: AsrMadhhab) {
        context.settingsDataStore.edit { it[Keys.ASR_MADHHAB] = madhhab.name }
    }

    suspend fun setUse24HourFormat(use24: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_24_HOUR] = use24 }
    }

    suspend fun setHijriOffset(offset: Int) {
        context.settingsDataStore.edit { it[Keys.HIJRI_OFFSET] = offset.coerceIn(-2, 2) }
    }

    suspend fun setPrePrayerReminderMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[Keys.PRE_PRAYER_MINUTES] = minutes.coerceIn(0, 45) }
    }

    suspend fun setAdhanEnabledGlobally(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ADHAN_ENABLED] = enabled }
    }

    suspend fun setHapticQiblaFeedback(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTIC_QIBLA] = enabled }
    }

    suspend fun setMuezzin(muezzin: com.alwasm.app.data.model.Muezzin) {
        context.settingsDataStore.edit { it[Keys.MUEZZIN] = muezzin.name }
    }

    suspend fun setAdhanVolume(volume: Float) {
        context.settingsDataStore.edit { it[Keys.ADHAN_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setFontScale(scale: Float) {
        context.settingsDataStore.edit { it[Keys.FONT_SCALE] = scale }
    }

    suspend fun setPrayerAdhanMode(prayer: PrayerType, mode: AdhanSoundMode) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.PRAYER_MODES]?.let {
                runCatching { json.decodeFromString<Map<PrayerType, AdhanSoundMode>>(it) }.getOrNull()
            } ?: AppSettings().prayerAdhanModes
            val updated = current.toMutableMap().apply { put(prayer, mode) }
            prefs[Keys.PRAYER_MODES] = json.encodeToString(updated)
        }
    }

    fun resolveActiveLocation(settings: AppSettings): ActiveLocationInfo {
        val city = CyrenaicaCities.findById(settings.selectedCityId)
        val lat = settings.gpsLatitude
        val lon = settings.gpsLongitude
        return if (settings.useGpsLocation && lat != null && lon != null) {
            ActiveLocationInfo(
                displayNameAr = "موقعي الحالي (${city.nameAr} وما حولها)",
                latitude = lat,
                longitude = lon,
                elevationMeters = settings.gpsAltitudeMeters?.toInt() ?: city.elevationMeters,
                isCoastal = city.isCoastal,
                isGps = true
            )
        } else {
            ActiveLocationInfo(
                displayNameAr = city.nameAr,
                latitude = city.latitude,
                longitude = city.longitude,
                elevationMeters = city.elevationMeters,
                isCoastal = city.isCoastal,
                isGps = false
            )
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
