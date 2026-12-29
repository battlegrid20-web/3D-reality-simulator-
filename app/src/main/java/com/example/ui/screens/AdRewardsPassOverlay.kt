package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.progression.AdFreeTier
import com.example.progression.AdPassManager
import com.example.progression.AdPassState
import com.example.progression.DailyProgressionState
import com.example.progression.IntermediateAdMilestone
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalRed
import com.example.ui.theme.TacticalSurface
import kotlinx.coroutines.delay

private enum class RewardsTab(val label: String) {
    AD_PASS("AD-FREE PASS"),
    MISSIONS("DAILY MISSIONS"),
    CRATE("SPIN CRATE")
}

@Composable
fun AdRewardsPassOverlay(
    adPass: AdPassState,
    daily: DailyProgressionState,
    isRewardedAdReady: Boolean,
    showSimulatedTestAdPlayer: Boolean,
    onWatchAdForPass: () -> Unit,
    onSimulatedTestAdComplete: () -> Unit,
    onCancelSimulatedTestAd: () -> Unit,
    onClaimTier: (AdFreeTier) -> Unit,
    onClaimMilestone: (IntermediateAdMilestone) -> Unit,
    onClaimMission: (String) -> Unit,
    onSpinFreeCrate: () -> Unit,
    onSpinAdCrate: () -> Unit,
    onEquipReticle: (String) -> Unit,
    onEquipHitColor: (String) -> Unit,
    onClose: () -> Unit
) {
    var activeTab by remember { mutableStateOf(RewardsTab.AD_PASS) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD8050A10))
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = TacticalObsidian,
            border = BorderStroke(1.8.dp, CoinGold),
            modifier = Modifier
                .fillMaxHeight(0.94f)
                .widthIn(max = 820.dp)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "FREE REWARDS & AD-FREE PASS",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                            color = CoinGold
                        )
                        Text(
                            text = "100% Free-to-Play • Zero Real Money • Earned via Gameplay & Optional Rewarded Ads",
                            style = MaterialTheme.typography.labelSmall,
                            color = StrikeGreen
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("ad_pass_close_btn")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Tab bar
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RewardsTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CoinGold else TacticalSurface,
                            border = BorderStroke(1.2.dp, if (selected) Color.White else Color(0x44FFFFFF)),
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .clickable { activeTab = tab }
                                .testTag("rewards_tab_${tab.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) TacticalObsidian else Color.White,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (activeTab) {
                    RewardsTab.AD_PASS -> AdPassTabBody(
                        adPass = adPass,
                        isRewardedAdReady = isRewardedAdReady,
                        onWatchAd = onWatchAdForPass,
                        onClaimTier = onClaimTier,
                        onClaimMilestone = onClaimMilestone
                    )
                    RewardsTab.MISSIONS -> DailyMissionsTabBody(
                        daily = daily,
                        onClaimMission = onClaimMission
                    )
                    RewardsTab.CRATE -> SpinCrateTabBody(
                        daily = daily,
                        isRewardedAdReady = isRewardedAdReady,
                        onSpinFree = onSpinFreeCrate,
                        onSpinAd = onSpinAdCrate,
                        onEquipReticle = onEquipReticle,
                        onEquipHitColor = onEquipHitColor
                    )
                }
            }
        }

        // Simulated test-ad player overlay (shown in DEBUG builds when Unity Ads returns NO_FILL)
        if (showSimulatedTestAdPlayer) {
            SimulatedTestAdDialog(
                onComplete = onSimulatedTestAdComplete,
                onCancel = onCancelSimulatedTestAd
            )
        }
    }
}

