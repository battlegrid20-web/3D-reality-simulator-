package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppScreen
import com.example.model.GameModal
import com.example.ui.components.WeaponShowcaseView
import com.example.ui.components.AdBannerStrip
import com.example.ui.components.CoinBalancePill
import com.example.ui.components.GlossyGreenButton
import com.example.ui.components.RefBackCircleButton
import com.example.ui.components.RefIndoorRangeBackground
import com.example.ui.theme.RefCoinGold
import com.example.ui.theme.RefGiftPink
import com.example.ui.theme.RefShopCyan
import com.example.viewmodel.GameUiState

/**
 * Exact match for Screenshot_20261225_091651:
 * Blurred warm indoor shooting range, top-left back circle + gold 396+ coin bar,
 * center floating 3D weapon, right square ACHIEVEMENTS tile, bottom strip:
 * LEADERBOARD (gold) | SHOP (cyan) | GET GIFT (pink) | PLAY (olive green).
 */
@Composable
fun HomeScreen(
    state: GameUiState,
    onNavigate: (AppScreen) -> Unit,
    onOpenModal: (GameModal) -> Unit,
    onBack: () -> Unit,
    onOpenMultiplayer: (() -> Unit)? = null,
    onOpenLiveEvents: (() -> Unit)? = null,
    onOpenGyroSettings: (() -> Unit)? = null,
    onOpenAuth: (() -> Unit)? = null,
    onOpenAdPass: (() -> Unit)? = null,
    onOpenBotArena: (() -> Unit)? = null,
    adFreeCountdownLabel: String = "",
    adFreeActive: Boolean = false,
    authBadgeLabel: String = "SIGN IN",
    equippedAttachments: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    var yawDeg by remember { mutableFloatStateOf(-12f) }
    var pitchDeg by remember { mutableFloatStateOf(4f) }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
        ) {
            RefIndoorRangeBackground(showFloorStrip = true)

            // Center draggable 3D weapon preview pointing right (kept clear of HUD edges)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 136.dp, vertical = 64.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            yawDeg += dragAmount.x * 0.5f
                            pitchDeg = (pitchDeg + dragAmount.y * 0.25f).coerceIn(-30f, 30f)
                        }
                    }
            ) {
                WeaponShowcaseView(
                    weapon = state.equippedWeapon,
                    skin = state.equippedSkin,
                    yawDeg = yawDeg,
                    pitchDeg = pitchDeg,
                    zoom = 1.25f,
                    offsetNormY = -0.05f,
                    graphicsQuality = state.graphicsQuality,
                    force3dMesh = true,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                // Top-left: '<' back circle + gold 396+ coin bar
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RefBackCircleButton(onClick = onBack, testTag = "home_back_btn")
                    CoinBalancePill(
                        coins = state.progress.coins,
                        onAddClick = { onOpenModal(GameModal.COIN_STORE) }
                    )
                    if (onOpenAuth != null) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onOpenAuth)
                                .testTag("home_auth_btn"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .background(Color(0xD80D1B22))
                                    .border(1.4.dp, RefShopCyan)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = authBadgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = RefShopCyan,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (adFreeCountdownLabel.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .background(Color(0xE00C2418))
                                .border(1.4.dp, Color(0xFF38D34C))
                                .clickable { onOpenAdPass?.invoke() }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "AD-FREE: $adFreeCountdownLabel",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                                color = Color(0xFF38D34C),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Top-right: Compact ACHIEVEMENTS button (isolated from weapon drag area)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .height(48.dp)
                        .clickable { onOpenModal(GameModal.ACHIEVEMENTS) }
                        .testTag("home_achievements_btn"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .background(Color(0xE0180D14))
                            .border(1.6.dp, Color.White)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = "Achievements",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ACHIEVEMENTS",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Right side: Compact scrollable mode rail bounded safely between top bar and bottom bar
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(top = 52.dp, bottom = 74.dp, end = 6.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // AR MODE button
                    HomeSidePill(
                        label = "AR MODE",
                        accent = RefShopCyan,
                        bg = Color(0xCC0D1B22),
                        icon = Icons.Filled.ViewInAr,
                        onClick = { onNavigate(AppScreen.AR_MODE) },
                        testTag = "home_ar_mode_btn"
                    )

                    // LIVE EVENTS button
                    if (onOpenLiveEvents != null) {
                        HomeSidePill(
                            label = "LIVE EVENTS",
                            accent = RefCoinGold,
                            bg = Color(0xCC241C0B),
                            onClick = onOpenLiveEvents,
                            testTag = "home_events_btn"
                        )
                    }

                    // GYRO & ATTACHMENTS button
                    if (onOpenGyroSettings != null) {
                        HomeSidePill(
                            label = "GYRO / GEAR",
                            accent = Color.White,
                            bg = Color(0xCC161B28),
                            onClick = onOpenGyroSettings,
                            testTag = "home_gyro_btn"
                        )
                    }

                    // AD PASS / MISSIONS / CRATE button
                    if (onOpenAdPass != null) {
                        HomeSidePill(
                            label = "AD PASS",
                            accent = RefCoinGold,
                            bg = Color(0xCC241C08),
                            onClick = onOpenAdPass,
                            testTag = "home_ad_pass_btn"
                        )
                    }

                    // BOT ARENA / TRAINING RANGE button
                    if (onOpenBotArena != null) {
                        HomeSidePill(
                            label = "BOT ARENA",
                            accent = RefShopCyan,
                            bg = Color(0xCC0D2026),
                            onClick = onOpenBotArena,
                            testTag = "home_bot_arena_btn"
                        )
                    }
                }

                // Bottom action strip: Dedicated MULTIPLAYER section button right beside PLAY
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 10.dp, start = 12.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeBottomButton(
                        label = "LEADERBOARD",
                        accent = RefCoinGold,
                        icon = Icons.Filled.EmojiEvents,
                        onClick = { onOpenModal(GameModal.LEADERBOARD) },
                        testTag = "home_leaderboard_btn",
                        buttonWidth = 132.dp
                    )
                    HomeBottomButton(
                        label = "SHOP",
                        accent = RefShopCyan,
                        icon = Icons.Filled.Storefront,
                        onClick = { onNavigate(AppScreen.SHOP) },
                        testTag = "home_shop_btn",
                        buttonWidth = 104.dp
                    )
                    HomeBottomButton(
                        label = "GIFT",
                        accent = RefGiftPink,
                        icon = Icons.Filled.CardGiftcard,
                        onClick = { onOpenModal(GameModal.GIFTS) },
                        testTag = "home_gift_btn",
                        buttonWidth = 100.dp
                    )
                    if (onOpenMultiplayer != null) {
                        HomeBottomButton(
                            label = "MULTIPLAYER",
                            accent = Color(0xFF38D34C),
                            icon = Icons.Filled.Groups,
                            onClick = onOpenMultiplayer,
                            testTag = "home_multiplayer_btn",
                            buttonWidth = 148.dp
                        )
                    }
                    GlossyGreenButton(
                        text = "PLAY",
                        height = 44.dp,
                        onClick = { onNavigate(AppScreen.GAMEPLAY) },
                        modifier = Modifier.width(120.dp),
                        testTag = "home_play_btn"
                    )
                }
            }
        }

        AdBannerStrip(
            visible = !state.progress.noAds && !adFreeActive,
            onRemoveAdsClick = { onOpenAdPass?.invoke() ?: onOpenModal(GameModal.COIN_STORE) }
        )
    }
}

@Composable
private fun HomeSidePill(
    label: String,
    accent: Color,
    bg: Color,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .height(30.dp)
                .background(bg)
                .border(1.5.dp, accent)
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeBottomButton(
    label: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    buttonWidth: androidx.compose.ui.unit.Dp = 146.dp
) {
    Box(
        modifier = Modifier
            .height(50.dp)
            .width(buttonWidth)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .width((buttonWidth - 20.dp).coerceAtLeast(72.dp))
                .height(36.dp)
                .background(Color(0xEE180D14))
                .border(2.dp, accent)
                .padding(start = 8.dp, end = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = (-2).dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A0E14))
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
