package com.example.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

data class DeviceTilt(val yawDeg: Float = 0f, val pitchDeg: Float = 0f)

/**
 * Tracks device orientation via TYPE_ROTATION_VECTOR (remapped using DisplayManager)
 * for smooth AR placement parallax and first-person weapon sway.
 */
@Composable
fun rememberDeviceTilt(enabled: Boolean = true): State<DeviceTilt> {
    val context = LocalContext.current
    val tiltState = remember { mutableStateOf(DeviceTilt()) }

    DisposableEffect(enabled, context) {
        if (!enabled) {
            tiltState.value = DeviceTilt()
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        if (sensorManager == null || rotationSensor == null) {
            return@DisposableEffect onDispose {}
        }

        val rotMatrix = FloatArray(9)
        val remapped = FloatArray(9)
        val orientation = FloatArray(3)
        var baselineYaw: Float? = null
        var baselinePitch: Float? = null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                when (rotation) {
                    Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(
                        rotMatrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remapped
                    )
                    Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(
                        rotMatrix, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, remapped
                    )
                    Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(
                        rotMatrix, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, remapped
                    )
                    else -> System.arraycopy(rotMatrix, 0, remapped, 0, 9)
                }
                SensorManager.getOrientation(remapped, orientation)
                val yaw = Math.toDegrees(orientation[0].toDouble()).toFloat()
                val pitch = Math.toDegrees(orientation[1].toDouble()).toFloat()

                if (baselineYaw == null || baselinePitch == null) {
                    baselineYaw = yaw
                    baselinePitch = pitch
                }

                var dYaw = yaw - (baselineYaw ?: yaw)
                while (dYaw > 180f) dYaw -= 360f
                while (dYaw < -180f) dYaw += 360f
                val dPitch = (pitch - (baselinePitch ?: pitch)).coerceIn(-40f, 40f)

                tiltState.value = DeviceTilt(
                    yawDeg = (tiltState.value.yawDeg * 0.82f + dYaw.coerceIn(-45f, 45f) * 0.18f),
                    pitchDeg = (tiltState.value.pitchDeg * 0.82f + dPitch * 0.18f)
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    return tiltState
}

/**
 * Optional mobile Gyroscope aiming tracker (ON/OFF + sensitivity).
 * Converts hardware angular velocity (rad/s) into smooth camera (dYawDeg, dPitchDeg) deltas,
 * properly remapped to current DisplayManager screen rotation for landscape phones.
 */
@Composable
fun rememberGyroscopeAim(
    enabled: Boolean,
    sensitivity: Float,
    onGyroDelta: (dYawDeg: Float, dPitchDeg: Float) -> Unit
) {
    val context = LocalContext.current
    val callbackRef = androidx.compose.runtime.rememberUpdatedState(onGyroDelta)
    val sensRef = androidx.compose.runtime.rememberUpdatedState(sensitivity)

    DisposableEffect(enabled, context) {
        if (!enabled) return@DisposableEffect onDispose {}

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val gyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        if (sensorManager == null || gyro == null) {
            return@DisposableEffect onDispose {}
        }

        var lastTimestampNs = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ts = event.timestamp
                if (lastTimestampNs == 0L) {
                    lastTimestampNs = ts
                    return
                }
                val dt = ((ts - lastTimestampNs) * 1e-9f).coerceIn(0f, 0.08f)
                lastTimestampNs = ts
                if (dt <= 0f) return

                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val rawX = event.values[0]
                val rawY = event.values[1]
                // Remap angular velocity axes to match screen orientation
                val (pitchRate, yawRate) = when (rotation) {
                    Surface.ROTATION_90 -> Pair(rawX, -rawY)
                    Surface.ROTATION_270 -> Pair(-rawX, rawY)
                    Surface.ROTATION_180 -> Pair(-rawY, -rawX)
                    else -> Pair(rawX, rawY)
                }

                // Deadzone removes micro-drift noise when holding phone still
                val sens = sensRef.value.coerceIn(0.2f, 2.5f)
                val dYaw = if (kotlin.math.abs(yawRate) > 0.02f) {
                    Math.toDegrees((yawRate * dt).toDouble()).toFloat() * sens * 1.4f
                } else 0f
                val dPitch = if (kotlin.math.abs(pitchRate) > 0.02f) {
                    Math.toDegrees((pitchRate * dt).toDouble()).toFloat() * sens * 1.1f
                } else 0f

                if (dYaw != 0f || dPitch != 0f) {
                    callbackRef.value(dYaw, dPitch)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }
}

