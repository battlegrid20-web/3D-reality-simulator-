package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.firebase.EventLeaderboardEntry
import com.example.model.CoinPack
import com.example.model.EnvironmentMap
import com.example.model.GameCatalog
import com.example.model.GameModal
import com.example.model.GameMode
import com.example.model.GraphicsQuality
import com.example.model.WeaponSpec
import com.example.ui.components.GlossyGreenButton
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalRed
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameUiState

@Composable
fun ModalRouter(
    state: GameUiState,
    achievementValue: (String) -> Int,
    onDismiss: () -> Unit,
    onClaimDaily: () -> Unit,
    onClaimGift: () -> Unit,
    onBuyPack: (CoinPack) -> Unit,
    onClaimAchievement: (String) -> Unit,
    onSelectEnv: (EnvironmentMap) -> Unit,
    onSoundToggle: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onHapticsToggle: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onGraphicsChange: (GraphicsQuality) -> Unit,
    onUpdateCallsign: (String) -> Unit,
    onResetProgress: () -> Unit,
    onLaunchMode: (GameMode) -> Unit,
    onSelectWeapon: (WeaponSpec) -> Unit,
    onGripOffsetXChange: (Float) -> Unit = {},
    onGripOffsetYChange: (Float) -> Unit = {},
    onGripRotationChange: (Float) -> Unit = {},
    onResetGrip: () -> Unit = {},
    onWatchRewardedAd: () -> Unit = {},
    isRewardedAdReady: Boolean = false,
    onUnlockNoAds: () -> Unit = {},
    onGyroToggle: (Boolean) -> Unit = {},
    onGyroSensitivityChange: (Float) -> Unit = {},
    onHudOpacityChange: (Float) -> Unit = {},
    onHudScaleChange: (Float) -> Unit = {},
    onMovementControlsToggle: (Boolean) -> Unit = {},
    eventLeaderboard: List<EventLeaderboardEntry> = emptyList(),
    activeEventTitle: String = "",
    onOpenLiveEvents: () -> Unit = {}
) {
    if (state.activeModal == GameModal.NONE) return

    val title = when (state.activeModal) {
        GameModal.LEADERBOARD -> "LEADERBOARD"
        GameModal.ACHIEVEMENTS -> "ACHIEVEMENTS"
        GameModal.GIFTS -> "DAILY REWARDS & GIFTS"
        GameModal.COIN_STORE -> "FREE COINS & REWARDS"
        GameModal.PROFILE -> "PLAYER PROFILE"
        GameModal.SETTINGS -> "GAME SETTINGS"
        GameModal.PRIVACY -> "PRIVACY & SAFETY"
        GameModal.MORE_GAMES -> "MORE MODES & GAMES"
        GameModal.BACKPACK -> "TACTICAL BACKPACK"
        GameModal.NONE -> ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.86f),
            shape = RoundedCornerShape(22.dp),
            color = TacticalSlate,
            border = BorderStroke(2.dp, Color(0x55FFFFFF))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0C1217))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = StrikeGreen
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("modal_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                // Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    when (state.activeModal) {
                        GameModal.LEADERBOARD -> LeaderboardBody(
                            state = state,
                            eventLeaderboard = eventLeaderboard,
                            activeEventTitle = activeEventTitle,
                            onOpenLiveEvents = onOpenLiveEvents
                        )
                        GameModal.ACHIEVEMENTS -> AchievementsBody(state, achievementValue, onClaimAchievement)
                        GameModal.GIFTS -> GiftsBody(
                            state, onClaimDaily, onClaimGift, onWatchRewardedAd, isRewardedAdReady
                        )
                        GameModal.COIN_STORE -> CoinStoreBody(
                            state, onWatchRewardedAd, isRewardedAdReady, onUnlockNoAds
                        )
                        GameModal.PROFILE -> ProfileBody(state, onUpdateCallsign)
                        GameModal.SETTINGS -> SettingsBody(
                            state, onSoundToggle, onVolumeChange, onHapticsToggle,
                            onSensitivityChange, onGraphicsChange, onSelectEnv, onResetProgress,
                            onGripOffsetXChange, onGripOffsetYChange, onGripRotationChange, onResetGrip,
                            onGyroToggle, onGyroSensitivityChange, onHudOpacityChange, onHudScaleChange, onMovementControlsToggle
                        )
                        GameModal.PRIVACY -> PrivacyBody()
                        GameModal.MORE_GAMES -> MoreGamesBody(onLaunchMode)
                        GameModal.BACKPACK -> BackpackBody(state, onSelectWeapon, onSelectEnv, onDismiss)
                        GameModal.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardBody(
    state: GameUiState,
    eventLeaderboard: List<EventLeaderboardEntry> = emptyList(),
    activeEventTitle: String = "",
    onOpenLiveEvents: () -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = RANGE / GLOBAL, 1 = LIVE EVENTS
    val sortedRows = remember(state.leaderboard) {
        state.leaderboard.sortedByDescending { it.score }
            .mapIndexed { index, row -> row.copy(rank = index + 1) }
    }
    val playerRow = sortedRows.firstOrNull { it.isPlayer }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Tab selector pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("RANGE / GLOBAL", "LIVE EVENTS (${eventLeaderboard.size})").forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) StrikeGreen.copy(alpha = 0.24f) else TacticalSurface,
                    border = BorderStroke(1.5.dp, if (active) StrikeGreen else Color(0x33FFFFFF)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { selectedTab = idx }
                        .testTag(if (idx == 0) "lb_tab_global" else "lb_tab_events")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) StrikeGreen else TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            // Player Best Summary Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF102218),
                border = BorderStroke(1.5.dp, StrikeGreen.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "YOUR BEST • ${state.progress.callsign}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StrikeGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (playerRow != null) "Rank #${playerRow.rank} on local board" else "Play a match to lock your rank",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = "${state.progress.bestScore} PTS",
                        style = MaterialTheme.typography.titleMedium,
                        color = CoinGold,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sortedRows) { row ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (row.isPlayer) StrikeGreen.copy(alpha = 0.2f) else TacticalSurface,
                        border = BorderStroke(1.dp, if (row.isPlayer) StrikeGreen else Color(0x28FFFFFF))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (row.rank) {
                                                1 -> CoinGold
                                                2 -> Color(0xFFC6D0DA)
                                                3 -> Color(0xFFCD7F32)
                                                else -> Color(0xFF28343E)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "#${row.rank}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (row.rank <= 3) TacticalObsidian else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column {
                                    Text(
                                        text = row.callsign + if (row.isPlayer) " (YOU)" else "",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(row.weaponName, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                            Text(
                                text = "${row.score} PTS",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (row.rank == 1) CoinGold else StrikeGreen
                            )
                        }
                    }
                }
            }
        } else {
            // LIVE EVENTS cloud rankings
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF14212E),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeEventTitle.isNotBlank()) activeEventTitle else "LIVE EVENTS",
                            style = MaterialTheme.typography.titleMedium,
                            color = TacticalCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (activeEventTitle.isNotBlank())
                                "Live event rankings synced from cloud"
                            else
                                "No active event right now — check Live Events",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Button(
                        onClick = onOpenLiveEvents,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TacticalCyan,
                            contentColor = TacticalObsidian
                        ),
                        modifier = Modifier.testTag("lb_open_events_btn")
                    ) {
                        Text("OPEN", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (eventLeaderboard.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No cloud event scores yet. Join a Live Event match to claim #1!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(eventLeaderboard, key = { _, row -> row.uid }) { idx, row ->
                        val rank = idx + 1
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (rank == 1) Color(0xFF28200D) else TacticalSurface,
                            border = BorderStroke(1.dp, if (rank <= 3) CoinGold.copy(alpha = 0.7f) else Color(0x28FFFFFF))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(if (rank <= 3) CoinGold else Color(0xFF28343E)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "#$rank",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (rank <= 3) TacticalObsidian else Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column {
                                        Text(row.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            text = if (row.weaponName.isNotBlank()) row.weaponName else "${row.kills} eliminations",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = "${row.score} PTS • ${row.kills}K",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (rank == 1) CoinGold else TacticalCyan
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementsBody(
    state: GameUiState,
    progressValue: (String) -> Int,
    onClaim: (String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(GameCatalog.achievements) { ach ->
            val current = progressValue(ach.id).coerceAtMost(ach.target)
            val claimed = state.claimedAchievements.contains(ach.id)
            val ready = current >= ach.target && !claimed
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TacticalSurface,
                border = BorderStroke(1.dp, if (ready) CoinGold else Color(0x28FFFFFF))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (claimed) Icons.Filled.CheckCircle else Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = if (claimed) StrikeGreen else CoinGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(ach.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(ach.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("$current / ${ach.target}", style = MaterialTheme.typography.labelSmall, color = TacticalCyan)
                        }
                    }
                    Button(
                        onClick = { onClaim(ach.id) },
                        enabled = ready,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoinGold,
                            contentColor = TacticalObsidian
                        )
                    ) {
                        Text(
                            text = if (claimed) "CLAIMED" else "+${ach.rewardCoins}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GiftsBody(
    state: GameUiState,
    onClaimDaily: () -> Unit,
    onClaimGift: () -> Unit,
    onWatchRewardedAd: () -> Unit = {},
    isRewardedAdReady: Boolean = false
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Watch Rewarded Video Ad (+100 Coins)
        RewardedAdCard(
            isReady = isRewardedAdReady,
            onWatchClick = onWatchRewardedAd
        )

        // Mystery Gift Box
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1E2933),
            border = BorderStroke(1.5.dp, CoinGold)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = CoinGold, modifier = Modifier.size(38.dp))
                    Column {
                        Text("MYSTERY GIFT CRATE", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = if (state.giftCooldownRemainingSec == 0) "Ready to open • 45–120 free coins!" else "Next crate in ${state.giftCooldownRemainingSec}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                GlossyGreenButton(
                    text = if (state.giftCooldownRemainingSec == 0) "OPEN GIFT" else "WAIT",
                    height = 46.dp,
                    onClick = onClaimGift,
                    testTag = "open_gift_btn"
                )
            }
        }

        // 7-day Daily Reward Streak
        Text("7-DAY DAILY STREAK", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GameCatalog.dailyRewards) { day ->
                val activeDay = ((state.progress.dailyStreak - 1) % 7) + 1
                val isToday = day.day == activeDay
                Surface(
                    modifier = Modifier.width(92.dp).height(88.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isToday) StrikeGreen.copy(alpha = 0.25f) else TacticalSurface,
                    border = BorderStroke(if (isToday) 2.dp else 1.dp, if (isToday) StrikeGreen else Color(0x33FFFFFF))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Text(day.label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = CoinGold, modifier = Modifier.size(22.dp))
                        Text("+${day.coins}", style = MaterialTheme.typography.labelLarge, color = CoinGold)
                    }
                }
            }
        }
        GlossyGreenButton(
            text = if (state.canClaimDaily) "CLAIM DAILY REWARD" else "DAILY CLAIMED TODAY",
            height = 48.dp,
            onClick = onClaimDaily,
            modifier = Modifier.fillMaxWidth(),
            testTag = "claim_daily_btn"
        )
    }
}

@Composable
private fun CoinStoreBody(
    state: GameUiState,
    onWatchRewardedAd: () -> Unit = {},
    isRewardedAdReady: Boolean = false,
    onUnlockNoAds: () -> Unit = {}
) {
    val noAdsCost = GameCatalog.NO_ADS_COIN_COST
    val canUnlockNoAds = !state.progress.noAds && state.progress.coins >= noAdsCost

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            RewardedAdCard(
                isReady = isRewardedAdReady,
                onWatchClick = onWatchRewardedAd
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TacticalSurface,
                border = BorderStroke(1.dp, Color(0x33FFFFFF))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MonetizationOn,
                        contentDescription = null,
                        tint = CoinGold,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = "VIRTUAL COINS ONLY",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "No real money, cards, UPI, or payment gateways. Earn coins from missions, daily login rewards, and optional rewarded ads.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TacticalSurface,
                border = BorderStroke(1.5.dp, if (state.progress.noAds) StrikeGreen else CoinGold)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AD-FREE PASS (COINS ONLY)",
                            style = MaterialTheme.typography.titleMedium,
                            color = CoinGold
                        )
                        Text(
                            text = if (state.progress.noAds) {
                                "Active • Banners & interstitials disabled"
                            } else {
                                "Removes banners & interstitials using virtual coins only"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onUnlockNoAds,
                        enabled = canUnlockNoAds,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StrikeGreen,
                            contentColor = TacticalObsidian
                        ),
                        modifier = Modifier.testTag("unlock_no_ads_coins_btn")
                    ) {
                        Text(
                            text = if (state.progress.noAds) "ACTIVE" else "$noAdsCost COINS",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardedAdCard(
    isReady: Boolean,
    onWatchClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF17261C),
        border = BorderStroke(1.5.dp, if (isReady) StrikeGreen else Color(0x554CE07A))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(StrikeGreen.copy(alpha = 0.22f))
                        .border(1.5.dp, StrikeGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Watch optional rewarded video ad",
                        tint = StrikeGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "FREE +100 VIRTUAL COINS",
                        style = MaterialTheme.typography.titleMedium,
                        color = CoinGold
                    )
                    Text(
                        text = if (isReady) "Watch optional Unity video ad" else "Loading Unity video ad...",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            GlossyGreenButton(
                text = "WATCH AD",
                height = 48.dp,
                onClick = onWatchClick,
                testTag = "watch_rewarded_ad_btn"
            )
        }
    }
}

@Composable
private fun ProfileBody(state: GameUiState, onUpdateCallsign: (String) -> Unit) {
    var draftName by remember(state.progress.callsign) { mutableStateOf(state.progress.callsign) }
    val acc = if (state.progress.totalShots > 0) {
        (state.progress.totalHits * 100f / state.progress.totalShots).toInt()
    } else 0
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(StrikeGreen.copy(alpha = 0.2f)).border(2.dp, StrikeGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = StrikeGreen, modifier = Modifier.size(32.dp))
                }
                Column {
                    Text(state.progress.callsign, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("Favorite: ${state.equippedWeapon.name}", style = MaterialTheme.typography.bodySmall, color = CoinGold)
                }
            }
            OutlinedTextField(
                value = draftName,
                onValueChange = { draftName = it.take(16) },
                label = { Text("Callsign") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            GlossyGreenButton(
                text = "SAVE CALLSIGN",
                height = 46.dp,
                onClick = { onUpdateCallsign(draftName) }
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProfileStatCard("TOTAL SHOTS", "${state.progress.totalShots}")
            ProfileStatCard("TARGETS HIT", "${state.progress.totalHits} ($acc% ACC)")
            ProfileStatCard("BEST SCORE", "${state.progress.bestScore} PTS")
            ProfileStatCard("WEAPONS / SKINS", "${state.unlockedWeapons.size}/10 • ${state.unlockedSkins.size}/10")
        }
    }
}

@Composable
private fun ProfileStatCard(label: String, value: String) {
    Surface(shape = RoundedCornerShape(12.dp), color = TacticalSurface, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.labelLarge, color = StrikeGreen)
        }
    }
}

@Composable
private fun SettingsBody(
    state: GameUiState,
    onSoundToggle: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onHapticsToggle: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onGraphicsChange: (GraphicsQuality) -> Unit,
    onSelectEnv: (EnvironmentMap) -> Unit,
    onResetProgress: () -> Unit,
    onGripOffsetXChange: (Float) -> Unit,
    onGripOffsetYChange: (Float) -> Unit,
    onGripRotationChange: (Float) -> Unit,
    onResetGrip: () -> Unit,
    onGyroToggle: (Boolean) -> Unit,
    onGyroSensitivityChange: (Float) -> Unit,
    onHudOpacityChange: (Float) -> Unit,
    onHudScaleChange: (Float) -> Unit,
    onMovementControlsToggle: (Boolean) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("SOUND FX", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Switch(
                    checked = state.progress.soundEnabled,
                    onCheckedChange = onSoundToggle,
                    colors = SwitchDefaults.colors(checkedTrackColor = StrikeGreen)
                )
            }
        }
        item {
            Text("VOLUME: ${(state.progress.soundVolume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Slider(
                value = state.progress.soundVolume,
                onValueChange = onVolumeChange,
                colors = SliderDefaults.colors(thumbColor = StrikeGreen, activeTrackColor = StrikeGreen)
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("RECOIL HAPTICS", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Switch(
                    checked = state.progress.hapticsEnabled,
                    onCheckedChange = onHapticsToggle,
                    colors = SwitchDefaults.colors(checkedTrackColor = StrikeGreen)
                )
            }
        }
        item {
            Text("TOUCH AIM SENSITIVITY: ${"%.1f".format(state.progress.sensitivity)}x", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Slider(
                value = state.progress.sensitivity,
                onValueChange = onSensitivityChange,
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(thumbColor = TacticalCyan, activeTrackColor = TacticalCyan)
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("GYROSCOPE AIM", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Optional phone-tilt aiming", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = state.gyroEnabled,
                    onCheckedChange = onGyroToggle,
                    colors = SwitchDefaults.colors(checkedTrackColor = CoinGold),
                    modifier = Modifier.testTag("settings_gyro_switch")
                )
            }
            if (state.gyroEnabled) {
                Text("GYRO SENSITIVITY: ${"%.1f".format(state.gyroSensitivity)}x", style = MaterialTheme.typography.labelSmall, color = CoinGold)
                Slider(
                    value = state.gyroSensitivity,
                    onValueChange = onGyroSensitivityChange,
                    valueRange = 0.2f..2.5f,
                    colors = SliderDefaults.colors(thumbColor = CoinGold, activeTrackColor = CoinGold)
                )
            }
        }
        item {
            Text("HUD OPACITY: ${(state.hudOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Slider(
                value = state.hudOpacity,
                onValueChange = onHudOpacityChange,
                valueRange = 0.35f..1.0f,
                colors = SliderDefaults.colors(thumbColor = TacticalCyan, activeTrackColor = TacticalCyan)
            )
            Text("HUD BUTTON SCALE: ${(state.hudScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Slider(
                value = state.hudScale,
                onValueChange = onHudScaleChange,
                valueRange = 0.85f..1.20f,
                colors = SliderDefaults.colors(thumbColor = TacticalCyan, activeTrackColor = TacticalCyan)
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("GRIP ALIGNMENT (OFFSET X/Y & TILT)", style = MaterialTheme.typography.labelSmall, color = CoinGold)
                Text(
                    text = "RESET",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalCyan,
                    modifier = Modifier.clickable(onClick = onResetGrip).padding(6.dp)
                )
            }
            Text("X: ${state.gripOffsetX.toInt()}dp   Y: ${state.gripOffsetY.toInt()}dp   TILT: ${state.gripRotationDeg.toInt()}°", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Slider(
                value = state.gripOffsetX,
                onValueChange = onGripOffsetXChange,
                valueRange = -40f..40f,
                colors = SliderDefaults.colors(thumbColor = CoinGold, activeTrackColor = CoinGold)
            )
            Slider(
                value = state.gripOffsetY,
                onValueChange = onGripOffsetYChange,
                valueRange = -40f..40f,
                colors = SliderDefaults.colors(thumbColor = CoinGold, activeTrackColor = CoinGold)
            )
            Slider(
                value = state.gripRotationDeg,
                onValueChange = onGripRotationChange,
                valueRange = -25f..25f,
                colors = SliderDefaults.colors(thumbColor = CoinGold, activeTrackColor = CoinGold)
            )
        }
        item {
            Text("GRAPHICS QUALITY", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GraphicsQuality.entries.forEach { q ->
                    val sel = state.graphicsQuality == q
                    Surface(
                        modifier = Modifier.clickable { onGraphicsChange(q) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) StrikeGreen else TacticalSurface,
                        border = BorderStroke(1.dp, if (sel) Color.White else Color(0x44FFFFFF))
                    ) {
                        Text(
                            text = q.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sel) TacticalObsidian else TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
        item {
            Text("3D ENVIRONMENT", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EnvironmentMap.entries) { env ->
                    val sel = state.selectedEnv == env
                    Surface(
                        modifier = Modifier.clickable { onSelectEnv(env) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) TacticalCyan.copy(alpha = 0.25f) else TacticalSurface,
                        border = BorderStroke(1.5.dp, if (sel) TacticalCyan else Color(0x33FFFFFF))
                    ) {
                        Text(
                            text = env.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onResetProgress,
                colors = ButtonDefaults.buttonColors(containerColor = TacticalRed, contentColor = Color.White)
            ) {
                Text("RESET PROGRESS (396 COINS)", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private const val PRIVACY_POLICY_URL =
    "https://privacy-policy-apps-game33.blogspot.com/2026/12/privacy-policy-live-camera-tactical.html"

@Composable
private fun PrivacyBody() {
    val context = LocalContext.current
    var linkError by remember { mutableStateOf<String?>(null) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TacticalSurface,
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Official Privacy Policy",
                        style = MaterialTheme.typography.titleMedium,
                        color = TacticalCyan
                    )
                    Text(
                        PRIVACY_POLICY_URL,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                                linkError = null
                            }.onFailure {
                                linkError = "No browser app found to open link."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StrikeGreen,
                            contentColor = Color(0xFF0A140A)
                        ),
                        modifier = Modifier.testTag("open_privacy_policy_url_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = "Open Privacy Policy",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("OPEN PRIVACY POLICY", style = MaterialTheme.typography.labelLarge)
                    }
                    if (linkError != null) {
                        Text(linkError!!, style = MaterialTheme.typography.bodySmall, color = TacticalRed)
                    }
                }
            }
        }
        item {
            Text("Safe Virtual Simulation", style = MaterialTheme.typography.titleMedium, color = StrikeGreen)
            Text(
                "StrikeCam 3D is a safe digital entertainment simulator only. All firearms, attachments, ballistics, grenades, and AR effects are purely virtual simulations with no connection to real weapons.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
        item {
            Text("Camera & AR Privacy", style = MaterialTheme.typography.titleMedium, color = TacticalCyan)
            Text(
                "Camera access is used strictly on-device for the live background preview in Camera Mode and AR Mode. No photos, videos, or camera frames are ever recorded, stored, or uploaded to any server.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
        item {
            Text("Accounts, Unique PLR-XXXXXX ID & Cloud Sync", style = MaterialTheme.typography.titleMedium, color = CoinGold)
            Text(
                "Both Google Sign-In and Guest players receive an identical online account experience with a unique player ID (PLR-XXXXXX). Profiles, virtual coins, unlocks, friends, multiplayer rooms, live events, and leaderboard rankings sync securely through encrypted cloud servers. Guests may optionally link Google later to keep their progress. Players can sign out or request data deletion anytime via the Privacy Policy page.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
        item {
            Text("Kid- & Family-Safe Communication", style = MaterialTheme.typography.titleMedium, color = TacticalCyan)
            Text(
                "Multiplayer matches support preset quick-chat tactical emotes only. Free-text public chat is disabled to keep rooms safe and friendly for players of all ages.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
        item {
            Text("100% Free-to-Play • Zero Real-Money & Ads Policy", style = MaterialTheme.typography.titleMedium, color = StrikeGreen)
            Text(
                "StrikeCam 3D uses virtual coins only — there are no in-app purchases, payment gateways, UPI, cards, or real-money cash-outs. Temporary Ad-Free Passes are earned through in-game milestones and optional rewarded videos. Unity Ads appear only on menus, shop, game over, and voluntary rewarded prompts — never during active shooting or aiming.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun MoreGamesBody(onLaunchMode: (GameMode) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(GameMode.entries) { mode ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TacticalSurface,
                border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                modifier = Modifier.fillMaxWidth().clickable { onLaunchMode(mode) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("+${mode.coinBonus} bonus", style = MaterialTheme.typography.labelSmall, color = CoinGold)
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = StrikeGreen, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BackpackBody(
    state: GameUiState,
    onSelectWeapon: (WeaponSpec) -> Unit,
    onSelectEnv: (EnvironmentMap) -> Unit,
    onClose: () -> Unit
) {
    val owned = GameCatalog.weapons.filter { state.unlockedWeapons.contains(it.id) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("OWNED WEAPONS (${owned.size})", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(owned) { w ->
                val active = state.progress.equippedWeaponId == w.id
                Surface(
                    modifier = Modifier.width(150.dp).height(76.dp).clickable {
                        onSelectWeapon(w)
                        onClose()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) StrikeGreen.copy(alpha = 0.2f) else TacticalSurface,
                    border = BorderStroke(if (active) 2.dp else 1.dp, if (active) StrikeGreen else Color(0x33FFFFFF))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(w.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
                        Text("${w.category.label} • MAG ${w.magSize}", style = MaterialTheme.typography.labelSmall, color = if (active) StrikeGreen else TextSecondary)
                    }
                }
            }
        }
        Text("SWITCH 3D ENVIRONMENT", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EnvironmentMap.entries) { env ->
                val active = state.selectedEnv == env
                Surface(
                    modifier = Modifier.clickable {
                        onSelectEnv(env)
                        onClose()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) TacticalCyan.copy(alpha = 0.22f) else TacticalSurface,
                    border = BorderStroke(1.5.dp, if (active) TacticalCyan else Color(0x33FFFFFF))
                ) {
                    Text(
                        text = env.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}
