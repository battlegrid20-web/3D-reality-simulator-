package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.progression.BotArenaEngine
import com.example.progression.KillstreakManager
import com.example.progression.KillstreakState
import com.example.progression.PracticeBot
import com.example.progression.QuickChatEmote
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalRed
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Full-screen Practice Arena & Bot Sparring Mode for testing Gyro sensitivity,
 * weapon damage, head/torso/limb hitboxes, grenades, killstreaks, quick-chat,
 * and end-of-round MVP Summary card.
 */
@Composable
fun BotArenaOverlay(
    weaponName: String,
    baseDamage: Int,
    onBotEliminated: (headshot: Boolean) -> Unit,
    onGrenadeThrown: () -> Unit,
    onClose: () -> Unit
) {
    var bots by remember { mutableStateOf(BotArenaEngine.spawnInitialBots()) }
    var streaks by remember { mutableStateOf(KillstreakState()) }
    var timeSec by remember { mutableFloatStateOf(0f) }
    var hitMarkerAlpha by remember { mutableFloatStateOf(0f) }
    var lastHitHeadshot by remember { mutableStateOf(false) }
    var lastPopupText by remember { mutableStateOf<String?>(null) }
    var popupX by remember { mutableFloatStateOf(0.5f) }
    var popupY by remember { mutableFloatStateOf(0.45f) }
    var popupAlpha by remember { mutableFloatStateOf(0f) }
    var grenadesLeft by remember { mutableIntStateOf(3) }
    var activeEmote by remember { mutableStateOf<String?>(null) }
    var showMvp by remember { mutableStateOf(false) }
    val density = LocalDensity.current

    LaunchedEffect(showMvp) {
        if (showMvp) return@LaunchedEffect
        while (true) {
            delay(20L)
            val dt = 0.02f
            timeSec += dt
            bots = BotArenaEngine.stepBots(bots, timeSec, dt)
            streaks = KillstreakManager.tick(streaks, dt)
            hitMarkerAlpha = (hitMarkerAlpha - dt * 4f).coerceAtLeast(0f)
            popupAlpha = (popupAlpha - dt * 1.4f).coerceAtLeast(0f)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A141E))
    ) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }

        // Tap anywhere on the range to fire a raycast shot at bots
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(baseDamage) {
                    detectTapGestures { offset ->
                        if (showMvp) return@detectTapGestures
                        val nx = (offset.x / wPx).coerceIn(0f, 1f)
                        val ny = (offset.y / hPx).coerceIn(0f, 1f)
                        streaks = KillstreakManager.recordShot(streaks)
                        val (nextBots, result) = BotArenaEngine.evaluateShot(bots, nx, ny, baseDamage)
                        bots = nextBots
                        if (result != null) {
                            streaks = KillstreakManager.recordHit(streaks, result.headshot)
                            hitMarkerAlpha = 1f
                            lastHitHeadshot = result.headshot
                            lastPopupText = if (result.headshot) "-${result.damage} CRIT" else "-${result.damage}"
                            popupX = result.screenX
                            popupY = result.screenY - 0.08f
                            popupAlpha = 1f
                            if (result.eliminated) {
                                streaks = KillstreakManager.recordElimination(streaks)
                                onBotEliminated(result.headshot)
                            }
                        }
                    }
                }
        ) {
            // Range floor grid
            Canvas(modifier = Modifier.fillMaxSize()) {
                val horizonY = size.height * 0.42f
                drawLine(Color(0x332FD4F4), Offset(0f, horizonY), Offset(size.width, horizonY), strokeWidth = 2f)
                for (i in 1..6) {
                    val y = horizonY + (size.height - horizonY) * (i / 6f)
                    drawLine(Color(0x22FFFFFF), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }
                for (i in 0..8) {
                    val x = size.width * (i / 8f)
                    drawLine(Color(0x18FFFFFF), Offset(size.width * 0.5f, horizonY), Offset(x, size.height), strokeWidth = 1f)
                }

                // Hit-marker feedback
                if (hitMarkerAlpha > 0.05f) {
                    val cx = popupX * size.width
                    val cy = (popupY + 0.08f) * size.height
                    val col = (if (lastHitHeadshot) CoinGold else Color.White).copy(alpha = hitMarkerAlpha)
                    drawCircle(col, radius = 16f, center = Offset(cx, cy), style = Stroke(width = 3f))
                }
            }

            // Strafing Bots with head / torso / limb hitboxes & Recon Pulse highlight
            bots.forEach { bot ->
                if (!bot.alive) return@forEach
                BotTargetRig(
                    bot = bot,
                    xPx = (bot.normX * wPx).roundToInt(),
                    yPx = (bot.normY * hPx).roundToInt(),
                    reconHighlight = streaks.isReconActive
                )
            }

            // Floating damage popup
            if (popupAlpha > 0.05f && lastPopupText != null) {
                Text(
                    text = lastPopupText.orEmpty(),
                    color = (if (lastHitHeadshot) CoinGold else Color.White).copy(alpha = popupAlpha),
                    fontWeight = FontWeight.Black,
                    fontSize = if (lastHitHeadshot) 22.sp else 17.sp,
                    modifier = Modifier.offset {
                        IntOffset((popupX * wPx).roundToInt() - 28, (popupY * hPx).roundToInt() - 24)
                    }
                )
            }
        }

        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xCC0D1824),
                border = BorderStroke(1.2.dp, TacticalCyan)
            ) {
                Text(
                    text = "BOT ARENA • $weaponName • TAP BOTS TO FIRE",
                    color = TacticalCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xCC0E1C16),
                    border = BorderStroke(1.2.dp, StrikeGreen)
                ) {
                    Text(
                        text = "ELIMS ${streaks.totalElims} • ACC ${streaks.accuracyPct}% • STREAK ${streaks.currentStreak}",
                        color = StrikeGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
                Button(
                    onClick = { showMvp = true },
                    colors = ButtonDefaults.buttonColors(containerColor = CoinGold, contentColor = TacticalObsidian),
                    modifier = Modifier.height(48.dp).testTag("bot_arena_mvp_btn")
                ) {
                    Text("END & MVP", fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("bot_arena_close_btn")) {
                    Icon(Icons.Filled.Close, contentDescription = "Exit Bot Arena", tint = Color.White)
                }
            }
        }

        // Killstreak perk unlock banner
        streaks.lastUnlockedBanner?.let { msg ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xEB102216),
                border = BorderStroke(2.dp, CoinGold),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp)
            ) {
                Text(msg, color = CoinGold, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
            }
        }

        // Quick-chat emote toast
        activeEmote?.let { txt ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xE00B1B28),
                border = BorderStroke(1.5.dp, TacticalCyan),
                modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 64.dp)
            ) {
                Text("YOU: $txt", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }

        // Bottom controls: Grenade splash throw + Kid-safe Quick-Chat wheel
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (grenadesLeft > 0 || streaks.clusterGrenadeReady) {
                        if (streaks.clusterGrenadeReady) {
                            streaks = KillstreakManager.consumeClusterGrenade(streaks)
                        } else {
                            grenadesLeft--
                        }
                        val (next, elims) = BotArenaEngine.applyGrenadeSplash(bots, 0.52f, 0.48f)
                        bots = next
                        repeat(elims) {
                            streaks = KillstreakManager.recordElimination(streaks)
                            onBotEliminated(false)
                        }
                        onGrenadeThrown()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (streaks.clusterGrenadeReady) CoinGold else StrikeGreen,
                    contentColor = TacticalObsidian
                ),
                modifier = Modifier.height(48.dp).testTag("bot_arena_grenade_btn")
            ) {
                Text(
                    if (streaks.clusterGrenadeReady) "CLUSTER FRAG!" else "THROW FRAG (×$grenadesLeft)",
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickChatEmote.entries.forEach { emote ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xCC111E2A),
                        border = BorderStroke(1.dp, TacticalCyan),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { activeEmote = emote.text }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(emote.text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // MVP Summary Card
        if (showMvp) {
            MatchMvpSummaryDialog(
                accuracyPct = streaks.accuracyPct,
                headshots = streaks.totalHeadshots,
                longestStreak = streaks.longestStreak,
                eliminations = streaks.totalElims,
                onRematch = {
                    bots = BotArenaEngine.spawnInitialBots()
                    streaks = KillstreakManager.resetForNewMatch()
                    grenadesLeft = 3
                    showMvp = false
                },
                onClose = onClose
            )
        }
    }
}

@Composable
private fun BotTargetRig(
    bot: PracticeBot,
    xPx: Int,
    yPx: Int,
    reconHighlight: Boolean
) {
    val hpFrac = (bot.hp.toFloat() / bot.archetype.maxHp).coerceIn(0f, 1f)
    val outlineColor = when {
        reconHighlight -> CoinGold
        bot.hitFlash > 0.2f -> Color.White
        else -> TacticalRed
    }
    Column(
        modifier = Modifier
            .offset { IntOffset(xPx - 44, yPx - 86) }
            .width(88.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("${bot.name} ${bot.hp}", color = outlineColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Box(
            modifier = Modifier
                .width(56.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xCC0D131A))
        ) {
            Box(
                modifier = Modifier
                    .width((56f * hpFrac).dp)
                    .padding(vertical = 3.dp)
                    .background(if (hpFrac > 0.4f) StrikeGreen else TacticalRed)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(outlineColor.copy(alpha = if (reconHighlight) 0.55f else 0.30f))
                .border(2.dp, outlineColor, CircleShape)
        )
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .width(40.dp)
                .height(42.dp)
                .background(outlineColor.copy(alpha = if (reconHighlight) 0.45f else 0.24f), RoundedCornerShape(6.dp))
                .border(2.dp, outlineColor, RoundedCornerShape(6.dp))
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
            Box(Modifier.width(14.dp).height(30.dp).border(1.4.dp, outlineColor, RoundedCornerShape(4.dp)))
            Box(Modifier.width(14.dp).height(30.dp).border(1.4.dp, outlineColor, RoundedCornerShape(4.dp)))
        }
    }
}

@Composable
fun MatchMvpSummaryDialog(
    accuracyPct: Int,
    headshots: Int,
    longestStreak: Int,
    eliminations: Int,
    coinsEarned: Int = 0,
    winnerTitle: String? = null,
    onRematch: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050A10))
            .testTag("mvp_summary_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = TacticalObsidian,
            border = BorderStroke(2.dp, CoinGold)
        ) {
            Column(
                modifier = Modifier.padding(22.dp).width(380.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = winnerTitle ?: "MATCH MVP SUMMARY",
                    color = CoinGold,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    MvpStatChip("KILLS", "$eliminations", StrikeGreen)
                    MvpStatChip("ACCURACY", "$accuracyPct%", TacticalCyan)
                    MvpStatChip("HEADSHOTS", "$headshots", CoinGold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    MvpStatChip("BEST STREAK", "$longestStreak", TacticalCyan)
                    MvpStatChip("COINS", "+$coinsEarned", CoinGold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onRematch,
                        colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen, contentColor = TacticalObsidian),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("mvp_rematch_btn")
                    ) {
                        Text("REMATCH", fontWeight = FontWeight.Black)
                    }
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF283442), contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("mvp_done_btn")
                    ) {
                        Text("DONE", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MvpStatChip(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF131D27),
        border = BorderStroke(1.2.dp, color)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = color, fontWeight = FontWeight.Black, fontSize = 18.sp)
            Text(label, color = Color(0xFF9EB0C2), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}
