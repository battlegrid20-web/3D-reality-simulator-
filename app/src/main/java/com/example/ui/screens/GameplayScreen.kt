package com.example.ui.screens

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.ui.draw.alpha
import com.example.camera.CameraXPreview
import com.example.camera.rememberDeviceTilt
import com.example.camera.rememberGyroscopeAim
import com.example.model.GameModal
import com.example.render.FirstPersonRearWeaponCanvas
import com.example.ui.components.AdBannerStrip
import com.example.ui.components.CoinBalancePill
import com.example.ui.components.CompassHeadingBar
import com.example.ui.components.EnvironmentBackground
import com.example.ui.components.OpticalScopeOverlay
import com.example.ui.components.RefBackCircleButton
import com.example.ui.components.TacticalCircleButton
import com.example.ui.components.VirtualMoveJoystick
import com.example.ui.theme.CoinGold
import com.example.ui.theme.OlivePlayGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalRed
import com.example.viewmodel.GameUiState
import kotlin.math.roundToInt

/**
 * Exact match for Screenshot_20261225_091806 & red-circled Screenshot_20261225_092106:
 * - TOP-LEFT: '<' back circle + gold 396+ coin bar
 * - LEFT SIDE: Green Backpack + small Laser/Special circle | Aim Crosshair | Ammo count (15) | Reload circle
 * - RIGHT SIDE: Camera green badge + AR/Switch + Settings gear | Large white-bordered FIRE (3 bullets) circle
 * - LOWER-RIGHT FOREGROUND: Small realistic gloved human hand holding the weapon pointing away toward the white crosshair!
 */
