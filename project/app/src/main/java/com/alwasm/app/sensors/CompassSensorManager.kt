package com.alwasm.app.sensors

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import com.alwasm.app.domain.GeoCalculator
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class CompassAccuracy(val labelAr: String, val needsCalibration: Boolean) {
    HIGH("دقة عالية", false),
    MEDIUM("دقة متوسطة", false),
    LOW("دقة منخفضة — حرّك الهاتف بشكل 8", true),
    UNRELIABLE("الحساس غير معاير — حرّك الهاتف بشكل 8", true),
    UNAVAILABLE("حساس البوصلة غير متوفر في هذا الجهاز", false)
}

data class CompassReading(
    val trueHeadingDegrees: Double,
    val magneticHeadingDegrees: Double,
    val declinationDegrees: Double,
    val accuracy: CompassAccuracy
)

class CompassSensorManager(private val context: Context) {

    fun observeHeading(
        latitude: Double,
        longitude: Double,
        altitudeMeters: Float = 0f
    ): Flow<CompassReading> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationVector == null && (accelerometer == null || magnetometer == null)) {
            trySend(
                CompassReading(
                    trueHeadingDegrees = 0.0,
                    magneticHeadingDegrees = 0.0,
                    declinationDegrees = 0.0,
                    accuracy = CompassAccuracy.UNAVAILABLE
                )
            )
            awaitClose { }
            return@callbackFlow
        }

        val geoField = GeomagneticField(
            latitude.toFloat(),
            longitude.toFloat(),
            altitudeMeters,
            System.currentTimeMillis()
        )
        val declination = geoField.declination.toDouble()

        var hasSmoothed = false
        var smoothedSin = 0.0
        var smoothedCos = 1.0
        val alpha = 0.18

        var currentAccuracy = CompassAccuracy.MEDIUM
        val accelData = FloatArray(3)
        val magData = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)

        fun emitHeading(rawMagneticDeg: Double) {
            val rad = Math.toRadians(rawMagneticDeg)
            if (!hasSmoothed) {
                smoothedSin = sin(rad)
                smoothedCos = cos(rad)
                hasSmoothed = true
            } else {
                smoothedSin += alpha * (sin(rad) - smoothedSin)
                smoothedCos += alpha * (cos(rad) - smoothedCos)
            }
            val smoothMag = GeoCalculator.normalizeDegrees(Math.toDegrees(atan2(smoothedSin, smoothedCos)))
            val trueDeg = GeoCalculator.normalizeDegrees(smoothMag + declination)
            trySend(
                CompassReading(
                    trueHeadingDegrees = trueDeg,
                    magneticHeadingDegrees = smoothMag,
                    declinationDegrees = declination,
                    accuracy = currentAccuracy
                )
            )
        }

        fun mapAccuracy(status: Int): CompassAccuracy = when (status) {
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> CompassAccuracy.HIGH
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> CompassAccuracy.MEDIUM
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> CompassAccuracy.LOW
            else -> CompassAccuracy.UNRELIABLE
        }

        val displayRotation = runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            wm.defaultDisplay.rotation
        }.getOrDefault(Surface.ROTATION_0)

        fun computeAzimuthFromMatrix(matrix: FloatArray): Double {
            when (displayRotation) {
                Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(
                    matrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remappedMatrix
                )
                Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(
                    matrix, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, remappedMatrix
                )
                Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(
                    matrix, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, remappedMatrix
                )
                else -> System.arraycopy(matrix, 0, remappedMatrix, 0, 9)
            }
            SensorManager.getOrientation(remappedMatrix, orientation)
            return GeoCalculator.normalizeDegrees(Math.toDegrees(orientation[0].toDouble()))
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        emitHeading(computeAzimuthFromMatrix(rotationMatrix))
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelData, 0, 3)
                        hasAccel = true
                        if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, accelData, magData)) {
                            emitHeading(computeAzimuthFromMatrix(rotationMatrix))
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magData, 0, 3)
                        hasMag = true
                        if (hasAccel && SensorManager.getRotationMatrix(rotationMatrix, null, accelData, magData)) {
                            emitHeading(computeAzimuthFromMatrix(rotationMatrix))
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                if (sensor.type == Sensor.TYPE_ROTATION_VECTOR || sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                    currentAccuracy = mapAccuracy(accuracy)
                }
            }
        }

        if (rotationVector != null) {
            sensorManager.registerListener(listener, rotationVector, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
