package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiplayer.CloudUiState
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun LiveEventsOverlay(
    cloud: CloudUiState,
    onSelectEvent: (String) -> Unit,
    onPlayEventMultiplayer: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onClose: () -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xEE081018), Color(0xF50B1622))))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("events_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = CoinGold)
                    Text(
                        text = "LIVE EVENTS",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
                if (cloud.isAdmin) {
                    Button(
                        onClick = onOpenAdminPanel,
                        colors = ButtonDefaults.buttonColors(containerColor = CoinGold),
                        modifier = Modifier.height(48.dp).testTag("events_admin_btn")
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = TacticalObsidian)
                        Text(" ADMIN PANEL", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // Active events list
                Surface(
                    modifier = Modifier.weight(1.1f).fillMaxHeight(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF0E1A24),
                    border = BorderStroke(1.dp, CoinGold.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ACTIVE & SCHEDULED", color = CoinGold, fontWeight = FontWeight.Bold)
                        if (cloud.activeEvents.isEmpty()) {
                            Text(
                                text = "No live events running right now. Check back soon for upcoming drops & tournaments.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(cloud.activeEvents, key = { it.id }) { ev ->
                                    val accent = parseHexColor(ev.bannerColor, TacticalCyan)
                                    val remainingSec = ((ev.endTimeMs - nowMs).coerceAtLeast(0L) / 1000L)
                                    val hrs = remainingSec / 3600L
                                    val mins = (remainingSec % 3600L) / 60L
                                    val secs = remainingSec % 60L
                                    val selected = cloud.selectedEventId == ev.id
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectEvent(ev.id) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) accent.copy(alpha = 0.18f) else Color(0xFF142230),
                                        border = BorderStroke(if (selected) 2.dp else 1.dp, accent.copy(alpha = 0.75f))
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(ev.title, color = TextPrimary, fontWeight = FontWeight.Bold)
                                                Text("${ev.rewardMultiplier}x REWARD", color = CoinGold, style = MaterialTheme.typography.labelSmall)
                                            }
                                            Text(ev.subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("${ev.eventType.label} • Target ${ev.targetScore}", color = accent, style = MaterialTheme.typography.labelSmall)
                                                Text(
                                                    text = String.format("%02d:%02d:%02d left", hrs, mins, secs),
                                                    color = StrikeGreen,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = onPlayEventMultiplayer,
                            colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("events_play_btn")
                        ) {
                            Text("PLAY EVENT IN MULTIPLAYER", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Event leaderboard
                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF0E1A24),
                    border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = CoinGold)
                            Text("EVENT LEADERBOARD", color = TacticalCyan, fontWeight = FontWeight.Bold)
                        }
                        if (cloud.eventLeaderboard.isEmpty()) {
                            Text(
                                text = "Scores appear here as soon as players finish eliminations in an active event room.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(cloud.eventLeaderboard, key = { _, row -> row.uid }) { idx, row ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF152534)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("#${idx + 1}  ${row.displayName}", color = TextPrimary, fontWeight = FontWeight.Bold)
                                            Text("${row.score} pts • ${row.kills}K", color = CoinGold, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    } catch (_: Throwable) {
        fallback
    }
}
