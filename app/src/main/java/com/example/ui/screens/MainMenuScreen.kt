package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameModal
import com.example.ui.components.AdBannerStrip
import com.example.ui.components.GlossyGreenButton
import com.example.ui.components.RefScopeMenuBackground
import com.example.ui.theme.RefBandDark
import com.example.ui.theme.RefCoinGold
import com.example.ui.theme.RefMenuBtnBg
import com.example.ui.theme.RefMenuBtnText
import com.example.ui.theme.RefNoAdsBlue
import com.example.viewmodel.GameUiState

/**
 * Exact match for Screenshot_20261225_091542:
 * PRIVACY top-left, MORE GAMES top-right, full-width dark center title band with
 * "GUN CAMERA 3D SIMULATOR" + yellow 3D cube line, bottom row: NO ADS | PLAY | LEADERBOARD.
 */
@Composable
fun MainMenuScreen(
    state: GameUiState,
    onPlayClick: () -> Unit,
    onOpenModal: (GameModal) -> Unit,
    onOpenMultiplayer: (() -> Unit)? = null,
    adFreeActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
        ) {
            RefScopeMenuBackground()

            // Full-width horizontal dark translucent title band in center
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .align(Alignment.Center)
                    .offset(y = (-14).dp)
                    .background(RefBandDark)
            ) {
                // Yellow accent line from left edge to 3D yellow cube + white line on top-right
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineY = size.height * 0.61f
                    drawLine(
                        color = Color(0xFFF2CC21),
                        start = Offset(0f, lineY),
                        end = Offset(size.width * 0.56f, lineY),
                        strokeWidth = 3f
                    )
                    // Small yellow 3D cube icon
                    val cx = size.width * 0.576f
                    val cy = lineY + 12f
                    val r = 13f
                    val top = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy - r * 0.45f)
                        lineTo(cx, cy + 2f)
                        lineTo(cx - r, cy - r * 0.45f)
                        close()
                    }
                    val left = Path().apply {
                        moveTo(cx - r, cy - r * 0.45f)
                        lineTo(cx, cy + 2f)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy + r * 0.45f)
                        close()
                    }
                    val right = Path().apply {
                        moveTo(cx + r, cy - r * 0.45f)
                        lineTo(cx, cy + 2f)
                        lineTo(cx, cy + r)
                        lineTo(cx + r, cy + r * 0.45f)
                        close()
                    }
                    drawPath(top, Color(0xFFFFE15A))
                    drawPath(left, Color(0xFFD9A616))
                    drawPath(right, Color(0xFFF2CC21))

                    // White hairline on top-right matching screenshot
                    drawLine(
                        color = Color.White,
                        start = Offset(size.width * 0.78f, size.height * 0.21f),
                        end = Offset(size.width, size.height * 0.21f),
                        strokeWidth = 3f
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_game_logo),
                        contentDescription = "3D Gun Camera Simulator Logo",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                            .border(2.5.dp, Color(0xFFF2CC21), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                    )
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color(0xFFF2CC21))) { append("G U N ") }
                                withStyle(SpanStyle(color = Color.White)) { append("C A M E R A") }
                            },
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 4.sp
                            )
                        )
                        Text(
                            text = "3D SIMULATOR",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(start = 152.dp)
                        )
                    }
                }
            }

            // Safe area HUD buttons
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Top-left PRIVACY rectangle
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .height(48.dp)
                        .width(120.dp)
                        .clickable { onOpenModal(GameModal.PRIVACY) }
                        .testTag("menu_privacy_btn"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .background(RefMenuBtnBg)
                            .border(1.8.dp, Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "PRIVACY",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = RefMenuBtnText
                        )
                    }
                }

                // Top-right MORE GAMES rectangle
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .height(48.dp)
                        .width(136.dp)
                        .clickable { onOpenModal(GameModal.MORE_GAMES) }
                        .testTag("menu_more_games_btn"),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .background(RefMenuBtnBg)
                            .border(1.8.dp, Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "MORE GAMES",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = RefMenuBtnText
                        )
                    }
                }

                // Bottom row: NO ADS | PLAY | MULTIPLAYER | LEADERBOARD
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 14.dp, start = 12.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // NO ADS with overlapping blue ADS badge
                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .width(138.dp)
                            .clickable { onOpenModal(GameModal.COIN_STORE) }
                            .testTag("menu_no_ads_btn"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .width(114.dp)
                                .height(38.dp)
                                .background(Color.Black)
                                .border(2.dp, Color.White)
                                .padding(start = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = if (state.progress.noAds) "AD FREE" else "NO ADS",
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 15.sp),
                                color = RefNoAdsBlue,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(RefNoAdsBlue)
                                .border(2.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "ADS",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = "No Ads",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    // Large olive-green PLAY rectangle
                    GlossyGreenButton(
                        text = "PLAY",
                        height = 52.dp,
                        onClick = onPlayClick,
                        modifier = Modifier.width(140.dp),
                        testTag = "menu_play_btn"
                    )

                    if (onOpenMultiplayer != null) {
                        Box(
                            modifier = Modifier
                                .height(52.dp)
                                .width(152.dp)
                                .clickable(onClick = onOpenMultiplayer)
                                .testTag("menu_multiplayer_btn"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(132.dp)
                                    .height(38.dp)
                                    .background(Color(0xEE102016))
                                    .border(2.dp, Color(0xFF38D34C))
                                    .padding(start = 8.dp, end = 22.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "MULTIPLAYER",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = Color(0xFF38D34C),
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0E1B12))
                                    .border(2.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = "Multiplayer",
                                    tint = Color(0xFF38D34C),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // LEADERBOARD with overlapping gold trophy
                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .width(152.dp)
                            .clickable { onOpenModal(GameModal.LEADERBOARD) }
                            .testTag("menu_leaderboard_btn"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .width(132.dp)
                                .height(38.dp)
                                .background(Color(0xEE181016))
                                .border(2.dp, Color.White)
                                .padding(start = 8.dp, end = 22.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "LEADERBOARD",
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 12.sp),
                                color = Color(0xFFF2CC21),
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A1214))
                                .border(2.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "Leaderboard",
                                tint = RefCoinGold,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // Dedicated separate white bottom ad banner strip
        AdBannerStrip(
            visible = !state.progress.noAds && !adFreeActive,
            onRemoveAdsClick = { onOpenModal(GameModal.COIN_STORE) }
        )
    }
}