@Composable
fun GameplayScreen(
    state: GameUiState,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onCameraError: (String) -> Unit,
    onBack: () -> Unit,
    onOpenArMode: () -> Unit,
    onOpenModal: (GameModal) -> Unit,
    onLookDrag: (Float, Float) -> Unit,
    onMobileTouchAim: (Float, Float) -> Unit = onLookDrag,
    onFireStart: () -> Unit,
    onFireEnd: () -> Unit,
    onReload: () -> Unit,
    onToggleAim: () -> Unit,
    onToggleScope: () -> Unit,
    onSelectScopeZoom: (Float) -> Unit = {},
    onActivateSpecial: () -> Unit,
    onSwitchWeapon: () -> Unit,
    onToggleCamera: (Boolean) -> Unit,
    onMoveJoystick: (Float, Float) -> Unit = { _, _ -> },
    onJump: () -> Unit = {},
    onToggleCrouch: () -> Unit = {},
    onToggleSprint: () -> Unit = {},
    onGyroAim: (Float, Float) -> Unit = { _, _ -> },
    onNextMission: () -> Unit = {},
    onDoubleMissionReward: () -> Unit = {},
    isRewardedAdReady: Boolean = false,
    equippedAttachments: Set<String> = emptySet(),
    aimSettings: com.example.gyro.AimSettings = com.example.gyro.AimSettings(),
    gyroRecenterNonce: Int = 0,
    overlayContent: @Composable (yawDeg: Float, pitchDeg: Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val tilt by rememberDeviceTilt(enabled = aimSettings.gyroMode == com.example.gyro.GyroAimMode.OFF && !state.gyroEnabled)
    var gyroRigSwayX by remember { mutableFloatStateOf(0f) }
    var gyroRigSwayY by remember { mutableFloatStateOf(0f) }
    // Gentle spring-back decay so gyro parallax responds crisply and stays centered on the rig pivot
    LaunchedEffect(Unit) {
        while (true) {
            delay(16L)
            gyroRigSwayX *= 0.88f
            gyroRigSwayY *= 0.88f
            if (kotlin.math.abs(gyroRigSwayX) < 0.05f) gyroRigSwayX = 0f
            if (kotlin.math.abs(gyroRigSwayY) < 0.05f) gyroRigSwayY = 0f
        }
    }
    com.example.gyro.rememberGyroAimController(
        settings = if (state.gyroEnabled && aimSettings.gyroMode == com.example.gyro.GyroAimMode.OFF) {
            aimSettings.copy(gyroMode = com.example.gyro.GyroAimMode.ALWAYS_ON, gyroSensitivity = state.gyroSensitivity)
        } else aimSettings,
        isAdsOrScoped = state.isAiming || state.isScopeActive,
        isArMode = false,
        recenterNonce = gyroRecenterNonce,
        onGyroDelta = { dYaw, dPitch ->
            if (!state.isMissionComplete) {
                gyroRigSwayX = (gyroRigSwayX + dYaw * 1.4f).coerceIn(-12f, 12f)
                gyroRigSwayY = (gyroRigSwayY + dPitch * 1.2f).coerceIn(-9f, 9f)
                onGyroAim(dYaw, dPitch)
            }
        }
    )
    val weapon = state.equippedWeapon
    // Derived from ScopeZoom FOV (normalFOV = 60f -> 1.0x, ADS = 48f, 10x Sniper -> 6f)
    val bgZoom = (60f / state.currentFov.coerceIn(6f, 68f))
    val moveDepthScale = (1f + state.playerPosZ * 0.16f).coerceIn(0.88f, 1.18f)
    val eyeOffsetY = (if (state.isCrouching) 0.06f else 0f) - state.playerHeightY * 0.09f
    val hudAlpha = state.hudOpacity.coerceIn(0.35f, 1.0f)
    val hudScale = state.hudScale.coerceIn(0.85f, 1.2f)

    Column(modifier = modifier.fillMaxSize().background(TacticalObsidian)) {
        // Main gameplay viewport (separate from bottom ad banner!)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .clip(androidx.compose.ui.graphics.RectangleShape)
        ) {
            val viewW = constraints.maxWidth.toFloat()
            val viewH = constraints.maxHeight.toFloat()
            val density = LocalDensity.current.density

            // PistolFire cameraAim recoil kick (-2° for pistol, scaled by weapon recoilKick)
            val camKickOffsetY = (-state.cameraRecoilKickX / 80f) * 0.26f
            val effectiveLookY = (state.lookOffsetY + camKickOffsetY + eyeOffsetY).coerceIn(-0.36f, 0.36f)
            val effectiveLookX = (state.lookOffsetX - state.playerPosX * 0.16f).coerceIn(-0.46f, 0.46f)

            // 1. Live CameraX OR Blurred 3D Environment Background
            if (state.isCameraBgActive && hasCameraPermission) {
                CameraXPreview(
                    modifier = Modifier.fillMaxSize(),
                    zoomRatio = bgZoom.coerceIn(1f, 8f),
                    onCameraError = onCameraError
                )
            } else {
                EnvironmentBackground(
                    env = state.selectedEnv,
                    blurRadius = if (state.isScopeActive) 0.dp else 4.dp,
                    parallaxX = effectiveLookX + tilt.yawDeg * 0.006f,
                    parallaxY = effectiveLookY + tilt.pitchDeg * 0.006f,
                    zoom = bgZoom * (1f + state.playerPosZ * 0.06f)
                )
            }

            // Dedicated Multi-Touch Right-Side Camera Aim Layer (strictly BELOW buttons so buttons NEVER rotate aim!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            val pointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) break
                                val delta = change.positionChange()
                                if ((delta.x != 0f || delta.y != 0f) && !change.isConsumed) {
                                    onMobileTouchAim(delta.x, delta.y)
                                    change.consume()
                                }
                            }
                        }
                    }
            )

            // 2. Interactive Range Targets scaled accurately with scope zoom + player depth movement!
            state.targets.forEach { target ->
                val sx = (0.5f + ((target.normX - 0.5f) + effectiveLookX * 0.55f) * bgZoom * moveDepthScale) * viewW
                val sy = (0.5f + ((target.normY - 0.5f) + effectiveLookY * 0.55f) * bgZoom * moveDepthScale) * viewH
                val drawnSizeDp = (target.sizeDp * bgZoom * moveDepthScale * 0.68f).coerceIn(18f, 175f)
                val drawnSizePx = drawnSizeDp * density
                val tColor = if (target.isGold) CoinGold else TacticalRed
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (sx - drawnSizePx * 0.5f).roundToInt(),
                                (sy - drawnSizePx * 0.5f).roundToInt()
                            )
                        }
                        .size(drawnSizeDp.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = size.minDimension * 0.5f
                        val c = Offset(size.width * 0.5f, size.height * 0.5f)
                        drawCircle(color = tColor.copy(alpha = 0.85f), radius = r, center = c)
                        drawCircle(color = Color.White, radius = r * 0.7f, center = c)
                        drawCircle(color = tColor, radius = r * 0.4f, center = c)
                        drawCircle(color = Color.White, radius = r * 0.16f, center = c)
                    }
                }
            }

            // 3. Floating coin popups aligned to zoomed target space
            state.hitPopups.forEach { pop ->
                val px = (0.5f + ((pop.normX - 0.5f) + effectiveLookX * 0.55f) * bgZoom * moveDepthScale) * viewW
                val py = (0.5f + ((pop.normY - 0.5f) + effectiveLookY * 0.55f) * bgZoom * moveDepthScale) * viewH
                Text(
                    text = pop.text,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 18.sp),
                    color = pop.color.copy(alpha = (1f - pop.age / 0.85f).coerceIn(0f, 1f)),
                    modifier = Modifier.offset { IntOffset(px.roundToInt(), py.roundToInt()) }
                )
            }

            // 4. IK-RIGGED QUATERNION 3D FIRST-PERSON WEAPON + DUAL GLOVED HANDS
            if (!state.isScopeActive) {
                val signedYaw = if (state.cameraRotationY > 180f) state.cameraRotationY - 360f else state.cameraRotationY
                FirstPersonRearWeaponCanvas(
                    weapon = weapon,
                    skin = state.equippedSkin,
                    isAiming = state.isAiming,
                    recoilProgress = state.recoilProgress,
                    recoilAngleDeg = state.recoilAngleDeg,
                    muzzleFlashAlpha = state.muzzleFlashAlpha,
                    reloadProgress = state.reloadProgress,
                    switchDropProgress = state.switchDropProgress,
                    handAnimState = state.handAnimState,
                    handBreathPhase = state.handBreathPhase,
                    gripOffsetX = state.gripOffsetX,
                    gripOffsetY = state.gripOffsetY,
                    gripRotationDeg = state.gripRotationDeg,
                    swayX = (tilt.yawDeg * 0.35f + gyroRigSwayX + signedYaw * 0.08f).coerceIn(-16f, 16f),
                    swayY = (tilt.pitchDeg * 0.30f + gyroRigSwayY - state.cameraRotationX * 0.12f).coerceIn(-12f, 12f),
                    walkBobPhase = state.walkBobPhase,
                    moveMagnitude = state.moveMagnitude,
                    isSprinting = state.isSprinting,
                    isCrouching = state.isCrouching,
                    jumpOffsetY = state.jumpLandDip - state.playerHeightY * 0.03f,
                    shells = state.shells,
                    smokePuffs = state.smokePuffs,
                    bullets = state.bullets,
                    graphicsQuality = state.graphicsQuality,
                    equippedAttachments = equippedAttachments,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 4b. Multiplayer remote targets, 3D grenade VFX, hit-markers, damage flash & elimination feed
            overlayContent(state.cameraRotationY, state.cameraRotationX)

            // 5. Full-screen Optical Scope Overlay when Scope is toggled
            androidx.compose.animation.AnimatedVisibility(
                visible = state.isScopeActive,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                OpticalScopeOverlay(
                    zoomLevel = bgZoom,
                    selectedZoom = state.scopeZoomSelected,
                    weaponName = weapon.name,
                    isSpecialActive = state.isSpecialActive,
                    currentFov = state.currentFov,
                    onSelectZoom = onSelectScopeZoom
                )
            }

            // 6. Clean central crosshair/reticle during hip-fire; subtly tightens & fades in ADS so iron sights stay unobstructed
            val adsReticleAlpha by animateFloatAsState(
                targetValue = if (state.isAiming) 0.28f else 0.94f,
                animationSpec = tween(durationMillis = 160),
                label = "reticleAlpha"
            )
            if (!state.isScopeActive) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val baseGap = if (state.isAiming) 4f else 10f
                    val gap = baseGap + state.crosshairSpread * (if (state.isAiming) 8f else 16f)
                    val len = if (state.isAiming) 7f else 12f
                    val chColor = (if (state.isSpecialActive) CoinGold else Color.White).copy(alpha = adsReticleAlpha)
                    val shadowColor = Color(0x66000000).copy(alpha = adsReticleAlpha * 0.55f)
                    // Soft dark backing keeps reticle crisp over bright backgrounds & camera feed
                    drawLine(shadowColor, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(shadowColor, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(shadowColor, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(shadowColor, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(chColor, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(chColor, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(chColor, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(chColor, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawCircle(shadowColor, radius = 3.8f, center = Offset(cx, cy))
                    drawCircle(chColor, radius = if (state.isAiming) 2.2f else 2.6f, center = Offset(cx, cy))

                    if (state.hitMarkerAlpha > 0.04f) {
                        val hmColor = Color(0xFF81E65A).copy(alpha = state.hitMarkerAlpha)
                        drawLine(hmColor, Offset(cx - 14f, cy - 14f), Offset(cx - 5f, cy - 5f), strokeWidth = 3f)
                        drawLine(hmColor, Offset(cx + 14f, cy - 14f), Offset(cx + 5f, cy - 5f), strokeWidth = 3f)
                        drawLine(hmColor, Offset(cx - 14f, cy + 14f), Offset(cx - 5f, cy + 5f), strokeWidth = 3f)
                        drawLine(hmColor, Offset(cx + 14f, cy + 14f), Offset(cx + 5f, cy + 5f), strokeWidth = 3f)
                    }
                }
            }

            // 7. EXACT MOBILE CONTROLS LAYOUT
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                // TOP-LEFT: '<' back circle + gold 396+ coin bar + mission progress pill
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RefBackCircleButton(onClick = onBack, testTag = "game_back_btn")
                    CoinBalancePill(
                        coins = state.progress.coins,
                        onAddClick = { onOpenModal(GameModal.COIN_STORE) }
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xAA0D151D))
                            .border(1.2.dp, Color(0x66FFFFFF), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("game_mission_chip")
                    ) {
                        Text(
                            text = "M${state.currentMission} • ${state.missionTargetsHit}/${state.missionTargetGoal}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CoinGold
                        )
                    }
                }

                // TOP-CENTER: 360-degree Tactical Compass Strip
                CompassHeadingBar(
                    yawDeg = state.cameraRotationY,
                    gyroEnabled = state.gyroEnabled,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                )

                // LEFT SIDE: Backpack/Special + Aim/Scope + Ammo (upper-left under coins)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 56.dp)
                        .alpha(hudAlpha),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TacticalCircleButton(
                            icon = Icons.Filled.Backpack,
                            contentDescription = "Backpack loadout",
                            onClick = { onOpenModal(GameModal.BACKPACK) },
                            fillBg = OlivePlayGreen.copy(alpha = 0.78f),
                            size = (48f * hudScale).dp,
                            testTag = "game_backpack_btn"
                        )
                        Box(contentAlignment = Alignment.Center) {
                            TacticalCircleButton(
                                icon = if (state.isSpecialActive) Icons.Filled.Bolt else Icons.Filled.Flare,
                                contentDescription = "Special Ability",
                                onClick = onActivateSpecial,
                                isActive = state.isSpecialActive,
                                accentColor = CoinGold,
                                size = (48f * hudScale).dp,
                                testTag = "game_special_btn"
                            )
                            if (state.specialCooldownFrac > 0.02f && !state.isSpecialActive) {
                                CircularProgressIndicator(
                                    progress = { 1f - state.specialCooldownFrac },
                                    modifier = Modifier.size((48f * hudScale).dp),
                                    color = CoinGold,
                                    strokeWidth = 2.5.dp,
                                    trackColor = Color.Transparent
                                )
                            }
                        }
                        // Minimal bullet count badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x660A1016))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            AmmoTripleIcon(color = Color.White)
                            Text(
                                text = "${state.ammoInMag}",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (state.ammoInMag <= 3) TacticalAmber else Color.White
                            )
                        }
                    }
                }

                // TOP-RIGHT: Camera + AR Mode + Weapon Switch + Settings
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).alpha(hudAlpha),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopCenter) {
                            TacticalCircleButton(
                                icon = Icons.Filled.ViewInAr,
                                contentDescription = "AR Mode",
                                onClick = onOpenArMode,
                                accentColor = TacticalCyan,
                                size = (48f * hudScale).dp,
                                testTag = "game_ar_mode_btn"
                            )
                            Box(
                                modifier = Modifier
                                    .offset(y = (-4).dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(OlivePlayGreen)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Camera Toggle",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        TacticalCircleButton(
                            icon = Icons.Filled.CameraAlt,
                            contentDescription = "Toggle live camera background",
                            onClick = {
                                if (hasCameraPermission) onToggleCamera(true) else onRequestCameraPermission()
                            },
                            isActive = state.isCameraBgActive,
                            accentColor = OlivePlayGreen,
                            size = (48f * hudScale).dp,
                            testTag = "game_camera_btn"
                        )

                        TacticalCircleButton(
                            icon = Icons.Filled.SwapHoriz,
                            contentDescription = "Switch Weapon",
                            onClick = onSwitchWeapon,
                            size = (48f * hudScale).dp,
                            testTag = "game_switch_weapon_btn"
                        )
                    }

                    TacticalCircleButton(
                        icon = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        onClick = { onOpenModal(GameModal.SETTINGS) },
                        size = (48f * hudScale).dp,
                        testTag = "game_settings_btn"
                    )
                }

                // BOTTOM-RIGHT ACTION CLUSTER: Multi-touch large translucent FIRE, AIM, SCOPE, RELOAD
                var firePressed by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 6.dp)
                        .alpha(hudAlpha),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TacticalCircleButton(
                            icon = Icons.Filled.FilterCenterFocus,
                            contentDescription = "Aim Down Sights",
                            label = "AIM",
                            onClick = onToggleAim,
                            isActive = state.isAiming && !state.isScopeActive,
                            accentColor = OlivePlayGreen,
                            size = (50f * hudScale).dp,
                            testTag = "game_aim_btn"
                        )
                        TacticalCircleButton(
                            icon = Icons.Filled.GpsFixed,
                            contentDescription = "Toggle Scope",
                            label = "SCOPE",
                            onClick = onToggleScope,
                            isActive = state.isScopeActive,
                            accentColor = TacticalCyan,
                            size = (50f * hudScale).dp,
                            testTag = "game_scope_btn"
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // RELOAD button with progress ring
                        Box(contentAlignment = Alignment.Center) {
                            TacticalCircleButton(
                                icon = Icons.Filled.Refresh,
                                contentDescription = "Reload weapon",
                                label = "RELOAD",
                                onClick = onReload,
                                isActive = state.isReloading,
                                accentColor = TacticalAmber,
                                size = (56f * hudScale).dp,
                                testTag = "game_reload_btn"
                            )
                            if (state.isReloading) {
                                CircularProgressIndicator(
                                    progress = { state.reloadProgress },
                                    modifier = Modifier.size((58f * hudScale).dp),
                                    color = TacticalAmber,
                                    strokeWidth = 3.5.dp,
                                    trackColor = Color.Transparent
                                )
                            }
                        }

                        // Large transparent multi-touch FIRE button
                        val fireSize = (80f * hudScale).dp
                        Box(
                            modifier = Modifier
                                .size(fireSize)
                                .clip(CircleShape)
                                .background(
                                    if (firePressed) Color(0xCC6C9D2F) else Color(0x77141013)
                                )
                                .border(2.5.dp, Color.White, CircleShape)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val pointerId = down.id
                                        down.consume()
                                        firePressed = true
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
                                        firePressed = false
                                        onFireEnd()
                                    }
                                }
                                .testTag("game_fire_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            FireBulletsIcon()
                        }
                    }
                }
            }

            // GAME OVER / MISSION COMPLETE OVERLAY (ads are allowed ONLY here — never during active gameplay!)
            if (state.isMissionComplete) {
                MissionCompleteOverlay(
                    state = state,
                    isRewardedAdReady = isRewardedAdReady,
                    onDoubleReward = onDoubleMissionReward,
                    onNextMission = onNextMission,
                    onHome = onBack,
                    onRemoveAdsClick = { onOpenModal(GameModal.COIN_STORE) }
                )
            }
        }
    }
}