@Composable
private fun AdPassTabBody(
    adPass: AdPassState,
    isRewardedAdReady: Boolean,
    onWatchAd: () -> Unit,
    onClaimTier: (AdFreeTier) -> Unit,
    onClaimMilestone: (IntermediateAdMilestone) -> Unit
) {
    val nextTier = adPass.nextUnclaimedTier()
    val progress = (adPass.cycleAdsWatched.toFloat() / nextTier.requiredAds.toFloat()).coerceIn(0f, 1f)
    val adFreeActive = adPass.isAdFreeActive()

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Active countdown banner or progress summary
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (adFreeActive) Color(0xFF102A1C) else Color(0xFF141D26),
                border = BorderStroke(1.5.dp, if (adFreeActive) StrikeGreen else TacticalCyan)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = if (adFreeActive) StrikeGreen else TacticalCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (adFreeActive) {
                                    "Ad-Free Active: ${adPass.formatCountdown()}"
                                } else {
                                    "Cycle Progress: ${adPass.cycleAdsWatched} / ${nextTier.requiredAds} Ads"
                                },
                                color = if (adFreeActive) StrikeGreen else Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black)
                            )
                        }
                        Text(
                            text = "Lifetime: ${adPass.totalAdsWatched}",
                            color = CoinGold,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = if (adFreeActive) StrikeGreen else CoinGold,
                        trackColor = Color(0xFF283442),
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (adFreeActive) "Banners & interstitials suppressed. Optional rewarded ads still give loot!"
                            else "Next: ${nextTier.label} (${nextTier.bonusLabel})",
                            color = Color(0xFFB8C7D6),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onWatchAd,
                            colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen, contentColor = TacticalObsidian),
                            modifier = Modifier.height(48.dp).testTag("ad_pass_watch_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isRewardedAdReady) "WATCH AD (+1)" else "TEST AD (+1)",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Temporary Ad-Free Tiers
        item {
            Text(
                text = "TEMPORARY AD-FREE TIERS",
                color = CoinGold,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black)
            )
        }
        items(AdFreeTier.entries) { tier ->
            val claimed = tier.id in adPass.claimedTiers
            val eligible = !claimed && adPass.cycleAdsWatched >= tier.requiredAds
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TacticalSurface,
                border = BorderStroke(1.2.dp, if (claimed) StrikeGreen else if (eligible) CoinGold else Color(0x33FFFFFF))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tier.label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Text("${tier.requiredAds} Ads • ${tier.bonusLabel}", color = Color(0xFF9EB0C2), fontSize = 11.sp)
                    }
                    Button(
                        onClick = { onClaimTier(tier) },
                        enabled = eligible,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoinGold,
                            contentColor = TacticalObsidian
                        ),
                        modifier = Modifier.height(48.dp).testTag("claim_tier_${tier.id}")
                    ) {
                        Text(
                            text = when {
                                claimed -> "CLAIMED"
                                eligible -> "CLAIM"
                                else -> "${adPass.cycleAdsWatched}/${tier.requiredAds}"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Intermediate Milestones every 25 / 50 / 100 / 250 / 500 / 750 ads
        item {
            Text(
                text = "INTERMEDIATE MILESTONE REWARDS",
                color = TacticalCyan,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black)
            )
        }
        items(AdPassManager.INTERMEDIATE_MILESTONES) { m ->
            val claimed = m.id in adPass.claimedMilestones
            val eligible = !claimed && adPass.totalAdsWatched >= m.adsRequired
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF121C25),
                border = BorderStroke(1.dp, if (eligible) StrikeGreen else Color(0x28FFFFFF))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (claimed) Icons.Filled.CheckCircle else Icons.Filled.Star,
                            contentDescription = null,
                            tint = if (claimed) StrikeGreen else CoinGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text("${m.adsRequired} Ads → ${m.rewardTitle}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    Button(
                        onClick = { onClaimMilestone(m) },
                        enabled = eligible,
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalCyan, contentColor = TacticalObsidian),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (claimed) "DONE" else if (eligible) "CLAIM" else "${m.adsRequired}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyMissionsTabBody(
    daily: DailyProgressionState,
    onClaimMission: (String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF13202A),
                border = BorderStroke(1.2.dp, TacticalCyan)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("XP: ${daily.xp}", color = TacticalCyan, fontWeight = FontWeight.Black)
                    Text("Weapon Tokens: ${daily.weaponTokens}", color = CoinGold, fontWeight = FontWeight.Black)
                }
            }
        }
        items(daily.missions) { m ->
            val pct = (m.progress.toFloat() / m.target.coerceAtLeast(1)).coerceIn(0f, 1f)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TacticalSurface,
                border = BorderStroke(1.2.dp, if (m.claimed) StrikeGreen else if (m.isComplete) CoinGold else Color(0x33FFFFFF))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(m.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${m.progress}/${m.target} • +${m.xpReward} XP • +${m.tokenReward} Tokens", color = Color(0xFF9EB0C2), fontSize = 11.sp)
                        LinearProgressIndicator(
                            progress = { pct },
                            color = if (m.isComplete) StrikeGreen else TacticalCyan,
                            trackColor = Color(0xFF283442),
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = { onClaimMission(m.id) },
                        enabled = m.isComplete && !m.claimed,
                        colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen, contentColor = TacticalObsidian),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (m.claimed) "DONE" else if (m.isComplete) "CLAIM" else "ACTIVE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpinCrateTabBody(
    daily: DailyProgressionState,
    isRewardedAdReady: Boolean,
    onSpinFree: () -> Unit,
    onSpinAd: () -> Unit,
    onEquipReticle: (String) -> Unit,
    onEquipHitColor: (String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1A1525),
                border = BorderStroke(1.5.dp, CoinGold)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = CoinGold, modifier = Modifier.size(26.dp))
                        Text("FREE COSMETIC CRATE", color = CoinGold, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                    Text(
                        "Unlocks gun camos, reticle shapes, and hit-marker colors. Zero real money!",
                        color = Color(0xFFBBC9D7),
                        fontSize = 12.sp
                    )
                    daily.lastCrateReward?.let { rew ->
                        Text(
                            "LAST UNLOCK: ${rew.title} (${rew.rarity})",
                            color = StrikeGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onSpinFree,
                            enabled = !daily.freeCrateClaimedToday,
                            colors = ButtonDefaults.buttonColors(containerColor = CoinGold, contentColor = TacticalObsidian),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("spin_free_crate_btn")
                        ) {
                            Text(if (daily.freeCrateClaimedToday) "CLAIMED TODAY" else "FREE DAILY CRATE", fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                        Button(
                            onClick = onSpinAd,
                            colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen, contentColor = TacticalObsidian),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("spin_ad_crate_btn")
                        ) {
                            Text(if (isRewardedAdReady) "WATCH AD CRATE" else "TEST AD CRATE", fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Reticle selector
        item {
            Text("UNLOCKED RETICLES", color = TacticalCyan, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                daily.unlockedReticles.forEach { ret ->
                    val active = ret == daily.equippedReticle
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) TacticalCyan else TacticalSurface)
                            .border(1.2.dp, if (active) Color.White else Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                            .clickable { onEquipReticle(ret) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(ret.uppercase(), color = if (active) TacticalObsidian else Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        // Hit-marker colors
        item {
            Text("UNLOCKED HIT-MARKER COLORS", color = CoinGold, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                daily.unlockedHitColors.forEach { col ->
                    val active = col == daily.equippedHitColor
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) CoinGold else TacticalSurface)
                            .border(1.2.dp, if (active) Color.White else Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                            .clickable { onEquipHitColor(col) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(col.uppercase(), color = if (active) TacticalObsidian else Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulatedTestAdDialog(
    onComplete: () -> Unit,
    onCancel: () -> Unit
) {
    var secondsLeft by remember { mutableIntStateOf(3) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
        onComplete()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE04070B)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TacticalObsidian,
            border = BorderStroke(2.dp, StrikeGreen)
        ) {
            Column(
                modifier = Modifier.padding(26.dp).width(320.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("DEBUG TEST REWARDED AD", color = StrikeGreen, fontWeight = FontWeight.Black, fontSize = 16.sp)
                Text(
                    "Simulated preview ad (Unity Ads live creatives run automatically in release builds).",
                    color = Color(0xFFB8C8D8),
                    fontSize = 12.sp
                )
                Text(
                    text = if (secondsLeft > 0) "Reward unlocks in ${secondsLeft}s..." else "Reward Granted!",
                    color = CoinGold,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp
                )
                Button(
                    onClick = onCancel,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalRed, contentColor = Color.White),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("CANCEL", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
