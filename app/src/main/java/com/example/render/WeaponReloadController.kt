package com.example.render

import com.example.model.WeaponCategory
import com.example.model.WeaponSpec
import kotlin.math.PI
import kotlin.math.sin

enum class ReloadStyle {
    PISTOL_MAG_SLIDE,
    AWM_BOLT_ACTION,
    SNIPER_HEAVY_BOLT,
    LMG_BELT_COVER,
    CARBINE_TAC_MAG,
    SHOTGUN_SHELL_LOAD,
    SHOTGUN_DRUM_AUTO,
    ENERGY_CELL
}

enum class ReloadAudioCue {
    COVER_OPEN,
    BOLT_OPEN,
    MAG_OUT,
    MAG_IN,
    SHELL_IN,
    COVER_CLOSE,
    SLIDE_RACK,
    BOLT_CLOSE,
    PUMP_RACK
}

data class ReloadAudioKeyframe(
    val progress: Float,
    val cue: ReloadAudioCue
)

data class ReloadPose(
    val weaponDipY: Float = 0f,
    val weaponPitchDeg: Float = 0f,
    val weaponRollDeg: Float = 0f,
    val weaponYawDeg: Float = 0f,
    val magOffsetX: Float = 0f,
    val magOffsetY: Float = 0f,
    val magOffsetZ: Float = 0f,
    val slideBackX: Float = 0f,
    val boltLiftY: Float = 0f,
    val boltBackX: Float = 0f,
    val topCoverLiftY: Float = 0f,
    val topCoverBackX: Float = 0f,
    val showShell: Boolean = false,
    val shellOffsetY: Float = 0f,
    val shellOffsetX: Float = 0f,
    val leftHandX: Float = 0f,
    val leftHandY: Float = 0f,
    val leftHandZ: Float = 0f,
    val rightHandPullX: Float = 0f
)

/**
 * Dedicated per-weapon 3D reload animation & audio-cue controller.
 * Every weapon class has its own physically motivated multi-phase curve
 * keeping the right hand anchored to the pistol grip and animating the
 * support hand, magazine, slide, bolt handle, top feed cover, or shell.
 */
object WeaponReloadController {

    fun styleFor(weapon: WeaponSpec): ReloadStyle = when {
        weapon.id == "awm_recon" -> ReloadStyle.AWM_BOLT_ACTION
        weapon.category == WeaponCategory.SNIPER -> ReloadStyle.SNIPER_HEAVY_BOLT
        weapon.id == "mk47_viper" -> ReloadStyle.LMG_BELT_COVER
        weapon.category == WeaponCategory.RIFLE -> ReloadStyle.CARBINE_TAC_MAG
        weapon.id == "m870_breach" -> ReloadStyle.SHOTGUN_SHELL_LOAD
        weapon.category == WeaponCategory.SHOTGUN -> ReloadStyle.SHOTGUN_DRUM_AUTO
        weapon.category == WeaponCategory.SPECIAL -> ReloadStyle.ENERGY_CELL
        else -> ReloadStyle.PISTOL_MAG_SLIDE
    }

