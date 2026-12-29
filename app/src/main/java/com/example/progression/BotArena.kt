package com.example.progression

import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

enum class BotArchetype(val label: String, val maxHp: Int, val speed: Float) {
    STRAFE_DUMMY("DUMMY", 80, 0.9f),
    SCOUT_BOT("SCOUT", 100, 1.55f),
    RIFLE_BOT("STRIKER", 120, 1.1f),
    HEAVY_BOT("HEAVY", 160, 0.65f)
}

data class PracticeBot(
    val id: Int,
    val name: String,
    val archetype: BotArchetype,
    val baseNormX: Float,
    val normY: Float,
    val phaseOffset: Float,
    val normX: Float = baseNormX,
    val hp: Int = archetype.maxHp,
    val alive: Boolean = true,
    val respawnSec: Float = 0f,
    val hitFlash: Float = 0f
)

data class BotShotResult(
    val botId: Int,
    val botName: String,
    val headshot: Boolean,
    val damage: Int,
    val eliminated: Boolean,
    val screenX: Float,
    val screenY: Float
)

/**
 * Solo Training Range & Bot Sparring Arena logic for testing Gyro sensitivity,
 * attachments, recoil, and procedural 3D grenade arcs before entering live multiplayer.
 */
object BotArenaEngine {

    fun spawnInitialBots(): List<PracticeBot> = listOf(
        PracticeBot(1, "DUMMY-A", BotArchetype.STRAFE_DUMMY, 0.24f, 0.48f, 0.0f),
        PracticeBot(2, "SCOUT-1", BotArchetype.SCOUT_BOT, 0.48f, 0.46f, 1.4f),
        PracticeBot(3, "STRIKER", BotArchetype.RIFLE_BOT, 0.68f, 0.50f, 2.7f),
        PracticeBot(4, "HEAVY-X", BotArchetype.HEAVY_BOT, 0.84f, 0.45f, 4.1f)
    )

    fun stepBots(bots: List<PracticeBot>, timeSec: Float, dt: Float): List<PracticeBot> {
        return bots.map { bot ->
            if (!bot.alive) {
                val rem = bot.respawnSec - dt
                if (rem <= 0f) {
                    bot.copy(alive = true, hp = bot.archetype.maxHp, respawnSec = 0f, hitFlash = 0f)
                } else {
                    bot.copy(respawnSec = rem, hitFlash = 0f)
                }
            } else {
                val sway = sin(timeSec * bot.archetype.speed + bot.phaseOffset) * 0.095f
                bot.copy(
                    normX = (bot.baseNormX + sway).coerceIn(0.14f, 0.86f),
                    hitFlash = (bot.hitFlash - dt * 4.5f).coerceAtLeast(0f)
                )
            }
        }
    }

    /**
     * Center-reticle raycast against moving bots with head (1.5x), torso (1.0x), and limb (0.75x) zones.
     */
    fun evaluateShot(
        bots: List<PracticeBot>,
        reticleX: Float,
        reticleY: Float,
        baseDamage: Int
    ): Pair<List<PracticeBot>, BotShotResult?> {
        var bestIdx = -1
        var bestDist = Float.MAX_VALUE
        var bestHeadshot = false
        var bestDmg = 0

        bots.forEachIndexed { idx, b ->
            if (!b.alive) return@forEachIndexed
            val dx = abs(reticleX - b.normX)
            val headDy = abs(reticleY - (b.normY - 0.09f))
            val bodyDy = abs(reticleY - (b.normY + 0.01f))
            val limbDy = abs(reticleY - (b.normY + 0.11f))

            val hitZoneMult: Float
            val isHead: Boolean
            val hit: Boolean
            when {
                dx <= 0.055f && headDy <= 0.058f -> {
                    hitZoneMult = 1.5f; isHead = true; hit = true
                }
                dx <= 0.072f && bodyDy <= 0.095f -> {
                    hitZoneMult = 1.0f; isHead = false; hit = true
                }
                dx <= 0.088f && limbDy <= 0.105f -> {
                    hitZoneMult = 0.75f; isHead = false; hit = true
                }
                else -> {
                    hitZoneMult = 0f; isHead = false; hit = false
                }
            }
            if (hit) {
                val dist = sqrt(dx * dx + bodyDy * bodyDy)
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = idx
                    bestHeadshot = isHead
                    bestDmg = (baseDamage * 0.65f * hitZoneMult).toInt().coerceIn(10, 120)
                }
            }
        }

        if (bestIdx < 0) return bots to null

        val target = bots[bestIdx]
        val nextHp = (target.hp - bestDmg).coerceAtLeast(0)
        val elim = nextHp == 0
        val updatedBots = bots.mapIndexed { idx, b ->
            if (idx == bestIdx) {
                b.copy(
                    hp = nextHp,
                    alive = !elim,
                    respawnSec = if (elim) 2.5f else 0f,
                    hitFlash = 1f
                )
            } else b
        }
        return updatedBots to BotShotResult(
            botId = target.id,
            botName = target.name,
            headshot = bestHeadshot,
            damage = bestDmg,
            eliminated = elim,
            screenX = target.normX,
            screenY = target.normY
        )
    }

    fun applyGrenadeSplash(
        bots: List<PracticeBot>,
        impactNormX: Float,
        impactNormY: Float
    ): Pair<List<PracticeBot>, Int> {
        var elims = 0
        val next = bots.map { b ->
            if (!b.alive) return@map b
            val dx = b.normX - impactNormX
            val dy = b.normY - impactNormY
            val dist = sqrt(dx * dx + dy * dy)
            if (dist <= 0.28f) {
                val dmg = (95f * (1f - dist / 0.30f)).toInt().coerceAtLeast(20)
                val hp = (b.hp - dmg).coerceAtLeast(0)
                val dead = hp == 0
                if (dead) elims++
                b.copy(hp = hp, alive = !dead, respawnSec = if (dead) 2.5f else 0f, hitFlash = 1f)
            } else b
        }
        return next to elims
    }
}
