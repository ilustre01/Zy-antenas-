package com.example.rf_engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

data class CompassOrientation(
    val azimuthDeg: Float,
    val pitchDeg: Float,
    val rollDeg: Float,
    val sensorAvailable: Boolean,
    val cardinalLabel: String
)

object CompassAlignmentEngine {

    fun cardinalDirection(azimuthDeg: Float): String {
        val norm = ((azimuthDeg % 360f) + 360f) % 360f
        val dirs = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
        val idx = ((norm + 22.5f) / 45f).toInt() % 8
        return dirs[idx]
    }

    fun observeOrientation(context: Context): Flow<CompassOrientation> = callbackFlow {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (sm == null || (rotSensor == null && (accel == null || mag == null))) {
            trySend(CompassOrientation(0f, 0f, 0f, sensorAvailable = false, "N"))
            awaitClose { }
            return@callbackFlow
        }

        val rMat = FloatArray(9)
        val orientation = FloatArray(3)
        val accelData = FloatArray(3)
        val magData = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rMat, event.values)
                        SensorManager.getOrientation(rMat, orientation)
                        emitOrientation()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelData, 0, 3)
                        hasAccel = true
                        if (hasMag && SensorManager.getRotationMatrix(rMat, null, accelData, magData)) {
                            SensorManager.getOrientation(rMat, orientation)
                            emitOrientation()
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magData, 0, 3)
                        hasMag = true
                        if (hasAccel && SensorManager.getRotationMatrix(rMat, null, accelData, magData)) {
                            SensorManager.getOrientation(rMat, orientation)
                            emitOrientation()
                        }
                    }
                }
            }

            private fun emitOrientation() {
                val az = ((Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f)
                val pitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                val roll = Math.toDegrees(orientation[2].toDouble()).toFloat()
                trySend(
                    CompassOrientation(
                        azimuthDeg = az.roundToInt().toFloat(),
                        pitchDeg = pitch.roundToInt().toFloat(),
                        rollDeg = roll.roundToInt().toFloat(),
                        sensorAvailable = true,
                        cardinalLabel = cardinalDirection(az)
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotSensor != null) {
            sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            sm.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose {
            sm.unregisterListener(listener)
        }
    }
}
