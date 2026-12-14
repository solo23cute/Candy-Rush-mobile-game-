package com.example.input

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlin.math.abs
import kotlin.math.sin

/**
 * Reads how far the phone is tilted left or right and reports it as -1..1.
 * Tilting about 35 degrees is full left or full right. Small wobbles are ignored,
 * and readings are smoothed so the character glides rather than jitters.
 */
class TiltController(
    context: Context,
    private val rotation: Int,
    private val onTilt: (Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravitySensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var smoothed = 0f

    fun start() {
        gravitySensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        smoothed = 0f
        onTilt(0f)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val gx = event.values[0]
        val gy = event.values[1]
        // Pick the axis that runs left-to-right for the way the phone is currently held
        val raw = when (rotation) {
            Surface.ROTATION_90 -> -gy
            Surface.ROTATION_180 -> -gx
            Surface.ROTATION_270 -> gy
            else -> gx
        }
        val full = 9.81f * sin(Math.toRadians(35.0)).toFloat()
        var target = (raw / full).coerceIn(-1f, 1f)
        if (abs(target) < 0.06f) target = 0f
        smoothed += (target - smoothed) * 0.25f
        onTilt(smoothed)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
