package com.example.progression

/**
 * In-Match Killstreak / Scorestreak Perk tracker:
 * - 3 Eliminations: Recon Pulse (highlights opponent outlines for 4 seconds)
 * - 5 Eliminations: Rapid Reload & Speed Boost for 10 seconds
 * - 7 Eliminations: Cluster Mini-Grenade slot unlocked for current life
 */
data class KillstreakState(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalShotsFired: Int = 0,
    val totalShotsHit: Int = 0,
    val totalHeadshots: Int = 0,
    val totalElims: Int = 0,
    val reconPulseRemainingSec: Float = 0f,
    val speedBoostRemainingSec: Float = 0f,
    val clusterGrenadeReady: Boolean = false,
    val lastUnlockedBanner: String? = null,
    val bannerTimerSec: Float = 0f
) {
    val isReconActive: Boolean get() = reconPulseRemainingSec > 0f
    val isSpeedBoostActive: Boolean get() = speedBoostRemainingSec > 0f
    val accuracyPct: Int
        get() = if (totalShotsFired <= 0) 0 else ((totalShotsHit * 100f) / totalShotsFired).toInt().coerceIn(0, 100)
}

object KillstreakManager {
    const val RECON_STREAK = 3
    const val SPEED_STREAK = 5
    const val CLUSTER_STREAK = 7

    const val RECON_DURATION_SEC = 4.0f
    const val SPEED_DURATION_SEC = 10.0f

    fun recordShot(state: KillstreakState): KillstreakState =
        state.copy(totalShotsFired = state.totalShotsFired + 1)

    fun recordHit(state: KillstreakState, isHeadshot: Boolean): KillstreakState =
        state.copy(
            totalShotsHit = state.totalShotsHit + 1,
            totalHeadshots = if (isHeadshot) state.totalHeadshots + 1 else state.totalHeadshots
        )

    fun recordElimination(state: KillstreakState): KillstreakState {
        val nextStreak = state.currentStreak + 1
        var recon = state.reconPulseRemainingSec
        var speed = state.speedBoostRemainingSec
        var cluster = state.clusterGrenadeReady
        var banner = state.lastUnlockedBanner
        var bannerTime = state.bannerTimerSec

        when (nextStreak) {
            RECON_STREAK -> {
                recon = RECON_DURATION_SEC
                banner = "3-STREAK: RECON PULSE (4s)!"
                bannerTime = 3.0f
            }
            SPEED_STREAK -> {
                speed = SPEED_DURATION_SEC
                banner = "5-STREAK: RAPID RELOAD & SPEED (10s)!"
                bannerTime = 3.2f
            }
            CLUSTER_STREAK -> {
                cluster = true
                banner = "7-STREAK: CLUSTER MINI-GRENADE READY!"
                bannerTime = 3.5f
            }
        }

        return state.copy(
            currentStreak = nextStreak,
            longestStreak = maxOf(state.longestStreak, nextStreak),
            totalElims = state.totalElims + 1,
            reconPulseRemainingSec = recon,
            speedBoostRemainingSec = speed,
            clusterGrenadeReady = cluster,
            lastUnlockedBanner = banner,
            bannerTimerSec = bannerTime
        )
    }

    fun consumeClusterGrenade(state: KillstreakState): KillstreakState =
        state.copy(clusterGrenadeReady = false)

    fun resetOnDeath(state: KillstreakState): KillstreakState =
        state.copy(
            currentStreak = 0,
            reconPulseRemainingSec = 0f,
            speedBoostRemainingSec = 0f,
            clusterGrenadeReady = false
        )

    fun tick(state: KillstreakState, dt: Float): KillstreakState {
        if (state.reconPulseRemainingSec <= 0f &&
            state.speedBoostRemainingSec <= 0f &&
            state.bannerTimerSec <= 0f
        ) {
            return state
        }
        val nextBannerTime = (state.bannerTimerSec - dt).coerceAtLeast(0f)
        return state.copy(
            reconPulseRemainingSec = (state.reconPulseRemainingSec - dt).coerceAtLeast(0f),
            speedBoostRemainingSec = (state.speedBoostRemainingSec - dt).coerceAtLeast(0f),
            bannerTimerSec = nextBannerTime,
            lastUnlockedBanner = if (nextBannerTime <= 0f) null else state.lastUnlockedBanner
        )
    }

    fun resetForNewMatch(): KillstreakState = KillstreakState()
}

/**
 * Safe preset Quick-Chat emotes (kid-and-adult friendly; zero free-text chat).
 */
enum class QuickChatEmote(val id: String, val text: String) {
    NICE_SHOT("nice_shot", "Nice Shot!"),
    REMATCH("rematch", "Rematch?"),
    COVER_ME("cover_me", "Cover Me!"),
    GG("gg", "GG!")
}