@Composable
private fun MissionCompleteOverlay(
    state: GameUiState,
    isRewardedAdReady: Boolean,
    onDoubleReward: () -> Unit,
    onNextMission: () -> Unit,
    onHome: () -> Unit,
    onRemoveAdsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD6080D12))
            .testTag("game_over_overlay"),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xF0151F29))
                    .border(2.dp, CoinGold, RoundedCornerShape(22.dp))
                    .padding(horizontal = 28.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "MISSION ${state.currentMission} COMPLETE",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CoinGold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MissionStatColumn("SCORE", "${state.sessionScore}", Color.White)
                    MissionStatColumn("TARGETS", "${state.missionTargetsHit}/${state.missionTargetGoal}", TacticalCyan)
                    MissionStatColumn("MISSION BONUS", "+${state.missionBonusCoins}", OlivePlayGreen)
                    MissionStatColumn("TOTAL COINS", "+${state.sessionCoinsEarned}", CoinGold)
                }

                // Optional Rewarded Video Ad for 2x Mission Bonus
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (state.missionRewardDoubled) Color(0xFF28343E) else Color(0xFF1E5C2F)
                        )
                        .border(
                            1.5.dp,
                            if (state.missionRewardDoubled) Color(0x66FFFFFF) else CoinGold,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(enabled = !state.missionRewardDoubled) { onDoubleReward() }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("double_reward_ad_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            state.missionRewardDoubled -> "2x BONUS CLAIMED"
                            isRewardedAdReady -> "WATCH AD • 2x BONUS (+${state.missionBonusCoins} COINS)"
                            else -> "LOADING REWARDED AD..."
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = if (state.missionRewardDoubled) Color(0xFFB0BEC5) else Color.White
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF2A3642))
                            .border(1.5.dp, Color.White, RoundedCornerShape(14.dp))
                            .clickable(onClick = onHome)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 24.dp, vertical = 10.dp)
                            .testTag("game_over_home_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "HOME",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(OlivePlayGreen)
                            .border(1.5.dp, Color.White, RoundedCornerShape(14.dp))
                            .clickable(onClick = onNextMission)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 24.dp, vertical = 10.dp)
                            .testTag("game_over_next_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "NEXT MISSION",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Game Over screen AdMob banner (separate bottom bar, never during active play!)
        AdBannerStrip(
            visible = !state.progress.noAds,
            onRemoveAdsClick = onRemoveAdsClick
        )
    }
}

@Composable
private fun MissionStatColumn(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Color(0xFFB8C4CE)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor
        )
    }
}

@Composable
internal fun AmmoTripleIcon(color: Color) {
    Canvas(modifier = Modifier.size(width = 20.dp, height = 24.dp)) {
        for (i in 0..2) {
            val x = i * 7f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, 6f),
                size = Size(4.5f, 16f),
                cornerRadius = CornerRadius(2f, 2f),
                style = Stroke(width = 1.6f)
            )
            drawLine(color, Offset(x + 2.2f, 1f), Offset(x + 2.2f, 6f), strokeWidth = 2f)
        }
    }
}

@Composable
internal fun FireBulletsIcon() {
    Canvas(modifier = Modifier.size(54.dp)) {
        rotate(-42f) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            // Center large bullet
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cx - 5f, cy - 18f),
                size = Size(10f, 38f),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(width = 2.6f)
            )
            // Left smaller bullet
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cx - 17f, cy - 6f),
                size = Size(8f, 26f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 2.2f)
            )
            // Right medium bullet
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cx + 9f, cy - 14f),
                size = Size(8.5f, 30f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 2.2f)
            )
        }
    }
}
