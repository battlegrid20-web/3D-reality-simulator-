package com.example.progression

import android.content.Context
import android.util.Log
import com.example.firebase.FirestoreProvider
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Tier definitions for the 100% Free-to-Play Temporary Ad-Free Pass
 * earned exclusively through watching optional Rewarded Ads (Zero Real Money).
 */
enum class AdFreeTier(
    val id: String,
    val label: String,
    val requiredAds: Int,
    val durationHours: Int,
    val bonusLabel: String
) {
    TIER_6H("tier_6h", "6 HOURS AD-FREE", 1000, 6, "No banners or interstitials"),
    TIER_48H("tier_48h", "48 HOURS (2 DAYS)", 1500, 48, "2 full days ad-free"),
    TIER_120H("tier_120h", "120 HOURS (5 DAYS)", 2000, 120, "+ Supporter Gold Weapon Skin")
}

data class IntermediateAdMilestone(
    val id: String,
    val adsRequired: Int,
    val rewardTitle: String,
    val coinsReward: Int,
    val cosmeticUnlock: String = ""
)

data class AdPassState(
    val totalAdsWatched: Int = 0,
    val cycleAdsWatched: Int = 0,
    val adFreeUntilMs: Long = 0L,
    val claimedTiers: Set<String> = emptySet(),
    val claimedMilestones: Set<String> = emptySet(),
    val supporterGoldUnlocked: Boolean = false,
    val lastAdWatchedAtMs: Long = 0L
) {
    fun isAdFreeActive(nowMs: Long = System.currentTimeMillis()): Boolean = adFreeUntilMs > nowMs

    fun remainingAdFreeMs(nowMs: Long = System.currentTimeMillis()): Long =
        (adFreeUntilMs - nowMs).coerceAtLeast(0L)

    fun formatCountdown(nowMs: Long = System.currentTimeMillis()): String {
        val rem = remainingAdFreeMs(nowMs)
        if (rem <= 0L) return ""
        val totalMin = rem / 60_000L
        val days = totalMin / (60L * 24L)
        val hours = (totalMin % (60L * 24L)) / 60L
        val mins = totalMin % 60L
        return when {
            days > 0 -> "${days}d ${hours}h ${mins}m left"
            hours > 0 -> "${hours}h ${mins}m left"
            else -> "${mins.coerceAtLeast(1)}m left"
        }
    }

    fun nextUnclaimedTier(): AdFreeTier =
        AdFreeTier.entries.firstOrNull { it.id !in claimedTiers } ?: AdFreeTier.TIER_120H
}

/**
 * Persistent Ad-Progress & Temporary Ad-Free Pass manager backed by
 * Firestore `users/{uid}/adPass/status` with local SharedPreferences caching.
 * Strictly zero real-money purchases, cards, or payment gateways.
 */
class AdPassManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("strikecam_ad_pass", Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "AdPassManager"
        const val AD_PASS_DOC_ID = "status"

        val INTERMEDIATE_MILESTONES: List<IntermediateAdMilestone> = listOf(
            IntermediateAdMilestone("m_25", 25, "+150 Coins", 150),
            IntermediateAdMilestone("m_50", 50, "+250 Coins & Ember Trail", 250, "trail_ember"),
            IntermediateAdMilestone("m_100", 100, "+500 Coins & Tactical Cyan Camo", 500, "camo_cyan"),
            IntermediateAdMilestone("m_250", 250, "+750 Coins & Neon Grenade Trail", 750, "trail_neon"),
            IntermediateAdMilestone("m_500", 500, "+1,200 Coins & Diamond Reticle", 1200, "reticle_diamond"),
            IntermediateAdMilestone("m_750", 750, "+1,500 Coins & Solar Burst Skin", 1500, "camo_solar")
        )
    }

    fun loadLocal(): AdPassState {
        return AdPassState(
            totalAdsWatched = prefs.getInt("totalAdsWatched", 0),
            cycleAdsWatched = prefs.getInt("cycleAdsWatched", 0),
            adFreeUntilMs = prefs.getLong("adFreeUntilMs", 0L),
            claimedTiers = prefs.getStringSet("claimedTiers", emptySet()).orEmpty().toSet(),
            claimedMilestones = prefs.getStringSet("claimedMilestones", emptySet()).orEmpty().toSet(),
            supporterGoldUnlocked = prefs.getBoolean("supporterGoldUnlocked", false),
            lastAdWatchedAtMs = prefs.getLong("lastAdWatchedAtMs", 0L)
        )
    }

    private fun saveLocal(state: AdPassState) {
        prefs.edit()
            .putInt("totalAdsWatched", state.totalAdsWatched)
            .putInt("cycleAdsWatched", state.cycleAdsWatched)
            .putLong("adFreeUntilMs", state.adFreeUntilMs)
            .putStringSet("claimedTiers", state.claimedTiers)
            .putStringSet("claimedMilestones", state.claimedMilestones)
            .putBoolean("supporterGoldUnlocked", state.supporterGoldUnlocked)
            .putLong("lastAdWatchedAtMs", state.lastAdWatchedAtMs)
            .apply()
    }

    suspend fun syncFromCloud(uid: String?): AdPassState {
        val local = loadLocal()
        if (uid.isNullOrBlank()) return local
        val path = "users/$uid/adPass/$AD_PASS_DOC_ID"
        val db = FirestoreProvider.dbOrNull(appContext) ?: return local
        return try {
            val snap = db
                .collection("users").document(uid)
                .collection("adPass").document(AD_PASS_DOC_ID)
                .get().await()
            if (!snap.exists()) return local
            val d = snap.data.orEmpty()
            val merged = AdPassState(
                totalAdsWatched = maxOf(local.totalAdsWatched, (d["totalAdsWatched"] as? Number)?.toInt() ?: 0),
                cycleAdsWatched = maxOf(local.cycleAdsWatched, (d["cycleAdsWatched"] as? Number)?.toInt() ?: 0),
                adFreeUntilMs = maxOf(local.adFreeUntilMs, (d["adFreeUntil"] as? Number)?.toLong() ?: 0L),
                claimedTiers = local.claimedTiers + (d["claimedTiers"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                claimedMilestones = local.claimedMilestones + (d["claimedMilestones"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                supporterGoldUnlocked = local.supporterGoldUnlocked || (d["supporterGoldUnlocked"] as? Boolean ?: false),
                lastAdWatchedAtMs = maxOf(local.lastAdWatchedAtMs, (d["lastAdWatchedAtMs"] as? Number)?.toLong() ?: 0L)
            )
            saveLocal(merged)
            merged
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "syncFromCloud skipped for $path", e)
            local
        }
    }

    suspend fun recordCompletedRewardedAd(uid: String?, current: AdPassState): AdPassState {
        val now = System.currentTimeMillis()
        val updated = current.copy(
            totalAdsWatched = current.totalAdsWatched + 1,
            cycleAdsWatched = current.cycleAdsWatched + 1,
            lastAdWatchedAtMs = now
        )
        saveLocal(updated)
        if (!uid.isNullOrBlank()) {
            pushToCloud(uid, updated)
        }
        return updated
    }

    suspend fun claimMilestone(
        uid: String?,
        current: AdPassState,
        milestone: IntermediateAdMilestone
    ): Result<AdPassState> {
        if (milestone.id in current.claimedMilestones) {
            return Result.failure(IllegalStateException("Already claimed"))
        }
        if (current.totalAdsWatched < milestone.adsRequired) {
            return Result.failure(IllegalStateException("Watch ${milestone.adsRequired - current.totalAdsWatched} more ads"))
        }
        val updated = current.copy(claimedMilestones = current.claimedMilestones + milestone.id)
        saveLocal(updated)
        if (!uid.isNullOrBlank()) pushToCloud(uid, updated)
        return Result.success(updated)
    }

    suspend fun claimAdFreeTier(
        uid: String?,
        current: AdPassState,
        tier: AdFreeTier
    ): Result<AdPassState> {
        if (tier.id in current.claimedTiers) {
            return Result.failure(IllegalStateException("Tier already claimed this cycle"))
        }
        if (current.cycleAdsWatched < tier.requiredAds) {
            return Result.failure(IllegalStateException("Need ${tier.requiredAds - current.cycleAdsWatched} more ads"))
        }
        val now = System.currentTimeMillis()
        val base = maxOf(now, current.adFreeUntilMs)
        val grantedMs = tier.durationHours * 3_600_000L
        val nextClaimed = current.claimedTiers + tier.id
        val completedCycle = tier == AdFreeTier.TIER_120H
        val updated = current.copy(
            cycleAdsWatched = if (completedCycle) 0 else current.cycleAdsWatched,
            claimedTiers = if (completedCycle) emptySet() else nextClaimed,
            adFreeUntilMs = base + grantedMs,
            supporterGoldUnlocked = current.supporterGoldUnlocked || tier == AdFreeTier.TIER_120H
        )
        saveLocal(updated)
        if (!uid.isNullOrBlank()) pushToCloud(uid, updated)
        return Result.success(updated)
    }

    private suspend fun pushToCloud(uid: String, state: AdPassState) {
        val path = "users/$uid/adPass/$AD_PASS_DOC_ID"
        try {
            val payload = hashMapOf<String, Any>(
                "uid" to uid,
                "totalAdsWatched" to state.totalAdsWatched,
                "cycleAdsWatched" to state.cycleAdsWatched,
                "adFreeUntil" to state.adFreeUntilMs,
                "claimedTiers" to state.claimedTiers.toList().take(10),
                "claimedMilestones" to state.claimedMilestones.toList().take(30),
                "supporterGoldUnlocked" to state.supporterGoldUnlocked,
                "lastAdWatchedAtMs" to state.lastAdWatchedAtMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val db = FirestoreProvider.dbOrNull(appContext) ?: return
            db
                .collection("users").document(uid)
                .collection("adPass").document(AD_PASS_DOC_ID)
                .set(payload)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }
}
