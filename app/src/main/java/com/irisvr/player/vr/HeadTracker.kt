package com.irisvr.player.vr

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Reads device rotation and provides a yaw/pitch/roll offset for the VR renderer.
 * "Recenter" captures the current orientation as the neutral forward direction.
 */
class HeadTracker(context: Context) : SensorEventListener {
    private val appContext = context.applicationContext
    private val sensorManager: SensorManager by lazy {
        appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    private val rotationSensor: Sensor? by lazy {
        sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    }

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientation = FloatArray(3)
    private val zeroOrientation = floatArrayOf(0f, 0f, 0f)

    @Volatile
    private var hasZero = false

    @Volatile
    var yawOffsetRad: Float = 0f
        private set

    @Volatile
    var pitchOffsetRad: Float = 0f
        private set

    @Volatile
    var rollOffsetRad: Float = 0f
        private set

    fun start() {
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    fun recenter() {
        hasZero = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_GAME_ROTATION_VECTOR &&
            event.sensor.type != Sensor.TYPE_ROTATION_VECTOR
        ) {
            return
        }
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
        // Landscape VR: remap so forward aligns with the device's long edge.
        SensorManager.remapCoordinateSystem(
            rotationMatrix,
            SensorManager.AXIS_X,
            SensorManager.AXIS_Z,
            remappedMatrix,
        )
        SensorManager.getOrientation(remappedMatrix, orientation)

        if (!hasZero) {
            zeroOrientation[0] = orientation[0] // azimuth / yaw
            zeroOrientation[1] = orientation[1] // pitch
            zeroOrientation[2] = orientation[2] // roll
            hasZero = true
        }

        yawOffsetRad = (orientation[0] - zeroOrientation[0]).coerceIn(-1.5f, 1.5f)
        pitchOffsetRad = (orientation[1] - zeroOrientation[1]).coerceIn(-1.0f, 1.0f)
        rollOffsetRad = (orientation[2] - zeroOrientation[2]).coerceIn(-1.0f, 1.0f)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
