package com.alwasm.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class WeatherSnapshot(
    val locationNameAr: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val windDirectionDeg: Int,
    val pressureHpa: Double,
    val cloudCoverPercent: Int,
    val weatherCode: Int,
    val isDay: Boolean,
    val uvIndex: Double,
    val precipitationMm: Double,
    val updatedEpochMillis: Long,
    val isLiveFromNetwork: Boolean,
    val hourly: List<HourlyForecastItem>,
    val daily: List<DailyForecastItem>
)

@Serializable
data class HourlyForecastItem(
    val isoTime: String,
    val hourLabel: String,
    val temperatureC: Double,
    val weatherCode: Int,
    val windSpeedKmh: Double,
    val precipitationProbability: Int
)

@Serializable
data class DailyForecastItem(
    val isoDate: String,
    val dayNameAr: String,
    val minTempC: Double,
    val maxTempC: Double,
    val weatherCode: Int,
    val precipitationSumMm: Double,
    val maxWindKmh: Double
)
