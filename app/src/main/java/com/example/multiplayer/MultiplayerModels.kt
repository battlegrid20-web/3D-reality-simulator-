package com.example.multiplayer

import androidx.annotation.Keep
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

enum class MultiplayerMode(val id: String, val label: String) {
    ARENA("ARENA", "3D ARENA"),
    AR_COMBAT("AR_COMBAT", "AR COMBAT")
}

enum class HitZone(val id: String, val label: String, val multiplier: Float) {
    HEAD("head", "CRIT", 1.5f),
    TORSO("torso", "BODY", 1.0f),
    LIMB("limb", "LIMB", 0.75f),
    BLAST("blast", "GRENADE", 1.0f),
    NONE("none", "", 0f)
}

@Keep
data class MultiplayerRoom(
    val code: String = "",
    val hostUid: String = "",
    val status: String = "waiting", // waiting | playing | finished
    val mode: String = MultiplayerMode.AR_COMBAT.id,
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Int = 6,
    val eventId: String = "",
    val matchRound: Int = 1
)

@Keep
data class RoomPlayerState(
    val uid: String = "",
    val shortPlayerUid: String = "",
    val displayName: String = "Operator",
    val memberUids: List<String> = emptyList(),
    val isGuest: Boolean = false,
    val online: Boolean = true,
    val ready: Boolean = false,
    val alive: Boolean = true,
    val hp: Int = 100,
    val maxHp: Int = 100,
    val score: Int = 0,
    val kills: Int = 0,
    val deaths: Int = 0,
    val weaponId: String = "m9_tac",
    val skinId: String = "default",
    val attachments: List<String> = emptyList(),
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val gyroYaw: Float = 0f,
    val gyroPitch: Float = 0f,
    val arAnchorId: String = "",
    val shotSeq: Int = 0,
    val grenadeSeq: Int = 0,
    val grenadeX: Float = 0f,
    val grenadeY: Float = 0f,
    val grenadeZ: Float = 0f,
    val lastHitByUid: String = "",
    val lastHitDamage: Int = 0,
    val lastHitDirDeg: Float = 0f,
    val flinchAtMs: Long = 0L,
    val respawnAtMs: Long = 0L,
    val lastSeenAtMs: Long = 0L
)

