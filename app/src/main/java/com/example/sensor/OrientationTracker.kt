package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs

data class OrientationSample(
    /** Positive degrees when camera back-lens tilts DOWN below the horizon. */
    val pitchDownDegrees: Double = 0.0,
    /** Roll angle in degrees (0 = perfectly level). */
    val rollDegrees: Double = 0.0,
    /** Compass azimuth in degrees [0, 360). */
    val azimuthDegrees: Double = 0.0,
    val hasSensor: Boolean = true,
) {
    val isLevel: Boolean
        get() = abs(rollDegrees) <= 2.5
}

class OrientationTracker(context: Context) {
    private val appContext = context.applicationContext
    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun observeOrientation(): Flow<OrientationSample> = callbackFlow {
        val rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationVector == null && accelerometer == null) {
            trySend(OrientationSample(hasSensor = false))
            awaitClose { }
            return@callbackFlow
        }

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val accelReading = FloatArray(3)
        val magnetReading = FloatArray(3)
        var hasAccel = false
        var hasMagnet = false

        var smoothedPitch = 0.0
        var smoothedRoll = 0.0
        var smoothedAzimuth = 0.0
        var initialized = false

        val smoothing = 0.16

        fun emitMatrix() {
            val displayRotation = getDisplayRotation(appContext)
            val (axisX, axisY) = when (displayRotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Z to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Z to SensorManager.AXIS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Z
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Z
            }

            SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
            SensorManager.getOrientation(remappedMatrix, orientationAngles)

            // When rear camera (-Z) tilts DOWN toward ground, screen normal (+Z) tilts UP toward sky,
            // making R[7] positive and getOrientation()[1] = asin(-R[7]) negative.
            // Negating gives positive pitchDownDegrees when aiming down at the target base.
            val rawPitchDown = -Math.toDegrees(orientationAngles[1].toDouble())
            val rawRoll = Math.toDegrees(orientationAngles[2].toDouble())
            val rawAzimuth = (Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0

            if (!initialized) {
                smoothedPitch = rawPitchDown
                smoothedRoll = rawRoll
                smoothedAzimuth = rawAzimuth
                initialized = true
            } else {
                smoothedPitch += (rawPitchDown - smoothedPitch) * smoothing
                smoothedRoll += (rawRoll - smoothedRoll) * smoothing
                // Circular smoothing for compass heading
                var diff = rawAzimuth - smoothedAzimuth
                while (diff > 180.0) diff -= 360.0
                while (diff < -180.0) diff += 360.0
                smoothedAzimuth = (smoothedAzimuth + diff * smoothing + 360.0) % 360.0
            }

            trySend(
                OrientationSample(
                    pitchDownDegrees = smoothedPitch,
                    rollDegrees = smoothedRoll,
                    azimuthDegrees = smoothedAzimuth,
                    hasSensor = true,
                ),
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        emitMatrix()
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelReading, 0, 3)
                        hasAccel = true
                        if (rotationVector == null && hasMagnet) {
                            if (SensorManager.getRotationMatrix(
                                    rotationMatrix,
                                    null,
                                    accelReading,
                                    magnetReading,
                                )
                            ) {
                                emitMatrix()
                            }
                        }
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magnetReading, 0, 3)
                        hasMagnet = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationVector != null) {
            sensorManager.registerListener(listener, rotationVector, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelerometer?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
            }
            magnetometer?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
            }
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    @Suppress("DEPRECATION")
    private fun getDisplayRotation(context: Context): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                context.display?.rotation ?: Surface.ROTATION_0
            } catch (_: UnsupportedOperationException) {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.defaultDisplay?.rotation ?: Surface.ROTATION_0
            }
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
    }
}
