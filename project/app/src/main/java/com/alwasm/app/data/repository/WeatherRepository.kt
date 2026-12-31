package com.alwasm.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alwasm.app.data.model.DailyForecastItem
import com.alwasm.app.data.model.HourlyForecastItem
import com.alwasm.app.data.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos

private val Context.weatherCacheDataStore: DataStore<Preferences> by preferencesDataStore(name = "alwasm_weather_cache")

class WeatherRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val CACHED_SNAPSHOT = stringPreferencesKey("cached_weather_snapshot")
    }

    suspend fun getCachedOrClimatology(location: ActiveLocationInfo): WeatherSnapshot {
        val raw = context.weatherCacheDataStore.data.first()[Keys.CACHED_SNAPSHOT]
        if (raw != null) {
            val cached = runCatching { json.decodeFromString<WeatherSnapshot>(raw) }.getOrNull()
            if (cached != null) {
                return cached.copy(isLiveFromNetwork = false)
            }
        }
        return buildClimatologyFallback(location)
    }

    suspend fun fetchLiveWeather(location: ActiveLocationInfo): Result<WeatherSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = buildString {
                    append("https://api.open-meteo.com/v1/forecast")
                    append("?latitude=${location.latitude}")
                    append("&longitude=${location.longitude}")
                    append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,surface_pressure,wind_speed_10m,wind_direction_10m")
                    append("&hourly=temperature_2m,weather_code,wind_speed_10m,precipitation_probability")
                    append("&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max,uv_index_max")
                    append("&timezone=auto")
                    append("&forecast_days=7")
                }

                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 9000
                    readTimeout = 9000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                }

                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        error("HTTP $code")
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val response = json.decodeFromString<OpenMeteoResponse>(body)
                    val snapshot = mapResponseToSnapshot(response, location)

                    context.weatherCacheDataStore.edit { prefs ->
                        prefs[Keys.CACHED_SNAPSHOT] = json.encodeToString(snapshot)
                    }
                    snapshot
                } finally {
                    conn.disconnect()
                }
            }
        }

    private fun mapResponseToSnapshot(
        dto: OpenMeteoResponse,
        location: ActiveLocationInfo
    ): WeatherSnapshot {
        val current = dto.current
        val nowHourPrefix = current.time.take(13)
        val startIndex = dto.hourly.time.indexOfFirst { it >= nowHourPrefix }.let {
            if (it >= 0) it else 0
        }

        val hourlyList = (startIndex until minOf(startIndex + 24, dto.hourly.time.size)).map { idx ->
            val iso = dto.hourly.time[idx]
            val hourText = iso.substringAfter("T", "00:00").take(5)
            HourlyForecastItem(
                isoTime = iso,
                hourLabel = hourText,
                temperatureC = dto.hourly.temperature2m.getOrElse(idx) { current.temperature2m },
                weatherCode = dto.hourly.weatherCode.getOrElse(idx) { current.weatherCode },
                windSpeedKmh = dto.hourly.windSpeed10m.getOrElse(idx) { current.windSpeed10m },
                precipitationProbability = dto.hourly.precipitationProbability.getOrElse(idx) { 0 }
            )
        }

        val arLocale = Locale.forLanguageTag("ar")
        val dailyList = dto.daily.time.indices.map { idx ->
            val dateStr = dto.daily.time[idx]
            val date = runCatching { LocalDate.parse(dateStr) }.getOrNull()
            val dayName = when {
                idx == 0 -> "اليوم"
                idx == 1 -> "غداً"
                date != null -> date.dayOfWeek.getDisplayName(TextStyle.FULL, arLocale)
                else -> dateStr
            }
            DailyForecastItem(
                isoDate = dateStr,
                dayNameAr = dayName,
                minTempC = dto.daily.temperature2mMin.getOrElse(idx) { current.temperature2m - 4 },
                maxTempC = dto.daily.temperature2mMax.getOrElse(idx) { current.temperature2m + 4 },
                weatherCode = dto.daily.weatherCode.getOrElse(idx) { current.weatherCode },
                precipitationSumMm = dto.daily.precipitationSum.getOrElse(idx) { 0.0 },
                maxWindKmh = dto.daily.windSpeed10mMax.getOrElse(idx) { current.windSpeed10m }
            )
        }

        val todayUv = dto.daily.uvIndexMax.firstOrNull() ?: 4.0

        return WeatherSnapshot(
            locationNameAr = location.displayNameAr,
            latitude = location.latitude,
            longitude = location.longitude,
            temperatureC = current.temperature2m,
            feelsLikeC = current.apparentTemperature,
            humidityPercent = current.relativeHumidity2m,
            windSpeedKmh = current.windSpeed10m,
            windDirectionDeg = current.windDirection10m,
            pressureHpa = current.surfacePressure,
            cloudCoverPercent = current.cloudCover,
            weatherCode = current.weatherCode,
            isDay = current.isDay == 1,
            uvIndex = todayUv,
            precipitationMm = current.precipitation,
            updatedEpochMillis = System.currentTimeMillis(),
            isLiveFromNetwork = true,
            hourly = hourlyList,
            daily = dailyList
        )
    }

    /**
     * نموذج مناخي تقديري لمناطق برقة يعمل عند غياب الاتصال بالإنترنت
     */
    fun buildClimatologyFallback(location: ActiveLocationInfo): WeatherSnapshot {
        val now = LocalDateTime.now()
        val month = now.monthValue
        // دورة حرارة موسمية تقريبية لساحل وجبل برقة
        val baseMonthTemp = when (month) {
            1 -> 13.5
            2 -> 14.5
            3 -> 16.5
            4 -> 19.5
            5 -> 23.0
            6 -> 26.5
            7 -> 28.0
            8 -> 28.5
            9 -> 26.0
            10 -> 22.5
            11 -> 18.0
            else -> 14.5
        }
        val elevationDrop = (location.elevationMeters / 100.0) * 0.65
        val diurnal = -3.5 * cos(Math.toRadians((now.hour - 14) * 15.0))
        val currentTemp = (baseMonthTemp - elevationDrop + diurnal)

        val hourly = (0 until 12).map { step ->
            val t = now.plusHours(step.toLong())
            val hDiurnal = -3.5 * cos(Math.toRadians((t.hour - 14) * 15.0))
            HourlyForecastItem(
                isoTime = t.toString(),
                hourLabel = String.format(Locale.US, "%02d:00", t.hour),
                temperatureC = baseMonthTemp - elevationDrop + hDiurnal,
                weatherCode = if (month in listOf(11, 12, 1, 2)) 2 else 1,
                windSpeedKmh = if (location.isCoastal) 18.0 else 13.0,
                precipitationProbability = if (month in listOf(11, 12, 1, 2)) 35 else 5
            )
        }

        val arLocale = Locale.forLanguageTag("ar")
        val daily = (0 until 7).map { offset ->
            val d = now.toLocalDate().plusDays(offset.toLong())
            val dayName = when (offset) {
                0 -> "اليوم"
                1 -> "غداً"
                else -> d.dayOfWeek.getDisplayName(TextStyle.FULL, arLocale)
            }
            DailyForecastItem(
                isoDate = d.toString(),
                dayNameAr = dayName,
                minTempC = baseMonthTemp - elevationDrop - 4.0,
                maxTempC = baseMonthTemp - elevationDrop + 4.0,
                weatherCode = if (month in listOf(11, 12, 1, 2)) 2 else 1,
                precipitationSumMm = if (month in listOf(12, 1)) 2.5 else 0.0,
                maxWindKmh = if (location.isCoastal) 22.0 else 16.0
            )
        }

        return WeatherSnapshot(
            locationNameAr = location.displayNameAr,
            latitude = location.latitude,
            longitude = location.longitude,
            temperatureC = currentTemp,
            feelsLikeC = currentTemp,
            humidityPercent = if (location.isCoastal) 66 else 52,
            windSpeedKmh = if (location.isCoastal) 17.0 else 12.0,
            windDirectionDeg = 320,
            pressureHpa = 1016.0,
            cloudCoverPercent = if (month in listOf(11, 12, 1, 2)) 40 else 15,
            weatherCode = if (month in listOf(11, 12, 1, 2)) 2 else 1,
            isDay = now.hour in 6..18,
            uvIndex = if (month in 5..9) 8.0 else 4.0,
            precipitationMm = 0.0,
            updatedEpochMillis = System.currentTimeMillis(),
            isLiveFromNetwork = false,
            hourly = hourly,
            daily = daily
        )
    }

    @Serializable
    private data class OpenMeteoResponse(
        val current: CurrentDto,
        val hourly: HourlyDto,
        val daily: DailyDto
    )

    @Serializable
    private data class CurrentDto(
        val time: String = "",
        @SerialName("temperature_2m") val temperature2m: Double = 20.0,
        @SerialName("relative_humidity_2m") val relativeHumidity2m: Int = 55,
        @SerialName("apparent_temperature") val apparentTemperature: Double = 20.0,
        @SerialName("is_day") val isDay: Int = 1,
        val precipitation: Double = 0.0,
        @SerialName("weather_code") val weatherCode: Int = 0,
        @SerialName("cloud_cover") val cloudCover: Int = 0,
        @SerialName("surface_pressure") val surfacePressure: Double = 1015.0,
        @SerialName("wind_speed_10m") val windSpeed10m: Double = 10.0,
        @SerialName("wind_direction_10m") val windDirection10m: Int = 0
    )

    @Serializable
    private data class HourlyDto(
        val time: List<String> = emptyList(),
        @SerialName("temperature_2m") val temperature2m: List<Double> = emptyList(),
        @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
        @SerialName("wind_speed_10m") val windSpeed10m: List<Double> = emptyList(),
        @SerialName("precipitation_probability") val precipitationProbability: List<Int> = emptyList()
    )

    @Serializable
    private data class DailyDto(
        val time: List<String> = emptyList(),
        @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
        @SerialName("temperature_2m_max") val temperature2mMax: List<Double> = emptyList(),
        @SerialName("temperature_2m_min") val temperature2mMin: List<Double> = emptyList(),
        @SerialName("precipitation_sum") val precipitationSum: List<Double> = emptyList(),
        @SerialName("wind_speed_10m_max") val windSpeed10mMax: List<Double> = emptyList(),
        @SerialName("uv_index_max") val uvIndexMax: List<Double> = emptyList()
    )
}