@Keep
data class RoomHitRecord(
    val id: String = "",
    val attackerUid: String = "",
    val attackerName: String = "",
    val targetUid: String = "",
    val damage: Int = 0,
    val hitZone: String = "torso",
    val weaponId: String = "",
    val hitDirDeg: Float = 0f,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Keep
data class RoomGrenadeEvent(
    val id: String = "",
    val throwerUid: String = "",
    val throwerName: String = "",
    val startX: Float = 0f,
    val startY: Float = 0f,
    val startZ: Float = 0f,
    val velX: Float = 0f,
    val velY: Float = 0f,
    val velZ: Float = 0f,
    val fuseMs: Int = 2600,
    val tsMs: Long = System.currentTimeMillis()
)

@Keep
data class RoomCombatEvent(
    val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val targetUid: String = "",
    val targetName: String = "",
    val eventType: String = "shot", // shot | hit | grenade | elim
    val damage: Int = 0,
    val hitZone: String = "none",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class FloatingDamageNumber(
    val id: Long,
    val text: String,
    val normX: Float,
    val normY: Float,
    val headshot: Boolean,
    val age: Float = 0f
)

/**
 * Shared AR Space anchor calibration offset so both players align to the
 * same forward axis / local origin and can re-center drift with one tap.
 */
data class ArAnchorAlignment(
    val aligned: Boolean = false,
    val originYawDeg: Float = 0f,
    val originPitchDeg: Float = 0f,
    val opponentYawOffsetDeg: Float = 0f
)

/**
 * Invisible generous hitbox collider attached to each remote opponent's 3D rig
 * in AR/Arena space, tagged with [playerUid] and [hitZone].
 */
data class RemoteHitboxCollider(
    val playerUid: String,
    val hitZone: HitZone,
    val centerX: Float,
    val centerY: Float,
    val halfW: Float,
    val halfH: Float
)

data class HitCheckResult(
    val target: RoomPlayerState,
    val zone: HitZone,
    val damage: Int,
    val screenX: Float,
    val screenY: Float
)

data class DamageApplyResult(
    val eliminated: Boolean,
    val hpBefore: Int,
    val hpAfter: Int,
    val maxHp: Int,
    val hitId: String = ""
)

data class HitDebugState(
    val enabled: Boolean = false,
    val lastRaycastTarget: String = "NONE",
    val lastWriteStatus: String = "IDLE", // IDLE | PENDING | OK | ERR
    val lastWriteDetail: String = "",
    val targetHpBefore: Int? = null,
    val targetHpAfter: Int? = null,
    val shotsEvaluated: Int = 0,
    val hitsConfirmed: Int = 0
)

data class RadarTargetInfo(
    val normX: Float,
    val normY: Float,
    val bearingRad: Float,
    val distanceMeters: Float,
    val isOffScreen: Boolean
)

/**
 * Builds generous 3D-projected hitboxes (head, torso, limbs) for every remote
 * opponent and performs muzzle/reticle raycasting aligned with Gyro + AR anchor.
 */
object HitboxEvaluator {

    fun projectRemoteToScreen(
        localYawDeg: Float,
        localPitchDeg: Float,
        index: Int,
        totalRemotes: Int,
        remote: RoomPlayerState,
        anchor: ArAnchorAlignment = ArAnchorAlignment()
    ): Pair<Float, Float> {
        val adjYaw = localYawDeg - anchor.originYawDeg - anchor.opponentYawOffsetDeg
        val adjPitch = localPitchDeg - anchor.originPitchDeg
        val spread = if (totalRemotes <= 1) 0f else ((index.toFloat() / (totalRemotes - 1)) - 0.5f) * 52f
        val worldAngle = spread + remote.posX * 14f
        var relYaw = worldAngle - (adjYaw * 0.45f)
        while (relYaw > 180f) relYaw -= 360f
        while (relYaw < -180f) relYaw += 360f
        val relPitch = (remote.posY * 6f) - (adjPitch * 0.35f)
        val normX = (0.5f + relYaw / 72f).coerceIn(-0.2f, 1.2f)
        val normY = (0.50f - relPitch / 48f).coerceIn(0.08f, 0.88f)
        return normX to normY
    }

    /**
     * Computes unclamped directional bearing and distance in meters for AR off-screen radar arrows.
     */
    fun computeRadarInfo(
        localYawDeg: Float,
        localPitchDeg: Float,
        index: Int,
        totalRemotes: Int,
        remote: RoomPlayerState,
        anchor: ArAnchorAlignment = ArAnchorAlignment()
    ): RadarTargetInfo {
        val adjYaw = localYawDeg - anchor.originYawDeg - anchor.opponentYawOffsetDeg
        val adjPitch = localPitchDeg - anchor.originPitchDeg
        val spread = if (totalRemotes <= 1) 0f else ((index.toFloat() / (totalRemotes - 1)) - 0.5f) * 52f
        val worldAngle = spread + remote.posX * 14f
        var relYaw = worldAngle - (adjYaw * 0.45f)
        while (relYaw > 180f) relYaw -= 360f
        while (relYaw < -180f) relYaw += 360f
        val relPitch = (remote.posY * 6f) - (adjPitch * 0.35f)
        val rawNormX = 0.5f + relYaw / 72f
        val rawNormY = 0.50f - relPitch / 48f
        val isOffScreen = rawNormX < 0.06f || rawNormX > 0.94f || rawNormY < 0.08f || rawNormY > 0.92f
        val dx = (rawNormX - 0.5f).let { if (abs(it) < 0.001f && isOffScreen) (if (relYaw >= 0f) 1f else -1f) else it }
        val dy = rawNormY - 0.5f
        val bearingRad = atan2(dy.toDouble(), dx.toDouble()).toFloat()
        val depthZ = if (remote.posZ > 0.2f) remote.posZ else 4.5f + (index % 3) * 1.6f
        val distMeters = sqrt(remote.posX * remote.posX + remote.posY * remote.posY + depthZ * depthZ)
            .coerceIn(1.2f, 99.9f)
        return RadarTargetInfo(rawNormX, rawNormY, bearingRad, distMeters, isOffScreen)
    }

    /**
     * Generates head, torso, and limb hitbox colliders tagged with playerUid & hitZone.
     */
    fun buildCollidersForRemote(
        remote: RoomPlayerState,
        screenX: Float,
        screenY: Float,
        forgiveness: Float = 0f
    ): List<RemoteHitboxCollider> = listOf(
        RemoteHitboxCollider(
            playerUid = remote.uid,
            hitZone = HitZone.HEAD,
            centerX = screenX,
            centerY = screenY - 0.085f,
            halfW = 0.056f + forgiveness,
            halfH = 0.058f + forgiveness
        ),
        RemoteHitboxCollider(
            playerUid = remote.uid,
            hitZone = HitZone.TORSO,
            centerX = screenX,
            centerY = screenY + 0.005f,
            halfW = 0.072f + forgiveness,
            halfH = 0.095f + forgiveness
        ),
        RemoteHitboxCollider(
            playerUid = remote.uid,
            hitZone = HitZone.LIMB,
            centerX = screenX,
            centerY = screenY + 0.115f,
            halfW = 0.095f + forgiveness,
            halfH = 0.110f + forgiveness
        )
    )

    fun evaluateCenterRayHit(
        remotes: List<RoomPlayerState>,
        localYawDeg: Float,
        localPitchDeg: Float,
        baseDamage: Int,
        attachments: Set<String>,
        anchor: ArAnchorAlignment = ArAnchorAlignment()
    ): HitCheckResult? {
        var best: HitCheckResult? = null
        var bestScore = Float.MAX_VALUE
        val forgivenessBonus = if ("laser_pointer" in attachments) 0.018f else 0.006f
        val rayX = 0.5f
        val rayY = 0.5f

        remotes.forEachIndexed { idx, p ->
            if (!p.alive || p.hp <= 0) return@forEachIndexed
            val (sx, sy) = projectRemoteToScreen(localYawDeg, localPitchDeg, idx, remotes.size, p, anchor)
            val colliders = buildCollidersForRemote(p, sx, sy, forgivenessBonus)
            for (c in colliders) {
                val dx = abs(rayX - c.centerX)
                val dy = abs(rayY - c.centerY)
                if (dx <= c.halfW && dy <= c.halfH) {
                    val dist = sqrt(dx * dx + dy * dy)
                    // Prioritize head > torso > limbs if overlapping
                    val priorityBias = when (c.hitZone) {
                        HitZone.HEAD -> -0.05f
                        HitZone.TORSO -> -0.02f
                        else -> 0f
                    }
                    val weighted = dist + priorityBias
                    if (weighted < bestScore) {
                        bestScore = weighted
                        val rawDmg = baseDamage * 0.55f * c.hitZone.multiplier
                        val dmg = rawDmg.toInt().coerceIn(8, 120)
                        best = HitCheckResult(p, c.hitZone, dmg, c.centerX, c.centerY)
                    }
                    break
                }
            }
        }
        return best
    }

    fun computeHitDirectionDeg(
        attackerPosX: Float, attackerPosZ: Float,
        victimPosX: Float, victimPosZ: Float
    ): Float {
        val rad = atan2((attackerPosX - victimPosX).toDouble(), (attackerPosZ - victimPosZ).toDouble())
        return Math.toDegrees(rad).toFloat()
    }
}