    fun audioKeyframesFor(weapon: WeaponSpec): List<ReloadAudioKeyframe> = when (styleFor(weapon)) {
        ReloadStyle.PISTOL_MAG_SLIDE -> listOf(
            ReloadAudioKeyframe(0.14f, ReloadAudioCue.MAG_OUT),
            ReloadAudioKeyframe(0.56f, ReloadAudioCue.MAG_IN),
            ReloadAudioKeyframe(0.76f, ReloadAudioCue.SLIDE_RACK)
        )
        ReloadStyle.AWM_BOLT_ACTION -> listOf(
            ReloadAudioKeyframe(0.12f, ReloadAudioCue.BOLT_OPEN),
            ReloadAudioKeyframe(0.30f, ReloadAudioCue.MAG_OUT),
            ReloadAudioKeyframe(0.60f, ReloadAudioCue.MAG_IN),
            ReloadAudioKeyframe(0.78f, ReloadAudioCue.BOLT_CLOSE)
        )
        ReloadStyle.SNIPER_HEAVY_BOLT -> listOf(
            ReloadAudioKeyframe(0.14f, ReloadAudioCue.BOLT_OPEN),
            ReloadAudioKeyframe(0.34f, ReloadAudioCue.MAG_OUT),
            ReloadAudioKeyframe(0.64f, ReloadAudioCue.MAG_IN),
            ReloadAudioKeyframe(0.82f, ReloadAudioCue.BOLT_CLOSE)
        )
        ReloadStyle.LMG_BELT_COVER -> listOf(
            ReloadAudioKeyframe(0.12f, ReloadAudioCue.COVER_OPEN),
            ReloadAudioKeyframe(0.28f, ReloadAudioCue.MAG_OUT),
            ReloadAudioKeyframe(0.54f, ReloadAudioCue.MAG_IN),
            ReloadAudioKeyframe(0.70f, ReloadAudioCue.COVER_CLOSE),
            ReloadAudioKeyframe(0.84f, ReloadAudioCue.SLIDE_RACK)
        )
        ReloadStyle.CARBINE_TAC_MAG -> listOf(
            ReloadAudioKeyframe(0.16f, ReloadAudioCue.MAG_OUT),
            ReloadAudioKeyframe(0.54f, ReloadAudioCue.MAG_IN),
            ReloadAudioKeyframe(0.76f, ReloadAudioCue.SLIDE_RACK)
        )
        ReloadStyle.SHOTGUN_SHELL_LOAD -> listOf(
            ReloadAudioKeyframe(0.20f, ReloadAudioCue.SHELL_IN),
            ReloadAudioKeyframe(0.42f, ReloadAudioCue.SHELL_IN),
            ReloadAudioKeyframe(0.64f, ReloadAudioCue.SHELL_IN),
            ReloadAudioKeyframe(0.80f, ReloadAudioCue.PUMP_RACK)
        )
        ReloadStyle.SHOTGUN_DRUM_AUTO -> listOf(
            ReloadAudioKeyframe(0.16f, ReloadAudioCue.MAG_OUT),
            ReloadAudioKeyframe(0.58f, ReloadAudioCue.MAG_IN),
            ReloadAudioKeyframe(0.78f, ReloadAudioCue.PUMP_RACK)
        )
        ReloadStyle.ENERGY_CELL -> listOf(
            ReloadAudioKeyframe(0.18f, ReloadAudioCue.MAG_OUT),
            ReloadAudioKeyframe(0.56f, ReloadAudioCue.MAG_IN),
            ReloadAudioKeyframe(0.80f, ReloadAudioCue.SLIDE_RACK)
        )
    }

