package com.thakkir.poc

import android.app.Activity
import android.hardware.*
import android.view.Surface
import com.thakkir.shared.Place

internal class Compass(
    private val activity: Activity,
    private val place: Place,
    private val reading: (Float?) -> Unit,
) : SensorEventListener {
    private val manager = requireNotNull(activity.getSystemService(SensorManager::class.java))
    private val rotation = FloatArray(9)
    private val matrix = FloatArray(9)
    private val angles = FloatArray(3)
    private val declination = GeomagneticField(place.latitude.toFloat(), place.longitude.toFloat(),
        0f, System.currentTimeMillis()).declination

    fun start() {
        if (manager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) == null) return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun close() {
        manager.unregisterListener(this)
        reading(null)
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        if (accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) reading(null)
    }

    @Suppress("DEPRECATION")
    override fun onSensorChanged(event: SensorEvent) {
        if (event.accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) return reading(null)
        SensorManager.getRotationMatrixFromVector(rotation, event.values)
        val (x, y) = when (activity.windowManager.defaultDisplay.rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(rotation, x, y, matrix)
        SensorManager.getOrientation(matrix, angles)
        reading((Math.toDegrees(angles[0].toDouble()).toFloat() + declination + 360) % 360)
    }
}
