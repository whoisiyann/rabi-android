package com.rabicheck.app.ui.centers

import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.rabicheck.app.data.model.ClinicPoint
import kotlinx.coroutines.awaitCancellation
import kotlin.math.atan2

// Smooth turns across north
internal fun smoothHeading(previous: Float?, degrees: Float): Float {
    val next = (degrees % 360f + 360f) % 360f
    if (previous == null) return next
    val delta = (next - previous + 540f) % 360f - 180f
    return (previous + delta * 0.28f + 360f) % 360f
}

// Listen only during active positioning
internal suspend fun CenterMapView.watchHeading(point: ClinicPoint) {
    val manager = context.getSystemService(SensorManager::class.java) ?: return
    val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR) ?: return
    val field = GeomagneticField(point.latitude.toFloat(), point.longitude.toFloat(), 0f, System.currentTimeMillis())
    val rotation = FloatArray(9)
    val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
                heading = null
                return
            }
            SensorManager.getRotationMatrixFromVector(rotation, event.values)
            // Project the upper screen edge
            val axis = when (display?.rotation) {
                Surface.ROTATION_90 -> -1
                Surface.ROTATION_180 -> -2
                Surface.ROTATION_270 -> 1
                else -> 2
            }
            val index = kotlin.math.abs(axis) - 1
            val sign = if (axis < 0) -1f else 1f
            var east = rotation[index] * sign
            var north = rotation[index + 3] * sign
            // Prefer camera direction when upright
            if (rotation[index + 6] * sign > 0.84f) {
                east = -rotation[2]
                north = -rotation[5]
            }
            if (east * east + north * north < 0.04f) {
                heading = null
                return
            }
            val magnetic = Math.toDegrees(atan2(east, north).toDouble()).toFloat()
            heading = smoothHeading(heading, magnetic + field.declination)
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
            if (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) heading = null
        }
    }
    if (!manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)) return
    try {
        awaitCancellation()
    } finally {
        manager.unregisterListener(listener)
        heading = null
    }
}
