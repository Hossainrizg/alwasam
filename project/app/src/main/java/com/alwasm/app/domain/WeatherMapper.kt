package com.alwasm.app.domain

import com.alwasm.app.data.model.TemperatureUnit
import com.alwasm.app.data.model.WindSpeedUnit
import java.util.Locale

object WeatherMapper {

    fun wmoDescriptionAr(code: Int): String = when (code) {
        0 -> "سماء صافية"
        1 -> "صحو غالباً"
        2 -> "غائم جزئياً"
        3 -> "غائم كلياً"
        45, 48 -> "ضباب أو شبورة"
        51, 53, 55 -> "رذاذ خفيف إلى متوسط"
        56, 57 -> "رذاذ متجمد"
        61 -> "مطر خفيف"
        63 -> "مطر متوسط"
        65 -> "مطر غزير"
        66, 67 -> "مطر متجمد"
        71, 73, 75, 77 -> "تساقط ثلوج"
        80, 81, 82 -> "زخات مطر متفرقة"
        85, 86 -> "زخات ثلجية"
        95 -> "عاصفة رعدية"
        96, 99 -> "عاصفة رعدية مع برد"
        else -> "طقس متقلب"
    }

    /**
     * أسماء الرياح المتداولة في برقة وساحل ليبيا
     */
    fun barqaWindNameAr(directionDeg: Int): String {
        val norm = ((directionDeg % 360) + 360) % 360
        return when (norm) {
            in 338..360, in 0..22 -> "شمالي (بحري)"
            in 23..67 -> "شمالي شرقي"
            in 68..112 -> "شرقي"
            in 113..157 -> "جنوبي شرقي (شلوق)"
            in 158..202 -> "جنوبي (قبلي)"
            in 203..247 -> "جنوبي غربي"
            in 248..292 -> "غربي"
            else -> "شمالي غربي (غربي بحري)"
        }
    }

    fun seaConditionAr(windSpeedKmh: Double, isCoastal: Boolean): String {
        val prefix = if (isCoastal) "حالة البحر: " else "تقدير البحر الساحلي: "
        return when {
            windSpeedKmh < 12.0 -> "${prefix}هادئ (موج خفيف)"
            windSpeedKmh < 24.0 -> "${prefix}معتدل (صالح غالباً)"
            windSpeedKmh < 38.0 -> "${prefix}مائج نسبياً (حذر للقوارب)"
            else -> "${prefix}مضطرب وعالي الموج"
        }
    }

    fun formatTemperature(tempC: Double, unit: TemperatureUnit): String {
        val value = when (unit) {
            TemperatureUnit.CELSIUS -> tempC
            TemperatureUnit.FAHRENHEIT -> (tempC * 9.0 / 5.0) + 32.0
        }
        return String.format(Locale.US, "%.0f%s", value, unit.symbol)
    }

    fun formatWindSpeed(speedKmh: Double, unit: WindSpeedUnit): String {
        val value = when (unit) {
            WindSpeedUnit.KMH -> speedKmh
            WindSpeedUnit.KNOTS -> speedKmh * 0.539957
            WindSpeedUnit.MS -> speedKmh / 3.6
        }
        return String.format(Locale.US, "%.0f %s", value, unit.symbol)
    }
}
