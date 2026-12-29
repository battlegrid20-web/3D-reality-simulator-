package com.example.progression

import android.content.Context
import java.util.Calendar
import kotlin.random.Random

enum class MissionMetric {
    AR_WINS,
    GYRO_HEADSHOTS,
    GRENADES_THROWN,
    BOT_ELIMS,
    SHOTS_LANDED
}

data class DailyMission(
    val id: String,
    val title: String,
    val metric: MissionMetric,
    val target: Int,
    val progress: Int = 0,
    val xpReward: Int = 150,
    val tokenReward: Int = 2,
    val claimed: Boolean = false
) {
    val isComplete: Boolean get() = progress >= target
}

data class CrateReward(
    val title: String,
    val category: String, // CAMO | RETICLE | HITMARKER | TOKENS
    val id: String,
    val rarity: String
)

data class DailyProgressionState(
    val dayKey: Int = 0,
    val missions: List<DailyMission> = emptyList(),
    val xp: Int = 0,
    val weaponTokens: Int = 0,
    val freeCrateClaimedToday: Boolean = false,
    val unlockedCamos: Set<String> = emptySet(),
    val unlockedReticles: Set<String> = setOf("crosshair"),
    val unlockedHitColors: Set<String> = setOf("white"),
    val equippedReticle: String = "crosshair",
    val equippedHitColor: String = "white",
    val lastCrateReward: CrateReward? = null
)

/**
 * Manages 3 rotating daily missions + Free Daily Spin Crate (+ extra crate via Rewarded Ad).
 * Zero real-money transactions — strictly earned through gameplay & optional rewarded ads.
 */
class DailyMissionsManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("strikecam_daily_missions", Context.MODE_PRIVATE)

    companion object {
        private val MISSION_POOL = listOf(
            DailyMission("m_ar_win", "Win 2 AR Multiplayer Matches", MissionMetric.AR_WINS, 2, xpReward = 260, tokenReward = 3),
            DailyMission("m_gyro_hs", "Get 5 Headshots with Gyro On", MissionMetric.GYRO_HEADSHOTS, 5, xpReward = 220, tokenReward = 3),
            DailyMission("m_gren", "Throw 3 Frag Grenades", MissionMetric.GRENADES_THROWN, 3, xpReward = 140, tokenReward = 2),
            DailyMission("m_bots", "Eliminate 6 Practice Bots", MissionMetric.BOT_ELIMS, 6, xpReward = 180, tokenReward = 2),
            DailyMission("m_hits", "Land 12 Shots in Combat", MissionMetric.SHOTS_LANDED, 12, xpReward = 160, tokenReward = 2)
        )

        private val CRATE_LOOT = listOf(
            CrateReward("Arctic Pulse Camo", "CAMO", "camo_arctic", "RARE"),
            CrateReward("Neon Tiger Camo", "CAMO", "camo_neon_tiger", "EPIC"),
            CrateReward("Desert Recon Camo", "CAMO", "camo_desert", "COMMON"),
            CrateReward("Dot Precision Reticle", "RETICLE", "dot", "RARE"),
            CrateReward("Tactical Ring Reticle", "RETICLE", "ring", "EPIC"),
            CrateReward("Chevron Apex Reticle", "RETICLE", "chevron", "RARE"),
            CrateReward("Cyan Hit-Marker", "HITMARKER", "cyan", "RARE"),
            CrateReward("Gold Hit-Marker", "HITMARKER", "gold", "EPIC"),
            CrateReward("Neon Lime Hit-Marker", "HITMARKER", "lime", "RARE"),
            CrateReward("+3 Weapon Tokens", "TOKENS", "tokens_3", "COMMON")
        )
    }

    private fun todayKey(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
    }

    fun load(): DailyProgressionState {
        val today = todayKey()
        val storedDay = prefs.getInt("dayKey", -1)
        val missions = if (storedDay == today) {
            pickDailyThree(today).map { m ->
                m.copy(
                    progress = prefs.getInt("prog_${m.id}", 0),
                    claimed = prefs.getBoolean("claim_${m.id}", false)
                )
            }
        } else {
            val fresh = pickDailyThree(today)
            val ed = prefs.edit().putInt("dayKey", today).putBoolean("freeCrateClaimed", false)
            fresh.forEach {
                ed.putInt("prog_${it.id}", 0).putBoolean("claim_${it.id}", false)
            }
            ed.apply()
            fresh
        }

        return DailyProgressionState(
            dayKey = today,
            missions = missions,
            xp = prefs.getInt("xp", 0),
            weaponTokens = prefs.getInt("weaponTokens", 0),
            freeCrateClaimedToday = if (storedDay == today) prefs.getBoolean("freeCrateClaimed", false) else false,
            unlockedCamos = prefs.getStringSet("unlockedCamos", emptySet()).orEmpty().toSet(),
            unlockedReticles = prefs.getStringSet("unlockedReticles", setOf("crosshair")).orEmpty().toSet(),
            unlockedHitColors = prefs.getStringSet("unlockedHitColors", setOf("white")).orEmpty().toSet(),
            equippedReticle = prefs.getString("equippedReticle", "crosshair") ?: "crosshair",
            equippedHitColor = prefs.getString("equippedHitColor", "white") ?: "white"
        )
    }

    private fun pickDailyThree(dayKey: Int): List<DailyMission> {
        val rng = Random(dayKey)
        return MISSION_POOL.shuffled(rng).take(3)
    }

    fun increment(current: DailyProgressionState, metric: MissionMetric, amount: Int = 1): DailyProgressionState {
        val ed = prefs.edit()
        val nextMissions = current.missions.map { m ->
            if (m.metric == metric && !m.claimed) {
                val p = (m.progress + amount).coerceAtMost(m.target)
                ed.putInt("prog_${m.id}", p)
                m.copy(progress = p)
            } else m
        }
        ed.apply()
        return current.copy(missions = nextMissions)
    }

    fun claimMission(current: DailyProgressionState, missionId: String): DailyProgressionState {
        val target = current.missions.firstOrNull { it.id == missionId } ?: return current
        if (!target.isComplete || target.claimed) return current
        val nextXp = current.xp + target.xpReward
        val nextTokens = current.weaponTokens + target.tokenReward
        prefs.edit()
            .putBoolean("claim_${target.id}", true)
            .putInt("xp", nextXp)
            .putInt("weaponTokens", nextTokens)
            .apply()
        return current.copy(
            xp = nextXp,
            weaponTokens = nextTokens,
            missions = current.missions.map { if (it.id == missionId) it.copy(claimed = true) else it }
        )
    }

    fun spinCrate(current: DailyProgressionState, fromRewardedAd: Boolean): DailyProgressionState {
        if (!fromRewardedAd && current.freeCrateClaimedToday) return current
        val reward = CRATE_LOOT[Random.nextInt(CRATE_LOOT.size)]
        val nextCamos = current.unlockedCamos.toMutableSet()
        val nextReticles = current.unlockedReticles.toMutableSet()
        val nextColors = current.unlockedHitColors.toMutableSet()
        var nextTokens = current.weaponTokens
        var nextRet = current.equippedReticle
        var nextCol = current.equippedHitColor

        when (reward.category) {
            "CAMO" -> nextCamos += reward.id
            "RETICLE" -> {
                nextReticles += reward.id
                nextRet = reward.id
            }
            "HITMARKER" -> {
                nextColors += reward.id
                nextCol = reward.id
            }
            "TOKENS" -> nextTokens += 3
        }

        val freeClaimed = current.freeCrateClaimedToday || !fromRewardedAd
        prefs.edit()
            .putBoolean("freeCrateClaimed", freeClaimed)
            .putInt("weaponTokens", nextTokens)
            .putStringSet("unlockedCamos", nextCamos)
            .putStringSet("unlockedReticles", nextReticles)
            .putStringSet("unlockedHitColors", nextColors)
            .putString("equippedReticle", nextRet)
            .putString("equippedHitColor", nextCol)
            .apply()

        return current.copy(
            freeCrateClaimedToday = freeClaimed,
            weaponTokens = nextTokens,
            unlockedCamos = nextCamos,
            unlockedReticles = nextReticles,
            unlockedHitColors = nextColors,
            equippedReticle = nextRet,
            equippedHitColor = nextCol,
            lastCrateReward = reward
        )
    }

    fun equipReticle(current: DailyProgressionState, reticleId: String): DailyProgressionState {
        if (reticleId !in current.unlockedReticles) return current
        prefs.edit().putString("equippedReticle", reticleId).apply()
        return current.copy(equippedReticle = reticleId)
    }

    fun equipHitColor(current: DailyProgressionState, colorId: String): DailyProgressionState {
        if (colorId !in current.unlockedHitColors) return current
        prefs.edit().putString("equippedHitColor", colorId).apply()
        return current.copy(equippedHitColor = colorId)
    }
}
