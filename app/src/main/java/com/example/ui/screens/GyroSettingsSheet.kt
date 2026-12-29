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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gyro.AimSettings
import com.example.gyro.GyroAimMode
import com.example.model.AttachmentId
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Unified Pro Gyro, Sensitivity, Invert X/Y, and Modular 3D Attachment Drawer.
 * Syncs automatically to Firestore users/{uid} when signed in with Google.
 */
@Composable
fun GyroAndAttachmentsOverlay(
    aimSettings: AimSettings,
    equippedAttachments: Set<String>,
    onUpdateSettings: (AimSettings) -> Unit,
    onRecenterGyro: () -> Unit,
    onResetDefaults: () -> Unit,
    onRecalibrateAr: () -> Unit,
    onToggleAttachment: (String) -> Unit,
    onOpenAccount: (() -> Unit)? = null,
    accountLabel: String = "SIGN IN / ACCOUNT",
    isGuestAccount: Boolean = false,
    shortPlayerUid: String = "",
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050B11))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = TacticalObsidian,
            border = BorderStroke(1.5.dp, TacticalCyan.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "GYRO AIM • SENSITIVITY • ATTACHMENTS",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TacticalCyan
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("gyro_settings_close_btn")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextPrimary)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (shortPlayerUid.isNotBlank() || isGuestAccount) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF13222E),
                            border = BorderStroke(1.dp, if (isGuestAccount) CoinGold.copy(alpha = 0.6f) else TacticalCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (shortPlayerUid.isNotBlank()) "ID: $shortPlayerUid" else "PLAYER PROFILE",
                                        color = TacticalCyan,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isGuestAccount) {
                                        Text(
                                            text = "GUEST",
                                            color = CoinGold,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                                if (isGuestAccount && onOpenAccount != null) {
                                    OutlinedButton(
                                        onClick = onOpenAccount,
                                        border = BorderStroke(1.dp, CoinGold),
                                        modifier = Modifier.height(48.dp).testTag("settings_link_google_btn")
                                    ) {
                                        Text("LINK GOOGLE ACCOUNT", color = CoinGold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    // Gyro Mode selector
                    Text("GYROSCOPE MODE", color = CoinGold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        GyroAimMode.entries.forEach { mode ->
                            FilterChip(
                                selected = aimSettings.gyroMode == mode,
                                onClick = { onUpdateSettings(aimSettings.copy(gyroMode = mode)) },
                                label = { Text(mode.label, maxLines = 1) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            )
                        }
                    }

                    // Sensitivity sliders
                    SensSlider("Master Sensitivity", aimSettings.masterSensitivity, 0.2f..2.5f) {
                        onUpdateSettings(aimSettings.copy(masterSensitivity = it))
                    }
                    SensSlider("Horizontal (X) Sensitivity", aimSettings.horizontalSensitivity, 0.2f..2.5f) {
                        onUpdateSettings(aimSettings.copy(horizontalSensitivity = it))
                    }
                    SensSlider("Vertical (Y) Sensitivity", aimSettings.verticalSensitivity, 0.2f..2.5f) {
                        onUpdateSettings(aimSettings.copy(verticalSensitivity = it))
                    }
                    SensSlider("ADS / Scope Multiplier", aimSettings.adsSensitivity, 0.2f..2.0f) {
                        onUpdateSettings(aimSettings.copy(adsSensitivity = it))
                    }
                    SensSlider("Gyro Sensitivity", aimSettings.gyroSensitivity, 0.2f..2.8f) {
                        onUpdateSettings(aimSettings.copy(gyroSensitivity = it))
                    }
                    SensSlider("Gyro Smoothing / Damping", aimSettings.gyroSmoothing, 0.0f..0.90f) {
                        onUpdateSettings(aimSettings.copy(gyroSmoothing = it))
                    }
                    SensSlider("Music Volume", aimSettings.musicVolume, 0.0f..1.0f) {
                        onUpdateSettings(aimSettings.copy(musicVolume = it))
                    }

                    // Separate Invert X/Y Toggles for Touch, Gyro, and AR
                    Text("AXIS INVERSION", color = CoinGold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        InvertPairCard(
                            title = "TOUCH AIM",
                            invertX = aimSettings.invertTouchX,
                            invertY = aimSettings.invertTouchY,
                            onX = { onUpdateSettings(aimSettings.copy(invertTouchX = it)) },
                            onY = { onUpdateSettings(aimSettings.copy(invertTouchY = it)) },
                            modifier = Modifier.weight(1f)
                        )
                        InvertPairCard(
                            title = "GYRO AIM",
                            invertX = aimSettings.invertGyroX,
                            invertY = aimSettings.invertGyroY,
                            onX = { onUpdateSettings(aimSettings.copy(invertGyroX = it)) },
                            onY = { onUpdateSettings(aimSettings.copy(invertGyroY = it)) },
                            modifier = Modifier.weight(1f)
                        )
                        InvertPairCard(
                            title = "AR AIM",
                            invertX = aimSettings.invertArX,
                            invertY = aimSettings.invertArY,
                            onX = { onUpdateSettings(aimSettings.copy(invertArX = it)) },
                            onY = { onUpdateSettings(aimSettings.copy(invertArY = it)) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    // Modular 3D Weapon Attachments
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Build, contentDescription = null, tint = StrikeGreen)
                        Text("3D WEAPON ATTACHMENTS (SOCKET-SNAPPED)", color = StrikeGreen, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AttachmentId.entries.take(3).forEach { att ->
                            val eq = att.id in equippedAttachments
                            FilterChip(
                                selected = eq,
                                onClick = { onToggleAttachment(att.id) },
                                label = { Text(att.displayName, maxLines = 1) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AttachmentId.entries.drop(3).forEach { att ->
                            val eq = att.id in equippedAttachments
                            FilterChip(
                                selected = eq,
                                onClick = { onToggleAttachment(att.id) },
                                label = { Text(att.displayName, maxLines = 1) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            )
                        }
                    }
                }

                // Bottom action row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRecenterGyro,
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalCyan),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("gyro_recenter_btn")
                    ) {
                        Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, tint = TacticalObsidian)
                        Text(" RECENTER GYRO", color = TacticalObsidian, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onRecalibrateAr,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("ar_recalibrate_btn")
                    ) {
                        Text("RE-ALIGN AR ANCHOR", color = TextPrimary, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onResetDefaults,
                        border = BorderStroke(1.dp, CoinGold),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("gyro_reset_btn")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = CoinGold)
                        Text(" RESET", color = CoinGold, maxLines = 1)
                    }
                    if (onOpenAccount != null) {
                        OutlinedButton(
                            onClick = onOpenAccount,
                            border = BorderStroke(1.dp, TacticalCyan),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_account_btn")
                        ) {
                            Text(accountLabel, color = TacticalCyan, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SensSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            color = TextPrimary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(0.42f)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(0.44f)
        )
        Text(
            text = String.format("%.2f", value),
            color = TacticalCyan,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(0.14f)
        )
    }
}

@Composable
private fun InvertPairCard(
    title: String,
    invertX: Boolean,
    invertY: Boolean,
    onX: (Boolean) -> Unit,
    onY: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF13222E),
        border = BorderStroke(1.dp, Color(0x33FFFFFF))
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = TextSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Inv X", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                Switch(checked = invertX, onCheckedChange = onX)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Inv Y", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                Switch(checked = invertY, onCheckedChange = onY)
            }
        }
    }
}
