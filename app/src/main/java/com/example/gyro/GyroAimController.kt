package com.example.gyro

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs

enum class GyroAimMode(val label: String, val subtitle: String) {
    OFF("OFF", "Touch aim only"),
    ALWAYS_ON("ALWAYS ON", "Active in hip-fire & ADS"),
    ADS_ONLY("ADS ONLY", "Active when aiming or scoped"),
    AR_ASSIST("AR ASSIST", "Follows device in AR & ADS")
}

@Keep
data class AimSettings(
    val gyroMode: GyroAimMode = GyroAimMode.ADS_ONLY,
    val masterSensitivity: Float = 1.0f,
    val horizontalSensitivity: Float = 1.0f,
    val verticalSensitivity: Float = 1.0f,
    val adsSensitivity: Float = 0.72f,
    val gyroSensitivity: Float = 1.1f,
    val gyroSmoothing: Float = 0.42f, // 0 = raw responsive, 0.9 = ultra smooth
    val invertTouchX: Boolean = false,
    val invertTouchY: Boolean = false,
    val invertGyroX: Boolean = false,
    val invertGyroY: Boolean = false,
    val invertArX: Boolean = false,
    val invertArY: Boolean = false,
    val musicVolume: Float = 0.45f
) {
    fun effectiveTouchSensX(isAds: Boolean): Float {
        val base = masterSensitivity * horizontalSensitivity * (if (isAds) adsSensitivity else 1f)
        return if (invertTouchX) -base else base
    }

    fun effectiveTouchSensY(isAds: Boolean): Float {
        val base = masterSensitivity * verticalSensitivity * (if (isAds) adsSensitivity else 1f)
        return if (invertTouchY) -base else base
    }

    fun effectiveGyroSensX(isAds: Boolean): Float {
        val base = masterSensitivity * horizontalSensitivity * gyroSensitivity * (if (isAds) adsSensitivity else 1f)
        return if (invertGyroX) -base else base
    }

    fun effectiveGyroSensY(isAds: Boolean): Float {
        val base = masterSensitivity * verticalSensitivity * gyroSensitivity * (if (isAds) adsSensitivity else 1f)
        return if (invertGyroY) -base else base
    }

    fun effectiveArSensX(): Float {
        val base = masterSensitivity * horizontalSensitivity
        return if (invertArX) -base else base
    }

    fun effectiveArSensY(): Float {
        val base = masterSensitivity * verticalSensitivity
        return if (invertArY) -base else base
    }
}

/**
 * Full-featured GyroAimController with deadzone filtering, EMA low-pass smoothing,
 * DisplayManager orientation compensation (portrait & landscape), mode gating,
 * and auto-drift recenter support.
 */
@Composable
fun rememberGyroAimController(
    settings: AimSettings,
    isAdsOrScoped: Boolean,
    isArMode: Boolean,
    recenterNonce: Int,
    onGyroDelta: (dYawDeg: Float, dPitchDeg: Float) -> Unit
) {
    val context = LocalContext.current
    val settingsRef = rememberUpdatedState(settings)
    val adsRef = rememberUpdatedState(isAdsOrScoped)
    val arRef = rememberUpdatedState(isArMode)
    val callbackRef = rememberUpdatedState(onGyroDelta)

    val active = when (settings.gyroMode) {
        GyroAimMode.OFF -> false
        GyroAimMode.ALWAYS_ON -> true
        GyroAimMode.ADS_ONLY -> isAdsOrScoped
        GyroAimMode.AR_ASSIST -> isArMode || isAdsOrScoped
    }

    DisposableEffect(active, recenterNonce, context) {
        if (!active) return@DisposableEffect onDispose {}

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val gyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (sensorManager == null || gyro == null) {
            return@DisposableEffect onDispose {}
        }

        var lastTimestampNs = 0L
        var filteredYawRate = 0f
        var filteredPitchRate = 0f
        var biasYaw = 0f
        var biasPitch = 0f
        var calibrationSamples = 0
        var calibrationSumYaw = 0f
        var calibrationSumPitch = 0f

        val deadzoneRadPerSec = 0.022f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ts = event.timestamp
                if (lastTimestampNs == 0L) {
                    lastTimestampNs = ts
                    return
                }
                val dt = ((ts - lastTimestampNs) * 1e-9f).coerceIn(0f, 0.06f)
                lastTimestampNs = ts
                if (dt <= 0f) return

                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                    ?: Surface.ROTATION_0
                val rawX = event.values[0]
                val rawY = event.values[1]
                // Compensate angular velocity axes to current display rotation
                val (rawPitchRate, rawYawRate) = when (rotation) {
                    Surface.ROTATION_90 -> Pair(rawX, -rawY)
                    Surface.ROTATION_270 -> Pair(-rawX, rawY)
                    Surface.ROTATION_180 -> Pair(-rawY, -rawX)
                    else -> Pair(rawX, rawY)
                }

                // Quick auto-drift bias capture over first 10 calm frames after start/recenter
                if (calibrationSamples < 10 && abs(rawYawRate) < 0.08f && abs(rawPitchRate) < 0.08f) {
                    calibrationSumYaw += rawYawRate
                    calibrationSumPitch += rawPitchRate
                    calibrationSamples++
                    biasYaw = calibrationSumYaw / calibrationSamples
                    biasPitch = calibrationSumPitch / calibrationSamples
                }

                val corrYaw = rawYawRate - biasYaw
                val corrPitch = rawPitchRate - biasPitch

                // Low-pass / EMA smoothing controlled by user slider (0..0.95)
                val s = settingsRef.value
                val smoothing = s.gyroSmoothing.coerceIn(0f, 0.92f)
                val alpha = 1f - smoothing
                filteredYawRate = filteredYawRate * smoothing + corrYaw * alpha
                filteredPitchRate = filteredPitchRate * smoothing + corrPitch * alpha

                val isAds = adsRef.value
                val sensX = s.effectiveGyroSensX(isAds)
                val sensY = s.effectiveGyroSensY(isAds)
                val arBoost = if (arRef.value && s.gyroMode == GyroAimMode.AR_ASSIST) 0.75f else 1f

                val dYaw = if (abs(filteredYawRate) > deadzoneRadPerSec) {
                    Math.toDegrees((filteredYawRate * dt).toDouble()).toFloat() * sensX * 1.45f * arBoost
                } else 0f
                val dPitch = if (abs(filteredPitchRate) > deadzoneRadPerSec) {
                    Math.toDegrees((filteredPitchRate * dt).toDouble()).toFloat() * sensY * 1.15f * arBoost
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
