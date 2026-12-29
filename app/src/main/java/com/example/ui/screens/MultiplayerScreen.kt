package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.firebase.AuthUiState
import com.example.model.GameCatalog
import com.example.multiplayer.CloudUiState
import com.example.multiplayer.MultiplayerMode
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MultiplayerLobbyOverlay(
    cloud: CloudUiState,
    equippedWeaponId: String,
    equippedSkinId: String,
    onCreateRoom: (MultiplayerMode) -> Unit,
    onJoinRoom: (String) -> Unit,
    onToggleReady: () -> Unit,
    onStartMatch: (Boolean) -> Unit,
    onLeaveRoom: () -> Unit,
    onEnterArCombat: () -> Unit,
    onEnterArenaCombat: () -> Unit,
    onOpenAuth: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var joinCode by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(MultiplayerMode.AR_COMBAT) }
    val currentUser = (cloud.authState as? AuthUiState.SignedIn)?.user
    val room = cloud.activeRoom
    val isHost = room != null && currentUser != null && room.hostUid == currentUser.uid

    fun copyRoomCode(code: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Room Code", code))
        Toast.makeText(context, "Room code $code copied!", Toast.LENGTH_SHORT).show()
    }

    fun shareRoomCode(code: String) {
        val message = buildString {
            append("Join my StrikeCam 3D Multiplayer Match!\n")
            append("Room Code: ").append(code).append("\n")
            append("Open StrikeCam 3D -> MULTIPLAYER -> Enter Code to join!")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "StrikeCam 3D Room Code: $code")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Room Code"))
        }.onFailure {
            copyRoomCode(code)
        }
    }

    fun pasteCodeFromClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        val extracted = Regex("[A-Za-z0-9]{6}").find(raw.uppercase())?.value
            ?: raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
        if (extracted.isNotBlank()) {
            joinCode = extracted
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xEE071018), Color(0xF50B1620)))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("mp_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = StrikeGreen)
                    Text(
                        text = "MULTIPLAYER • CREATE & SHARE CODE",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF13222E),
                    border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = cloud.transportLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (currentUser == null) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(18.dp),
                    color = TacticalObsidian,
                    border = BorderStroke(1.5.dp, CoinGold.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Choose Google or Guest to generate & join multiplayer rooms",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onOpenAuth,
                            colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen),
                            modifier = Modifier.height(48.dp).testTag("mp_signin_btn")
                        ) {
                            Text("CHOOSE ACCOUNT", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                return@Column
            }

            if (currentUser.isGuest && !currentUser.isFirebaseSession) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x33FFD166),
                    border = BorderStroke(1.dp, CoinGold.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "GUEST (${currentUser.shortPlayerUid}) • Link Google Account to join live online rooms",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoinGold,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onOpenAuth,
                            border = BorderStroke(1.dp, CoinGold),
                            modifier = Modifier.height(48.dp).testTag("mp_link_google_btn")
                        ) {
                            Text("LINK GOOGLE", color = CoinGold, fontSize = 11.sp)
                        }
                    }
                }
            }

            if (room == null) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Create & Share Code Panel
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0E1A24),
                        border = BorderStroke(1.5.dp, StrikeGreen.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("1. CREATE & SHARE ROOM CODE", color = StrikeGreen, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Generate a unique 6-character code, share it with your friend, and play AR Combat or 3D Arena together!",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "Loadout: ${GameCatalog.weaponById(equippedWeaponId).name} • ${cloud.equippedAttachments.size} attachments",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalCyan
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MultiplayerMode.entries.forEach { m ->
                                    FilterChip(
                                        selected = selectedMode == m,
                                        onClick = { selectedMode = m },
                                        label = { Text(m.label, maxLines = 1) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { onCreateRoom(selectedMode) },
                                enabled = !cloud.isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mp_create_btn")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = TacticalObsidian)
                                Spacer(Modifier.width(6.dp))
                                Text("GENERATE ROOM CODE", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Join With Code Panel
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0E1A24),
                        border = BorderStroke(1.5.dp, TacticalCyan.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("2. JOIN WITH SHARED CODE", color = TacticalCyan, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Paste or enter the 6-character room code shared by your friend to join instantly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = joinCode,
                                    onValueChange = { joinCode = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6) },
                                    label = { Text("Enter 6-Char Code") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("mp_join_input")
                                )
                                OutlinedButton(
                                    onClick = { pasteCodeFromClipboard() },
                                    border = BorderStroke(1.dp, TacticalCyan),
                                    modifier = Modifier.height(48.dp).testTag("mp_paste_code_btn")
                                ) {
                                    Icon(Icons.Filled.ContentPaste, contentDescription = "Paste code", tint = TacticalCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PASTE", color = TacticalCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { onJoinRoom(joinCode) },
                                enabled = joinCode.length == 6 && !cloud.isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalCyan),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mp_join_btn")
                            ) {
                                Text("JOIN ROOM", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // Active Room Lobby with big Shareable Code banner
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left: Room Code Share Card + Players List
                    Surface(
                        modifier = Modifier.weight(1.4f).fillMaxHeight(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0E1A24),
                        border = BorderStroke(1.5.dp, CoinGold.copy(alpha = 0.65f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF172836),
                                border = BorderStroke(1.5.dp, CoinGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "SHARE THIS ROOM CODE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = room.code,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 4.sp
                                            ),
                                            color = CoinGold
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { copyRoomCode(room.code) },
                                            border = BorderStroke(1.dp, TacticalCyan),
                                            modifier = Modifier.height(48.dp).testTag("mp_copy_code_btn")
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = TacticalCyan, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("COPY", color = TacticalCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = { shareRoomCode(room.code) },
                                            colors = ButtonDefaults.buttonColors(containerColor = CoinGold),
                                            modifier = Modifier.height(48.dp).testTag("mp_share_code_btn")
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = "Share room code", tint = TacticalObsidian, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("SHARE", color = TacticalObsidian, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "PLAYERS (${cloud.players.size}/${room.maxPlayers}) • ${room.status.uppercase()} • R${room.matchRound}",
                                style = MaterialTheme.typography.labelMedium,
                                color = StrikeGreen,
                                fontWeight = FontWeight.Bold
                            )

                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(cloud.players, key = { it.uid }) { p ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF152534),
                                        border = BorderStroke(
                                            1.dp,
                                            if (p.ready) StrikeGreen.copy(alpha = 0.7f) else Color(0x33FFFFFF)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = p.displayName +
                                                        (if (p.uid == room.hostUid) " (HOST)" else "") +
                                                        (if (p.isGuest) " • GUEST" else ""),
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${GameCatalog.weaponById(p.weaponId).name} • HP ${p.hp}/${p.maxHp} • K:${p.kills} S:${p.score}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(
                                                    Icons.Filled.CheckCircle,
                                                    contentDescription = "Ready state",
                                                    tint = if (p.ready) StrikeGreen else TextSecondary.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = if (p.ready) "READY" else "WAIT",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (p.ready) StrikeGreen else TextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right: Match Controls
                    Surface(
                        modifier = Modifier.weight(0.95f).fillMaxHeight(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0E1A24),
                        border = BorderStroke(1.dp, StrikeGreen.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("MATCH CONTROLS", color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text("Mode: ${room.mode}", color = TacticalCyan, style = MaterialTheme.typography.bodySmall)

                            Button(
                                onClick = onToggleReady,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F384A)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_ready_btn")
                            ) {
                                Text("TOGGLE READY", color = TextPrimary, fontWeight = FontWeight.Bold)
                            }

                            if (isHost) {
                                Button(
                                    onClick = { onStartMatch(room.status == "finished") },
                                    colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_start_btn")
                                ) {
                                    Icon(
                                        if (room.status == "finished") Icons.Filled.Replay else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = TacticalObsidian
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (room.status == "finished") "REMATCH" else "START MATCH",
                                        color = TacticalObsidian,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Button(
                                onClick = onEnterArCombat,
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalCyan),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_enter_ar_btn")
                            ) {
                                Icon(Icons.Filled.ViewInAr, contentDescription = null, tint = TacticalObsidian)
                                Spacer(Modifier.width(6.dp))
                                Text("ENTER AR COMBAT", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = onEnterArenaCombat,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_enter_arena_btn")
                            ) {
                                Text("ENTER 3D ARENA", color = TextPrimary)
                            }

                            OutlinedButton(
                                onClick = onLeaveRoom,
                                border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_leave_btn")
                            ) {
                                Text("LEAVE ROOM", color = Color(0xFFFF6B6B))
                            }
                        }
                    }
                }
            }
        }
    }
}