    fun evaluate(weapon: WeaponSpec, pRaw: Float): ReloadPose {
        val p = pRaw.coerceIn(0f, 1f)
        if (p <= 0.001f || p >= 0.999f) return ReloadPose()
        val wave = sin(p * PI).toFloat()

        return when (styleFor(weapon)) {
            ReloadStyle.PISTOL_MAG_SLIDE -> {
                val magDrop = trapezoid(p, 0.12f, 0.34f, 0.46f, 0.64f)
                val slideRack = triangle(p, 0.72f, 0.84f, 0.95f)
                ReloadPose(
                    weaponDipY = wave * 0.09f,
                    weaponPitchDeg = wave * 12f + slideRack * 4.5f,
                    weaponRollDeg = wave * -18f + slideRack * 6f,
                    magOffsetY = -magDrop * 0.46f,
                    magOffsetX = -magDrop * 0.06f,
                    slideBackX = slideRack * 0.15f,
                    leftHandX = -magDrop * 0.08f + slideRack * 0.04f,
                    leftHandY = -magDrop * 0.34f + slideRack * 0.18f,
                    leftHandZ = -magDrop * 0.04f + slideRack * 0.05f
                )
            }

            ReloadStyle.AWM_BOLT_ACTION -> {
                // Phase 1 (0.06..0.28): lift & pull bolt back
                // Phase 2 (0.28..0.68): drop mag, swap fresh mag
                // Phase 3 (0.72..0.94): slam bolt forward & lock down
                val boltOpen = rampUp(p, 0.06f, 0.18f) * (1f - rampUp(p, 0.72f, 0.86f))
                val boltLift = (rampUp(p, 0.04f, 0.13f) * (1f - rampUp(p, 0.82f, 0.92f)))
                val magDrop = trapezoid(p, 0.26f, 0.40f, 0.50f, 0.66f)
                val lockPulse = triangle(p, 0.76f, 0.85f, 0.93f)
                ReloadPose(
                    weaponDipY = wave * 0.11f,
                    weaponPitchDeg = wave * 16f - lockPulse * 5f,
                    weaponRollDeg = boltLift * 14f - magDrop * 24f,
                    weaponYawDeg = boltOpen * -5f,
                    magOffsetY = -magDrop * 0.44f,
                    boltLiftY = boltLift * 0.11f,
                    boltBackX = boltOpen * 0.17f,
                    leftHandX = -magDrop * 0.26f,
                    leftHandY = -magDrop * 0.36f,
                    leftHandZ = magDrop * 0.05f,
                    rightHandPullX = -boltOpen * 0.08f
                )
            }

            ReloadStyle.SNIPER_HEAVY_BOLT -> {
                val boltOpen = rampUp(p, 0.08f, 0.20f) * (1f - rampUp(p, 0.74f, 0.88f))
                val boltLift = rampUp(p, 0.05f, 0.15f) * (1f - rampUp(p, 0.85f, 0.94f))
                val magDrop = trapezoid(p, 0.28f, 0.44f, 0.56f, 0.70f)
                val slamJolt = triangle(p, 0.80f, 0.88f, 0.96f)
                ReloadPose(
                    weaponDipY = wave * 0.14f,
                    weaponPitchDeg = wave * 20f - slamJolt * 7f,
                    weaponRollDeg = boltLift * 18f - magDrop * 20f,
                    magOffsetY = -magDrop * 0.52f,
                    magOffsetX = magDrop * 0.08f,
                    boltLiftY = boltLift * 0.13f,
                    boltBackX = boltOpen * 0.22f,
                    leftHandX = -magDrop * 0.30f,
                    leftHandY = -magDrop * 0.42f,
                    leftHandZ = magDrop * 0.06f,
                    rightHandPullX = -boltOpen * 0.10f
                )
            }

            ReloadStyle.LMG_BELT_COVER -> {
                // Hinged top feed cover lifts UP, heavy box mag drops sideways, belt swept, cover slams shut, charging handle racked
                val coverOpen = trapezoid(p, 0.06f, 0.18f, 0.62f, 0.74f)
                val magDrop = trapezoid(p, 0.24f, 0.38f, 0.46f, 0.60f)
                val beltSweep = triangle(p, 0.54f, 0.62f, 0.69f)
                val rack = triangle(p, 0.78f, 0.86f, 0.95f)
                val coverSlam = triangle(p, 0.68f, 0.73f, 0.79f)
                ReloadPose(
                    weaponDipY = wave * 0.10f + coverSlam * 0.035f,
                    weaponPitchDeg = wave * 11f - coverSlam * 4f,
                    weaponRollDeg = wave * -15f + coverSlam * 6f,
                    magOffsetY = -magDrop * 0.44f,
                    magOffsetZ = -magDrop * 0.14f,
                    topCoverLiftY = coverOpen * 0.23f,
                    topCoverBackX = coverOpen * 0.04f,
                    slideBackX = rack * 0.14f,
                    leftHandX = -magDrop * 0.24f + beltSweep * 0.14f - rack * 0.16f,
                    leftHandY = -magDrop * 0.36f + beltSweep * 0.20f + coverOpen * 0.10f,
                    leftHandZ = -magDrop * 0.10f + beltSweep * 0.12f
                )
            }

            ReloadStyle.CARBINE_TAC_MAG -> {
                val magDrop = trapezoid(p, 0.12f, 0.30f, 0.42f, 0.58f)
                val magTiltX = -magDrop * 0.08f
                val boltTap = triangle(p, 0.70f, 0.78f, 0.88f)
                ReloadPose(
                    weaponDipY = wave * 0.08f,
                    weaponPitchDeg = wave * 13f + boltTap * 5f,
                    weaponRollDeg = wave * -25f + boltTap * 8f,
                    magOffsetX = magTiltX,
                    magOffsetY = -magDrop * 0.42f,
                    slideBackX = boltTap * 0.10f,
                    leftHandX = -magDrop * 0.22f - boltTap * 0.22f,
                    leftHandY = -magDrop * 0.32f + boltTap * 0.16f,
                    leftHandZ = boltTap * 0.08f
                )
            }

            ReloadStyle.SHOTGUN_SHELL_LOAD -> {
                // Tilt shotgun onto its side exposing loading port, load 3 shells sequentially, then rack pump forend!
                val tiltWindow = trapezoid(p, 0.05f, 0.14f, 0.68f, 0.78f)
                val shell1 = triangle(p, 0.15f, 0.23f, 0.31f)
                val shell2 = triangle(p, 0.36f, 0.44f, 0.52f)
                val shell3 = triangle(p, 0.56f, 0.64f, 0.72f)
                val shellPulse = maxOf(shell1, shell2, shell3)
                val pumpRack = triangle(p, 0.76f, 0.86f, 0.96f)
                ReloadPose(
                    weaponDipY = wave * 0.08f,
                    weaponPitchDeg = tiltWindow * 15f - pumpRack * 6f,
                    weaponRollDeg = tiltWindow * -36f + pumpRack * 8f,
                    slideBackX = pumpRack * 0.19f,
                    showShell = shellPulse > 0.05f,
                    shellOffsetY = -0.22f + shellPulse * 0.22f,
                    shellOffsetX = -0.04f + shellPulse * 0.05f,
                    leftHandX = -tiltWindow * 0.32f - pumpRack * 0.18f,
                    leftHandY = -tiltWindow * 0.20f + shellPulse * 0.22f,
                    leftHandZ = -tiltWindow * 0.06f
                )
            }

            ReloadStyle.SHOTGUN_DRUM_AUTO -> {
                val magDrop = trapezoid(p, 0.14f, 0.34f, 0.46f, 0.62f)
                val rack = triangle(p, 0.74f, 0.84f, 0.94f)
                ReloadPose(
                    weaponDipY = wave * 0.11f,
                    weaponPitchDeg = wave * 12f + rack * 6f,
                    weaponRollDeg = wave * -20f,
                    magOffsetY = -magDrop * 0.48f,
                    slideBackX = rack * 0.16f,
                    leftHandX = -magDrop * 0.28f - rack * 0.12f,
                    leftHandY = -magDrop * 0.36f + rack * 0.08f
                )
            }

            ReloadStyle.ENERGY_CELL -> {
                val cellDrop = trapezoid(p, 0.14f, 0.34f, 0.46f, 0.64f)
                val pulseLock = triangle(p, 0.74f, 0.82f, 0.92f)
                ReloadPose(
                    weaponDipY = wave * 0.07f,
                    weaponPitchDeg = wave * 10f - pulseLock * 4f,
                    weaponRollDeg = wave * -22f + pulseLock * 22f,
                    magOffsetY = -cellDrop * 0.40f,
                    magOffsetZ = -cellDrop * 0.10f,
                    slideBackX = pulseLock * 0.08f,
                    leftHandX = -cellDrop * 0.24f,
                    leftHandY = -cellDrop * 0.26f
                )
            }
        }
    }

    private fun rampUp(p: Float, start: Float, end: Float): Float =
        ((p - start) / (end - start).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)

    private fun trapezoid(p: Float, riseStart: Float, riseEnd: Float, fallStart: Float, fallEnd: Float): Float =
        when {
            p <= riseStart || p >= fallEnd -> 0f
            p < riseEnd -> rampUp(p, riseStart, riseEnd)
            p <= fallStart -> 1f
            else -> 1f - rampUp(p, fallStart, fallEnd)
        }

    private fun triangle(p: Float, start: Float, peak: Float, end: Float): Float =
        when {
            p <= start || p >= end -> 0f
            p < peak -> rampUp(p, start, peak)
            else -> 1f - rampUp(p, peak, end)
        }
}
