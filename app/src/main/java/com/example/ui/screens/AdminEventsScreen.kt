package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.firebase.LiveEventModel
import com.example.firebase.LiveEventType
import com.example.multiplayer.CloudUiState
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * In-app Admin Events Panel strictly gated to verified admin UID or verified admin email.
 * Also enforced server-side by firestore.rules isAdmin().
 */
@Composable
fun AdminEventsOverlay(
    cloud: CloudUiState,
    onSaveEvent: (LiveEventModel, Boolean) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onResetLeaderboard: (String) -> Unit,
    onRefreshRooms: () -> Unit,
    onCloseRoom: (String) -> Unit,
    onClose: () -> Unit
) {
    var title by remember { mutableStateOf("AR Showdown Cup") }
    var subtitle by remember { mutableStateOf("2x coins on AR headshots this weekend!") }
    var eventType by remember { mutableStateOf(LiveEventType.AR_SHOWDOWN) }
    var multiplierText by remember { mutableStateOf("2.0") }
    var targetScoreText by remember { mutableStateOf("500") }
    var bannerHex by remember { mutableStateOf("#2FD4F4") }
    var activeNow by remember { mutableStateOf(true) }
    var durationHoursText by remember { mutableStateOf("24") }

    if (!cloud.isAdmin) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF6070F16))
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
                    IconButton(onClick = onClose, modifier = Modifier.testTag("admin_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = CoinGold)
                    Text(
                        "ADMIN EVENTS CONTROL",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = CoinGold
                    )
                }
                IconButton(onClick = onRefreshRooms, modifier = Modifier.testTag("admin_refresh_rooms_btn")) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh rooms", tint = TacticalCyan)
                }
            }

            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Create Event Form
                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F1B26),
                    border = BorderStroke(1.dp, CoinGold.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("PUBLISH / UPDATE EVENT", color = CoinGold, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(80) },
                            label = { Text("Event Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = subtitle,
                            onValueChange = { subtitle = it.take(160) },
                            label = { Text("Subtitle / Bonus Rule") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LiveEventType.entries.take(2).forEach { t ->
                                FilterChip(
                                    selected = eventType == t,
                                    onClick = { eventType = t },
                                    label = { Text(t.label, maxLines = 1) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LiveEventType.entries.drop(2).forEach { t ->
                                FilterChip(
                                    selected = eventType == t,
                                    onClick = { eventType = t },
                                    label = { Text(t.label, maxLines = 1) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = multiplierText,
                                onValueChange = { multiplierText = it.take(5) },
                                label = { Text("Mult x") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = targetScoreText,
                                onValueChange = { targetScoreText = it.filter(Char::isDigit).take(6) },
                                label = { Text("Target") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = durationHoursText,
                                onValueChange = { durationHoursText = it.filter(Char::isDigit).take(3) },
                                label = { Text("Hours") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = bannerHex,
                            onValueChange = { bannerHex = it.take(9) },
                            label = { Text("Banner Hex (#2FD4F4)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Active Immediately", color = TextPrimary)
                            Switch(checked = activeNow, onCheckedChange = { activeNow = it })
                        }
                        Button(
                            onClick = {
                                val now = System.currentTimeMillis()
                                val hrs = durationHoursText.toLongOrNull()?.coerceIn(1L, 720L) ?: 24L
                                onSaveEvent(
                                    LiveEventModel(
                                        title = title,
                                        subtitle = subtitle,
                                        active = activeNow,
                                        startTimeMs = now,
                                        endTimeMs = now + hrs * 3_600_000L,
                                        eventType = eventType,
                                        rewardMultiplier = multiplierText.toFloatOrNull()?.coerceIn(1f, 10f) ?: 2f,
                                        bannerColor = bannerHex,
                                        targetScore = targetScoreText.toIntOrNull()?.coerceIn(10, 1_000_000) ?: 500
                                    ),
                                    activeNow
                                )
                            },
                            enabled = !cloud.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_publish_btn")
                        ) {
                            Text("PUBLISH LIVE EVENT", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Events & Active Rooms List
                Column(modifier = Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0F1B26),
                        border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("EVENTS (${cloud.adminEvents.size})", color = TacticalCyan, fontWeight = FontWeight.Bold)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(cloud.adminEvents, key = { it.id }) { ev ->
                                    Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF162533)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ev.title, color = TextPrimary, fontWeight = FontWeight.Bold)
                                                Text("${ev.eventType.label} • ${ev.rewardMultiplier}x", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                            }
                                            Switch(
                                                checked = ev.active,
                                                onCheckedChange = { onToggleActive(ev.id, it) }
                                            )
                                            IconButton(onClick = { onResetLeaderboard(ev.id) }) {
                                                Icon(Icons.Filled.Refresh, contentDescription = "Reset leaderboard", tint = CoinGold)
                                            }
                                            IconButton(onClick = { onDeleteEvent(ev.id) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete event", tint = Color(0xFFFF6B6B))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(0.75f).fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0F1B26),
                        border = BorderStroke(1.dp, StrikeGreen.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("ACTIVE ROOMS (${cloud.adminRooms.size})", color = StrikeGreen, fontWeight = FontWeight.Bold)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(cloud.adminRooms, key = { it.code }) { r ->
                                    Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF162533)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${r.code} • ${r.mode} • ${r.playerCount}/${r.maxPlayers} • ${r.status}", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                                            IconButton(onClick = { onCloseRoom(r.code) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Close room", tint = Color(0xFFFF6B6B))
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
}
