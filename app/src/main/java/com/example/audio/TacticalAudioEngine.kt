package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.WeaponCategory
import com.example.model.WeaponSpec
import com.example.render.ReloadAudioCue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural PCM sound engine delivering distinct weapon acoustics,
 * animation-synced reload stages, bolt-action throws, shotgun shell loads,
 * weapon switch snaps, scope turret clicks, and tactile haptics.
 */
class TacticalAudioEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var volume: Float = 0.85f

    @Volatile
    var hapticsEnabled: Boolean = true

    fun playGunshot(category: WeaponCategory, weaponId: String = "") {
        if (hapticsEnabled) triggerHaptic(category)
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val samples = when {
                weaponId == "desert_fang" -> synthesizeGunshot(0.24f, 130f, 0.90f, 12.5f)
                weaponId == "bar50_apex" -> synthesizeGunshot(0.46f, 68f, 1.0f, 6.2f)
                weaponId == "mk47_viper" -> synthesizeGunshot(0.19f, 122f, 0.86f, 13.5f)
                weaponId == "compact_smg" || weaponId == "mp5_neon" -> synthesizeSmgBurstShot(0.12f, 225f, 0.78f, 26f)
                category == WeaponCategory.PISTOL -> synthesizeGunshot(0.16f, 180f, 0.72f, 18f)
                category == WeaponCategory.RIFLE -> synthesizeSmgBurstShot(0.16f, 152f, 0.84f, 16f)
                category == WeaponCategory.SNIPER -> synthesizeGunshot(0.39f, 92f, 0.98f, 7.2f)
                category == WeaponCategory.SHOTGUN -> synthesizeGunshot(0.32f, 76f, 0.96f, 9.2f)
                category == WeaponCategory.SPECIAL -> synthesizePulseShot(0.22f)
                else -> synthesizeGunshot(0.18f, 145f, 0.8f, 14f)
            }
            playPcm(samples)
        }
    }

    fun playDryFire(category: WeaponCategory = WeaponCategory.PISTOL) {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val (hz, dur, decay) = when (category) {
                WeaponCategory.SNIPER -> Triple(1320.0, 0.065f, 70f)
                WeaponCategory.SHOTGUN -> Triple(920.0, 0.06f, 78f)
                WeaponCategory.RIFLE -> Triple(1560.0, 0.05f, 88f)
                WeaponCategory.SPECIAL -> Triple(2100.0, 0.055f, 82f)
                else -> Triple(1850.0, 0.045f, 95f)
            }
            playPcm(synthesizeMetallicClick(dur, hz, decay, 0.45f, noiseMix = 0.2f))
        }
    }

    fun playReloadCue(weapon: WeaponSpec, cue: ReloadAudioCue) {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val samples = when (cue) {
                ReloadAudioCue.MAG_OUT -> when (weapon.category) {
                    WeaponCategory.SNIPER -> synthesizeMetallicClick(0.14f, 460.0, 28f, 0.62f, noiseMix = 0.42f)
                    WeaponCategory.RIFLE -> synthesizeMetallicClick(0.12f, if (weapon.id == "mk47_viper") 340.0 else 580.0, 32f, 0.60f, noiseMix = 0.46f)
                    WeaponCategory.SHOTGUN -> synthesizeMetallicClick(0.15f, 380.0, 24f, 0.65f, noiseMix = 0.48f)
                    WeaponCategory.SPECIAL -> synthesizePulseClick(0.14f, 1200f, 520f)
                    else -> synthesizeMetallicClick(0.09f, 760.0, 44f, 0.56f, noiseMix = 0.28f)
                }
                ReloadAudioCue.MAG_IN -> when (weapon.category) {
                    WeaponCategory.SNIPER -> synthesizeDoubleClick(0.17f, 420.0, 980.0, 0.72f)
                    WeaponCategory.RIFLE -> synthesizeDoubleClick(0.15f, if (weapon.id == "mk47_viper") 280.0 else 520.0, 1140.0, 0.70f)
                    WeaponCategory.SHOTGUN -> synthesizeDoubleClick(0.16f, 320.0, 820.0, 0.74f)
                    WeaponCategory.SPECIAL -> synthesizePulseClick(0.16f, 480f, 1480f)
                    else -> synthesizeDoubleClick(0.12f, 640.0, 1280.0, 0.66f)
                }
                ReloadAudioCue.SLIDE_RACK -> when (weapon.category) {
                    WeaponCategory.PISTOL -> synthesizeSlideRack(0.20f, 1100.0, 0.68f)
                    WeaponCategory.SPECIAL -> synthesizePulseClick(0.18f, 900f, 1800f)
                    else -> synthesizeSlideRack(0.22f, 780.0, 0.72f)
                }
                ReloadAudioCue.BOLT_OPEN -> synthesizeSlideRack(
                    if (weapon.id == "bar50_apex") 0.26f else 0.20f,
                    if (weapon.id == "bar50_apex") 480.0 else 680.0,
                    0.72f
                )
                ReloadAudioCue.BOLT_CLOSE -> synthesizeDoubleClick(
                    if (weapon.id == "bar50_apex") 0.24f else 0.18f,
                    if (weapon.id == "bar50_apex") 360.0 else 560.0,
                    if (weapon.id == "bar50_apex") 920.0 else 1240.0,
                    0.76f
                )
                ReloadAudioCue.COVER_OPEN -> synthesizeMetallicClick(0.16f, 420.0, 26f, 0.66f, noiseMix = 0.55f)
                ReloadAudioCue.COVER_CLOSE -> synthesizeDoubleClick(0.18f, 260.0, 680.0, 0.78f)
                ReloadAudioCue.SHELL_IN -> synthesizeDoubleClick(0.11f, 520.0, 1060.0, 0.64f)
                ReloadAudioCue.PUMP_RACK -> synthesizeDoubleClick(0.24f, 340.0, 740.0, 0.78f)
            }
            playPcm(samples)
        }
    }

    fun playWeaponSwitch(category: WeaponCategory) {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val samples = when (category) {
                WeaponCategory.SNIPER -> synthesizeDoubleClick(0.18f, 390.0, 880.0, 0.52f)
                WeaponCategory.SHOTGUN -> synthesizeDoubleClick(0.16f, 340.0, 680.0, 0.54f)
                WeaponCategory.RIFLE -> synthesizeDoubleClick(0.14f, 540.0, 1020.0, 0.48f)
                WeaponCategory.SPECIAL -> synthesizePulseClick(0.14f, 640f, 1340f)
                else -> synthesizeMetallicClick(0.10f, 880.0, 42f, 0.46f, noiseMix = 0.35f)
            }
            playPcm(samples)
        }
    }

    fun playScopeToggle(opening: Boolean) {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val start = if (opening) 980.0 else 1420.0
            val end = if (opening) 1460.0 else 860.0
            playPcm(synthesizeDoubleClick(0.08f, start, end, 0.32f))
        }
    }

    fun playZoomTick() {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            playPcm(synthesizeMetallicClick(0.04f, 1380.0, 110f, 0.30f, noiseMix = 0.15f))
        }
    }

    fun playReload() {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            playPcm(synthesizeDoubleClick(0.24f, 680.0, 1280.0, 0.58f))
        }
    }

    fun playTargetHit(isGold: Boolean = false) {
        if (isGold) playHeadshotChime() else playHitMarkerTick()
    }

    fun playHitMarkerTick() {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val n = (sampleRate * 0.055f).toInt()
            val out = ShortArray(n)
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 95f)
                val snap = sin(2.0 * PI * 2240.0 * t).toFloat() * 0.65f
                val body = sin(2.0 * PI * 1420.0 * t).toFloat() * 0.35f
                val v = (snap + body) * env * 0.56f
                out[i] = (v * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(out)
        }
    }

    fun playHeadshotChime() {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val n = (sampleRate * 0.24f).toInt()
            val out = ShortArray(n)
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 14f)
                val ding = sin(2.0 * PI * 1760.0 * t).toFloat() * 0.55f
                val overtone = sin(2.0 * PI * 2637.02 * t).toFloat() * 0.35f
                val ping = if (t < 0.045f) sin(2.0 * PI * 3136.0 * t).toFloat() * exp(-t * 60f) * 0.4f else 0f
                val v = (ding + overtone + ping) * env * 0.62f
                out[i] = (v * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(out)
        }
    }

    fun playGrenadePinPull() {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            playPcm(synthesizeDoubleClick(0.18f, 1680.0, 2420.0, 0.62f))
        }
    }

    fun playGrenadeExplosion() {
        if (hapticsEnabled) triggerExplosionHaptic()
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val duration = 0.78f
            val n = (sampleRate * duration).toInt()
            val out = ShortArray(n)
            var lowNoise = 0f
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val subEnv = exp(-t * 3.8f)
                val crackEnv = exp(-t * 14f)
                val rumbleEnv = exp(-t * 2.9f)
                val rawNoise = Random.nextFloat() * 2f - 1f
                lowNoise = lowNoise * 0.84f + rawNoise * 0.16f
                val subSweep = (118.0 * exp(-t * 4.2f) + 32.0)
                val sub = sin(2.0 * PI * subSweep * t).toFloat() * subEnv * 0.78f
                val blastCrack = rawNoise * crackEnv * 0.65f
                val roar = lowNoise * rumbleEnv * 0.85f
                val v = ((sub + blastCrack + roar) * 0.72f).coerceIn(-1f, 1f)
                out[i] = (v * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(out)
        }
    }

    fun playDamageTaken() {
        if (hapticsEnabled) triggerHaptic(WeaponCategory.SHOTGUN)
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val n = (sampleRate * 0.20f).toInt()
            val out = ShortArray(n)
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 14f)
                val thump = sin(2.0 * PI * (120.0 - t * 240.0).coerceAtLeast(45.0) * t).toFloat()
                val crunch = (Random.nextFloat() * 2f - 1f) * 0.45f
                val v = (thump * 0.72f + crunch * 0.45f) * env * 0.80f
                out[i] = (v * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(out)
        }
    }

    fun playEliminationChime() {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val n = (sampleRate * 0.32f).toInt()
            val out = ShortArray(n)
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val freq = when {
                    t < 0.08f -> 880.0
                    t < 0.16f -> 1174.66
                    else -> 1567.98
                }
                val env = exp(-t * 9f)
                val v = sin(2.0 * PI * freq * t).toFloat() * env * 0.50f
                out[i] = (v * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(out)
        }
    }

    fun playCoinChime() {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val n = (sampleRate * 0.28f).toInt()
            val out = ShortArray(n)
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val freq = if (t < 0.09f) 987.77 else 1318.51
                val env = exp(-t * 11f)
                val v = sin(2.0 * PI * freq * t).toFloat() * env * 0.42f
                out[i] = (v * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(out)
        }
    }

    fun playUiClick() {
        if (!soundEnabled || volume <= 0.01f) return
        scope.launch {
            val n = (sampleRate * 0.032f).toInt()
            val out = ShortArray(n)
            for (i in 0 until n) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 130f)
                val v = sin(2.0 * PI * 1120.0 * t).toFloat() * env * 0.28f
                out[i] = (v * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(out)
        }
    }

    private fun synthesizeMetallicClick(duration: Float, hz: Double, decay: Float, gain: Float, noiseMix: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val tone = sin(2.0 * PI * hz * t).toFloat()
            val noise = (Random.nextFloat() * 2f - 1f)
            val v = (tone * (1f - noiseMix) + noise * noiseMix) * env * gain
            out[i] = (v.coerceIn(-1f, 1f) * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeDoubleClick(duration: Float, hz1: Double, hz2: Double, gain: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        val out = ShortArray(n)
        val split = duration * 0.45f
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val v = if (t < split) {
                val env = exp(-t * 52f)
                val noise = (Random.nextFloat() * 2f - 1f) * 0.42f
                (sin(2.0 * PI * hz1 * t).toFloat() * 0.58f + noise) * env * gain * 0.85f
            } else {
                val dt = t - split
                val env = exp(-dt * 44f)
                val noise = (Random.nextFloat() * 2f - 1f) * 0.38f
                (sin(2.0 * PI * hz2 * dt).toFloat() * 0.62f + noise) * env * gain
            }
            out[i] = (v.coerceIn(-1f, 1f) * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeSlideRack(duration: Float, hz: Double, gain: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        val out = ShortArray(n)
        val mid = duration * 0.52f
        var lastNoise = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val rawNoise = Random.nextFloat() * 2f - 1f
            lastNoise = lastNoise * 0.62f + rawNoise * 0.38f
            val v = if (t < mid) {
                val env = exp(-t * 18f) * (0.4f + (t / mid) * 0.6f)
                (lastNoise * 0.65f + sin(2.0 * PI * hz * 0.78 * t).toFloat() * 0.35f) * env * gain * 0.78f
            } else {
                val dt = t - mid
                val env = exp(-dt * 38f)
                (lastNoise * 0.48f + sin(2.0 * PI * hz * 1.18 * dt).toFloat() * 0.52f) * env * gain
            }
            out[i] = (v.coerceIn(-1f, 1f) * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizePulseClick(duration: Float, startHz: Float, endHz: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val frac = (t / duration).coerceIn(0f, 1f)
            val hz = startHz + (endHz - startHz) * frac
            val env = exp(-t * 22f)
            val v = sin(2.0 * PI * hz * t).toFloat() * env * 0.46f
            out[i] = (v.coerceIn(-1f, 1f) * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeSmgBurstShot(duration: Float, baseHz: Float, gain: Float, decay: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        val out = ShortArray(n)
        var lastNoise = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val crackEnv = exp(-t * (decay * 3.4f))
            val rawNoise = Random.nextFloat() * 2f - 1f
            lastNoise = lastNoise * 0.34f + rawNoise * 0.66f
            val sub = sin(2.0 * PI * (baseHz * (1f - t * 3.2f).coerceAtLeast(0.42f)) * t).toFloat()
            val snap = rawNoise * crackEnv * 0.58f
            val v = (lastNoise * env * 0.52f + sub * crackEnv * 0.58f + snap) * gain
            out[i] = (v.coerceIn(-1f, 1f) * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeGunshot(duration: Float, baseHz: Float, gain: Float, decay: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        val out = ShortArray(n)
        var lastNoise = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay)
            val punchEnv = exp(-t * (decay * 2.8f))
            val rawNoise = Random.nextFloat() * 2f - 1f
            lastNoise = lastNoise * 0.48f + rawNoise * 0.52f
            val sub = sin(2.0 * PI * (baseHz * (1f - t * 2.2f).coerceAtLeast(0.35f)) * t).toFloat()
            val v = (lastNoise * env * 0.68f + sub * punchEnv * 0.72f) * gain
            out[i] = (v.coerceIn(-1f, 1f) * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizePulseShot(duration: Float): ShortArray {
        val n = (sampleRate * duration).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 14f)
            val sweepFreq = 1600f * exp(-t * 9.5f) + 180f
            val laser = sin(2.0 * PI * sweepFreq * t).toFloat()
            val shimmer = sin(2.0 * PI * sweepFreq * 1.98 * t).toFloat() * 0.35f
            val v = (laser * 0.65f + shimmer) * env * 0.62f
            out[i] = (v.coerceIn(-1f, 1f) * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun playPcm(samples: ShortArray) {
        try {
            val bytes = samples.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bytes.coerceAtLeast(2048))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.setNotificationMarkerPosition(samples.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(audioTrack: AudioTrack?) {
                    audioTrack?.stop()
                    audioTrack?.release()
                }
                override fun onPeriodicNotification(audioTrack: AudioTrack?) = Unit
            })
            track.play()
        } catch (_: Throwable) {
            // Audio device unavailable in headless environments — safely ignore
        }
    }

    private fun triggerHaptic(category: WeaponCategory) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            val ms = when (category) {
                WeaponCategory.SNIPER, WeaponCategory.SHOTGUN -> 65L
                WeaponCategory.RIFLE -> 38L
                WeaponCategory.SPECIAL -> 28L
                else -> 32L
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = if (category == WeaponCategory.SNIPER || category == WeaponCategory.SHOTGUN) 240 else 170
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        } catch (_: Throwable) {
            // Ignore haptic failures gracefully
        }
    }

    private fun triggerExplosionHaptic() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0, 85, 35, 110),
                        intArrayOf(0, 255, 90, 200),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(180L)
            }
        } catch (_: Throwable) {
            // Ignore haptic failures gracefully
        }
    }
}
