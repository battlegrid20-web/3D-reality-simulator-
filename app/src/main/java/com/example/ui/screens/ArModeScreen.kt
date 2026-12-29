package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.CameraXPreview
import com.example.camera.rememberDeviceTilt
import com.example.render.Weapon3DCanvas
import com.example.ui.components.EnvironmentBackground
import com.example.ui.components.TacticalCircleButton
import com.example.ui.components.TacticalPillButton
import com.example.ui.theme.CoinGold
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameUiState

@Composable
fun ArModeScreen(
    state: GameUiState,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onCameraError: (String) -> Unit,
    onBack: () -> Unit,
    onToggleArOnOff: () -> Unit,
    onToggleHand: () -> Unit,
    onAdjustScale: (Float) -> Unit,
    onDragObject: (Float, Float, Boolean) -> Unit,
    onRecenter: () -> Unit,
    onResetRotation: () -> Unit = onRecenter,
    onResetPosition: () -> Unit = onRecenter,
    onSwitchWeapon: () -> Unit,
    onFireStart: () -> Unit = {},
    onFireEnd: () -> Unit = {},
    onReload: () -> Unit = {},
    equippedAttachments: Set<String> = emptySet(),
    onEffectiveAimChanged: (yawDeg: Float, pitchDeg: Float) -> Unit = { _, _ -> },
    overlayContent: @Composable (yawDeg: Float, pitchDeg: Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val tilt by rememberDeviceTilt(enabled = state.arEnabled)
    var rotateMode by remember { mutableStateOf(true) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            onRequestCameraPermission()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "arScan")
    val scanAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "scanAlpha"
    )

    // Gentle, capped sensor parallax that pauses while dragging to prevent random spinning!
    val gentleYaw = if (isDragging || !state.arEnabled) 0f else (tilt.yawDeg * 0.16f).coerceIn(-6f, 6f)
    val gentlePitch = if (isDragging || !state.arEnabled) 0f else (tilt.pitchDeg * 0.12f).coerceIn(-4f, 4f)
    val effYaw = state.arYawDeg + gentleYaw
    val effPitch = (state.arPitchDeg + gentlePitch).coerceIn(-45f, 45f)

    LaunchedEffect(effYaw, effPitch) {
        onEffectiveAimChanged(effYaw, effPitch)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TacticalObsidian)
    ) {
        // 1. Live CameraX Background when AR ON & Permission Granted; otherwise normal 3D fallback
        if (state.arEnabled && hasCameraPermission) {
            CameraXPreview(
                modifier = Modifier.fillMaxSize(),
                onCameraError = onCameraError
            )
        } else {
            EnvironmentBackground(
                env = state.selectedEnv,
                blurRadius = 2.dp,
                parallaxX = gentleYaw * 0.01f,
                parallaxY = gentlePitch * 0.01f
            )
        }

        // 2. Virtual AR Plane / Surface Detection Reticle Grid
        if (state.arEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * (0.5f + state.arPosX)
                val cy = size.height * (0.64f + state.arPosY)
                val dash = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                drawOval(
                    color = TacticalCyan.copy(alpha = scanAlpha),
                    topLeft = Offset(cx - 210f * state.arScale, cy - 68f * state.arScale),
                    size = androidx.compose.ui.geometry.Size(420f * state.arScale, 136f * state.arScale),
                    style = Stroke(width = 3.5f, pathEffect = dash)
                )
                drawOval(
                    brush = Brush.radialGradient(
                        listOf(TacticalCyan.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = 220f * state.arScale
                    ),
                    topLeft = Offset(cx - 210f * state.arScale, cy - 68f * state.arScale),
                    size = androidx.compose.ui.geometry.Size(420f * state.arScale, 136f * state.arScale)
                )
            }
        }

        // 3. Dedicated Interactive Viewport Layer (drag gestures isolated strictly BELOW editor controls!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(rotateMode) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false }
                    ) { change, dragAmount ->
                        change.consume()
                        onDragObject(
                            dragAmount.x / size.width.coerceAtLeast(1),
                            dragAmount.y / size.height.coerceAtLeast(1),
                            rotateMode
                        )
                    }
                }
        ) {
            Weapon3DCanvas(
                weapon = state.equippedWeapon,
                skin = state.equippedSkin,
                yawDeg = effYaw,
                pitchDeg = effPitch,
                zoom = 1.15f * state.arScale,
                offsetNormX = state.arPosX,
                offsetNormY = state.arPosY,
                showPedestal = !state.arShowHand,
                showHand = state.arShowHand,
                muzzleFlashAlpha = state.muzzleFlashAlpha,
                recoilProgress = state.recoilProgress,
                reloadProgress = state.reloadProgress,
                switchDropProgress = state.switchDropProgress,
                graphicsQuality = state.graphicsQuality,
                shells = state.shells,
                smokePuffs = state.smokePuffs,
                bullets = state.bullets,
                equippedAttachments = equippedAttachments,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3a. Centered AR crosshair reticle matching exact raycast center (0.5, 0.5)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val gap = 7f
            val arm = 18f
            val shadow = Color(0xAA000000)
            val reticle = Color(0xF0E8FBFF)
            // Dark outline ticks for legibility over bright camera feeds
            drawLine(shadow, Offset(cx - arm, cy), Offset(cx - gap, cy), strokeWidth = 4.2f)
            drawLine(shadow, Offset(cx + gap, cy), Offset(cx + arm, cy), strokeWidth = 4.2f)
            drawLine(shadow, Offset(cx, cy - arm), Offset(cx, cy - gap), strokeWidth = 4.2f)
            drawLine(shadow, Offset(cx, cy + gap), Offset(cx, cy + arm), strokeWidth = 4.2f)
            // Crisp cyan-white crosshair ticks + center dot
            drawLine(reticle, Offset(cx - arm + 1f, cy), Offset(cx - gap, cy), strokeWidth = 2.0f)
            drawLine(reticle, Offset(cx + gap, cy), Offset(cx + arm - 1f, cy), strokeWidth = 2.0f)
            drawLine(reticle, Offset(cx, cy - arm + 1f), Offset(cx, cy - gap), strokeWidth = 2.0f)
            drawLine(reticle, Offset(cx, cy + gap), Offset(cx, cy + arm - 1f), strokeWidth = 2.0f)
            drawCircle(color = shadow, radius = 3.6f, center = Offset(cx, cy))
            drawCircle(color = TacticalCyan, radius = 2.1f, center = Offset(cx, cy))
        }

        // 3b. Multiplayer remote targets, 3D grenade VFX, hit-markers, damage flash & elimination feed
        overlayContent(effYaw, effPitch)

        // 4. AR Overlay HUD
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Top-left: Back + Status badge (consumes touches so taps never rotate gun)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ -> change.consume() }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TacticalCircleButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    size = 48.dp,
                    testTag = "ar_back_btn"
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC0D161D),
                    border = BorderStroke(1.dp, TacticalCyan)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Text(
                            text = if (rotateMode) "EDITOR • DRAG TO ROTATE" else "EDITOR • DRAG TO MOVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TacticalCyan
                        )
                        Text(
                            text = state.arNotice ?: if (state.arCoreSupported) "ARCore surface tracking ready" else "3D Studio mode • ${state.arYawDeg.toInt()}° / ${state.arPitchDeg.toInt()}°",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = TextSecondary
                        )
                    }
                }
            }

            // Top-right: AR ON/OFF Toggle
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ -> change.consume() }
                    },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hasCameraPermission && state.arEnabled) {
                    TacticalPillButton(
                        text = "ENABLE CAM",
                        borderColor = CoinGold,
                        accentColor = CoinGold,
                        onClick = onRequestCameraPermission,
                        testTag = "ar_enable_cam_btn"
                    )
                }
                TacticalPillButton(
                    text = if (state.arEnabled) "AR ON" else "AR OFF",
                    icon = Icons.Filled.ViewInAr,
                    borderColor = if (state.arEnabled) StrikeGreen else Color(0xAAFFFFFF),
                    accentColor = if (state.arEnabled) StrikeGreen else TextPrimary,
                    onClick = onToggleArOnOff,
                    testTag = "ar_toggle_btn"
                )
            }

            // Right-side isolated AR Firing Cluster (Ammo pill + RELOAD + large FIRE button)
            var arFirePressed by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ -> change.consume() }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xAA0A1016))
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    AmmoTripleIcon(color = Color.White)
                    Text(
                        text = "${state.ammoInMag}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (state.ammoInMag <= 3) TacticalAmber else Color.White
                    )
                }

                Box(contentAlignment = Alignment.Center) {
                    TacticalCircleButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "Reload weapon",
                        label = "RELOAD",
                        onClick = onReload,
                        isActive = state.isReloading,
                        accentColor = TacticalAmber,
                        size = 50.dp,
                        testTag = "ar_reload_btn"
                    )
                    if (state.isReloading) {
                        CircularProgressIndicator(
                            progress = { state.reloadProgress },
                            modifier = Modifier.size(52.dp),
                            color = TacticalAmber,
                            strokeWidth = 3.dp,
                            trackColor = Color.Transparent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            if (arFirePressed) Color(0xCC6C9D2F) else Color(0x99141013)
                        )
                        .border(2.5.dp, Color.White, CircleShape)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                down.consume()
                                arFirePressed = true
                                onFireStart()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                }
                                arFirePressed = false
                                onFireEnd()
                            }
                        }
                        .testTag("ar_fire_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    FireBulletsIcon()
                }
            }

            // Bottom Editor Control Bar — blocks drag passthrough so buttons never spin the weapon!
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ -> change.consume() }
                    },
                shape = RoundedCornerShape(24.dp),
                color = Color(0xD90D151C),
                border = BorderStroke(1.dp, Color(0x44FFFFFF))
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TacticalCircleButton(
                        icon = Icons.Filled.RotateRight,
                        contentDescription = "Rotate Mode",
                        label = "ROTATE",
                        isActive = rotateMode,
                        accentColor = TacticalCyan,
                        onClick = { rotateMode = true },
                        size = 48.dp,
                        testTag = "ar_rotate_mode_btn"
                    )
                    TacticalCircleButton(
                        icon = Icons.Filled.OpenWith,
                        contentDescription = "Move Mode",
                        label = "MOVE",
                        isActive = !rotateMode,
                        accentColor = TacticalCyan,
                        onClick = { rotateMode = false },
                        size = 48.dp,
                        testTag = "ar_move_mode_btn"
                    )
                    TacticalCircleButton(
                        icon = Icons.Filled.FrontHand,
                        contentDescription = "Toggle Virtual Hand",
                        label = "HAND",
                        isActive = state.arShowHand,
                        accentColor = StrikeGreen,
                        onClick = onToggleHand,
                        size = 48.dp,
                        testTag = "ar_hand_btn"
                    )
                    TacticalCircleButton(
                        icon = Icons.Filled.Remove,
                        contentDescription = "Scale Down",
                        label = "SMALL",
                        onClick = { onAdjustScale(-0.12f) },
                        size = 48.dp,
                        testTag = "ar_scale_down_btn"
                    )
                    TacticalCircleButton(
                        icon = Icons.Filled.Add,
                        contentDescription = "Scale Up",
                        label = "LARGE",
                        onClick = { onAdjustScale(0.12f) },
                        size = 48.dp,
                        testTag = "ar_scale_up_btn"
                    )
                    TacticalCircleButton(
                        icon = Icons.Filled.MyLocation,
                        contentDescription = "Center Weapon",
                        label = "CENTER",
                        onClick = onRecenter,
                        size = 48.dp,
                        testTag = "ar_recenter_btn"
                    )
                    TacticalCircleButton(
                        icon = Icons.Filled.Replay,
                        contentDescription = "Reset Rotation",
                        label = "RST ROT",
                        accentColor = CoinGold,
                        onClick = onResetRotation,
                        size = 48.dp,
                        testTag = "ar_reset_rotation_btn"
                    )
                    TacticalCircleButton(
                        icon = Icons.Filled.CenterFocusStrong,
                        contentDescription = "Reset Position",
                        label = "RST POS",
                        accentColor = CoinGold,
                        onClick = onResetPosition,
                        size = 48.dp,
                        testTag = "ar_reset_position_btn"
                    )
                    TacticalCircleButton(
                        icon = Icons.Filled.SwapHoriz,
                        contentDescription = "Switch Weapon",
                        label = "WEAPON",
                        onClick = onSwitchWeapon,
                        size = 48.dp,
                        testTag = "ar_switch_weapon_btn"
                    )
                }
            }
        }
    }
}
