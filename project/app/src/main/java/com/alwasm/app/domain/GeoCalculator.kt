package com.alwasm.app.domain

import com.alwasm.app.data.model.CoordinateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object GeoCalculator {
    const val KAABA_LAT = 21.4225
    const val KAABA_LON = 39.8262
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /**
     * زاوية القبلة بالدرجات من الشمال الحقيقي (دائرة عظمى نحو الكعبة) — مطابقة لـ Astro.qibla.
     */
    fun initialBearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2)
        val dl = Math.toRadians(lon2 - lon1)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun qiblaBearingDegrees(latitude: Double, longitude: Double): Double {
        val kl = Math.toRadians(KAABA_LAT)
        val kn = Math.toRadians(KAABA_LON)
        val p = Math.toRadians(latitude)
        val dl = kn - Math.toRadians(longitude)
        val y = sin(dl)
        val x = cos(p) * tan(kl) - sin(p) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    /**
     * المسافة إلى مكة المكرمة بالكيلومترات
     */
    fun distanceToMakkahKm(latitude: Double, longitude: Double): Double {
        return distanceMeters(latitude, longitude, KAABA_LAT, KAABA_LON) / 1000.0
    }

    /**
     * مسافة هافرساين بين نقطتين بالمتر
     */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dPhi = Math.toRadians(lat2 - lat1)
        val dLambda = Math.toRadians(lon2 - lon1)

        val a = sin(dPhi / 2.0) * sin(dPhi / 2.0) +
            cos(phi1) * cos(phi2) * sin(dLambda / 2.0) * sin(dLambda / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * الاتجاه الأولي على الدائرة العظمى من النقطة 1 إلى النقطة 2 بالدرجات [0, 360)
     */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)

        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = Math.toDegrees(atan2(y, x))
        return normalizeDegrees(theta)
    }

    fun normalizeDegrees(deg: Double): Double {
        val m = deg % 360.0
        return if (m < 0) m + 360.0 else m
    }

    /**
     * أقصر فرق زاوي موقّع من [fromDeg] إلى [toDeg] ضمن (-180, 180]
     */
    fun signedAngleDelta(fromDeg: Double, toDeg: Double): Double {
        var diff = normalizeDegrees(toDeg - fromDeg)
        if (diff > 180.0) diff -= 360.0
        return diff
    }

    fun cardinalDirectionAr(bearingDeg: Double): String {
        val dirs = listOf(
            "شمال", "شمال شرق", "شرق", "جنوب شرق",
            "جنوب", "جنوب غرب", "غرب", "شمال غرب"
        )
        val idx = (((normalizeDegrees(bearingDeg) + 22.5) / 45.0).toInt()) % 8
        return dirs[idx]
    }

    fun formatDistanceAr(meters: Double): String {
        return if (meters < 1000.0) {
            String.format(Locale.US, "%.0f م", meters)
        } else if (meters < 10_000.0) {
            String.format(Locale.US, "%.2f كم", meters / 1000.0)
        } else {
            String.format(Locale.US, "%.1f كم", meters / 1000.0)
        }
    }

    fun formatCoordinates(lat: Double, lon: Double, format: CoordinateFormat): String {
        return when (format) {
            CoordinateFormat.DECIMAL ->
                String.format(Locale.US, "%.5f°, %.5f°", lat, lon)
            CoordinateFormat.DMS ->
                "${toDms(lat, isLat = true)}  ${toDms(lon, isLat = false)}"
        }
    }

    private fun toDms(value: Double, isLat: Boolean): String {
        val hemi = if (isLat) {
            if (value >= 0) "ش" else "ج"
        } else {
            if (value >= 0) "ق" else "غ"
        }
        val absVal = abs(value)
        val deg = floor(absVal).toInt()
        val minFloat = (absVal - deg) * 60.0
        val min = floor(minFloat).toInt()
        val sec = (minFloat - min) * 60.0
        return String.format(Locale.US, "%d°%02d'%04.1f\"%s", deg, min, sec, hemi)
    }

    /**
     * يحلل الإحداثيات العشرية مثل "32.1194, 20.0868" أو "32.1194 20.0868"
     */
    fun parseCoordinatePair(input: String): Pair<Double, Double>? {
        val cleaned = input.trim().replace("،", ",")
        val parts = cleaned.split(",", " ", ";").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }
}
