package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.firebase.AuthUiState
import com.example.firebase.FriendRecord
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Profile, Friends & Account dialog supporting Google Sign-In, Guest identity,
 * unique shortPlayerUid copy, optional "Link Google Account" upgrade, and Friends list.
 */
@Composable
fun AuthDialogOverlay(
    authState: AuthUiState,
    friends: List<FriendRecord> = emptyList(),
    onContinueWithGoogle: () -> Unit,
    onPlayAsGuest: () -> Unit,
    onAddFriend: (String) -> Unit = {},
    onRemoveFriend: (FriendRecord) -> Unit = {},
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var friendInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8050A10)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(22.dp),
            color = TacticalObsidian,
            border = BorderStroke(1.5.dp, TacticalCyan.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "Account",
                            tint = TacticalCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "PLAYER PROFILE & FRIENDS",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("auth_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                when (authState) {
                    is AuthUiState.SignedIn -> {
                        val user = authState.user
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            if (user.isGuest) listOf(CoinGold, StrikeGreen)
                                            else listOf(TacticalCyan, StrikeGreen)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.AccountCircle,
                                    contentDescription = "Player avatar",
                                    tint = TacticalObsidian,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = user.displayName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    if (user.isGuest) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0x33FFD166),
                                            border = BorderStroke(1.dp, CoinGold)
                                        ) {
                                            Text(
                                                text = "GUEST",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black
                                                ),
                                                color = CoinGold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (user.adminAccess) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0x3338D34C),
                                            border = BorderStroke(1.dp, StrikeGreen)
                                        ) {
                                            Text(
                                                text = "ADMIN",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black
                                                ),
                                                color = StrikeGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (user.email.isNotBlank()) {
                                    Text(
                                        text = user.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                if (user.shortPlayerUid.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "ID: ${user.shortPlayerUid}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = TacticalCyan
                                        )
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Player ID", user.shortPlayerUid))
                                            },
                                            modifier = Modifier.testTag("profile_copy_id_btn")
                                        ) {
                                            Icon(
                                                Icons.Filled.ContentCopy,
                                                contentDescription = "Copy Player ID",
                                                tint = TacticalCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (user.isGuest) {
                            Button(
                                onClick = onContinueWithGoogle,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF14181F)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_link_google_btn")
                            ) {
                                Text(
                                    text = "LINK GOOGLE ACCOUNT (KEEP ID & PROGRESS)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        // Friends section (identical for Google & Guest)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(min = 100.dp, max = 180.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF101D28),
                            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "FRIENDS (${friends.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TacticalCyan
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = friendInput,
                                        onValueChange = { friendInput = it.uppercase().take(10) },
                                        label = { Text("PLR-839201", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("friend_id_input")
                                    )
                                    Button(
                                        onClick = {
                                            if (friendInput.isNotBlank()) {
                                                onAddFriend(friendInput)
                                                friendInput = ""
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen),
                                        modifier = Modifier.height(48.dp).testTag("friend_add_btn")
                                    ) {
                                        Icon(
                                            Icons.Filled.PersonAdd,
                                            contentDescription = "Add friend",
                                            tint = TacticalObsidian,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("ADD", color = TacticalObsidian, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                                if (friends.isEmpty()) {
                                    Text(
                                        text = "Share your ID above or add a friend by their PLR-XXXXXX code.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(friends, key = { it.shortPlayerUid }) { f ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xFF162735), RoundedCornerShape(8.dp))
                                                    .padding(start = 10.dp, end = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = f.displayName + if (f.isGuest) " (Guest)" else "",
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                        color = TextPrimary
                                                    )
                                                    Text(
                                                        text = f.shortPlayerUid,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TacticalCyan
                                                    )
                                                }
                                                IconButton(onClick = { onRemoveFriend(f) }) {
                                                    Icon(
                                                        Icons.Filled.Delete,
                                                        contentDescription = "Remove friend",
                                                        tint = Color(0xFFFF7B7B),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = onSignOut,
                                border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("auth_signout_btn")
                            ) {
                                Text(if (user.isGuest) "SWITCH ACCOUNT" else "SIGN OUT", color = Color(0xFFFF6B6B))
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = StrikeGreen),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("auth_done_btn")
                            ) {
                                Text("CONTINUE", color = TacticalObsidian, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is AuthUiState.Loading -> {
                        CircularProgressIndicator(
                            color = TacticalCyan,
                            modifier = Modifier.padding(vertical = 18.dp)
                        )
                        Text(
                            text = "Signing in...",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    else -> {
                        Text(
                            text = "Continue with Google or Play as Guest to access the lobby, AR combat, live events, friends, armory, gyro settings, and ad-pass rewards.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (authState is AuthUiState.Error) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0x33FF5252),
                                border = BorderStroke(1.dp, Color(0xFFFF5252))
                            ) {
                                Text(
                                    text = authState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFFB3B3),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onContinueWithGoogle,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF14181F)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("auth_google_btn")
                        ) {
                            Text(
                                text = "CONTINUE WITH GOOGLE",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        OutlinedButton(
                            onClick = onPlayAsGuest,
                            border = BorderStroke(1.dp, StrikeGreen.copy(alpha = 0.8f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("auth_guest_btn")
                        ) {
                            Text("PLAY AS GUEST", color = StrikeGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
