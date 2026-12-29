package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.UnityAdsManager
import com.example.ads.findActivity
import com.example.firebase.AuthUiState
import com.example.model.AppScreen
import com.example.model.GameModal
import com.example.multiplayer.CloudGameViewModel
import com.example.multiplayer.MultiplayerMode
import com.example.ui.screens.AdRewardsPassOverlay
import com.example.ui.screens.AdminEventsOverlay
import com.example.ui.screens.ArModeScreen
import com.example.ui.screens.AuthDialogOverlay
import com.example.ui.screens.BotArenaOverlay
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.GyroAndAttachmentsOverlay
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LaunchAuthScreen
import com.example.ui.screens.LiveEventsOverlay
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.ModalRouter
import com.example.ui.screens.MultiplayerCombatOverlay
import com.example.ui.screens.MultiplayerLobbyOverlay
import com.example.ui.screens.ShopScreen
import com.example.ui.theme.StrikeGreen
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.launch

private enum class CloudOverlay {
    NONE,
    AUTH,
    MULTIPLAYER_LOBBY,
    LIVE_EVENTS,
    ADMIN_EVENTS,
    GYRO_AND_GEAR,
    AD_PASS,
    BOT_ARENA
}

@Composable
fun StrikeCamApp(
    vm: GameViewModel = viewModel(),
    cloudVm: CloudGameViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val cloud by cloudVm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val isRewardedAdReady by UnityAdsManager.isRewardedReady.collectAsStateWithLifecycle()
    var activeOverlay by remember { mutableStateOf(CloudOverlay.NONE) }
    var showSimulatedAdForPass by remember { mutableStateOf(false) }
    var simulatedAdPurposeCrate by remember { mutableStateOf(false) }

    val adFreeActive = state.progress.noAds || cloud.adPass.isAdFreeActive()
    val adFreeCountdown = cloud.adPass.formatCountdown()

    val latestArAim = remember { floatArrayOf(0f, 0f) }

    // Bind procedural sound feedback & per-bullet raycast callback for multiplayer combat
    LaunchedEffect(vm, cloudVm) {
        vm.bindShotFiredCallback { weaponId, isAr ->
            val cur = vm.uiState.value
            cloudVm.onLocalShotFired(
                weaponId = weaponId,
                yawDeg = if (isAr) latestArAim[0] else cur.cameraRotationY,
                pitchDeg = if (isAr) latestArAim[1] else cur.cameraRotationX,
                isArCombat = isAr
            )
        }
        cloudVm.bindAudioCallbacks(
            onHit = { isCrit, isElim ->
                if (isElim) vm.audioEngine.playEliminationChime()
                else vm.audioEngine.playTargetHit(isGold = isCrit)
            },
            onDamageTaken = {
                vm.audioEngine.playDamageTaken()
            },
            onGrenadePinPull = {
                vm.audioEngine.playGrenadePinPull()
            },
            onGrenadeExplosion = {
                vm.audioEngine.playGrenadeExplosion()
            },
            onMatchCoinsEarned = { coins ->
                vm.addCoins(coins)
            }
        )
        // Attempt silent Google Sign-In once at startup (returning players skip LaunchAuthScreen)
        cloudVm.authManager.trySilentSignIn(context)
    }

    val signedInUser = (cloud.authState as? AuthUiState.SignedIn)?.user
    val authBadgeLabel = when {
        signedInUser == null -> "SIGN IN"
        signedInUser.isGuest -> "${signedInUser.displayName.take(10).uppercase()} • GUEST"
        else -> signedInUser.displayName.take(10).uppercase()
    }

    val exitGameplayWithAd: () -> Unit = {
        UnityAdsManager.onMatchEnd(
            activity = activity,
            noAds = adFreeActive
        ) {
            vm.handleBackPressed()
        }
    }

    val nextMissionWithAd: () -> Unit = {
        UnityAdsManager.onEventComplete(
            activity = activity,
            noAds = adFreeActive
        ) {
            vm.startNextMission()
        }
    }

    val watchRewardedAd: () -> Unit = {
        UnityAdsManager.showRewarded(
            activity = activity,
            onRewardEarned = {
                vm.addCoins(100)
                vm.showToast("+100 Virtual Coins earned!")
            },
            onUnavailable = {
                vm.showToast("Rewarded ad loading... try again shortly")
            }
        )
    }

    val watchDoubleRewardAd: () -> Unit = {
        UnityAdsManager.showRewarded(
            activity = activity,
            onRewardEarned = {
                vm.doubleMissionReward()
            },
            onUnavailable = {
                vm.showToast("Rewarded ad loading... try again shortly")
            }
        )
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        vm.onCameraPermissionResult(granted)
    }

    BackHandler(enabled = activeOverlay != CloudOverlay.NONE) {
        activeOverlay = CloudOverlay.NONE
    }

    BackHandler(enabled = activeOverlay == CloudOverlay.NONE && state.currentScreen != AppScreen.MAIN_MENU && state.currentScreen != AppScreen.LOADING) {
        if (state.currentScreen == AppScreen.GAMEPLAY) {
            exitGameplayWithAd()
        } else {
            vm.handleBackPressed()
        }
    }

    // Key the active content tree by signed-in UID (Google or Guest) so switching accounts cleanly resets scoped UI state
    key(signedInUser?.uid ?: "signed_out") {
        Box(modifier = Modifier.fillMaxSize()) {
            // Standalone full-screen Launch Auth screen before Main Menu/Lobby for signed-out players
            if (state.currentScreen != AppScreen.LOADING && signedInUser == null) {
                LaunchAuthScreen(
                    authState = cloud.authState,
                    onContinueWithGoogle = {
                        scope.launch {
                            cloudVm.authManager.signInWithGoogle(context)
                                .onSuccess { vm.showToast("Welcome, ${it.displayName}!") }
                        }
                    },
                    onPlayAsGuest = {
                        cloudVm.enterGuestMode()
                    }
                )
            } else {
            AnimatedContent(
                targetState = state.currentScreen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screenTransition"
            ) { screen ->
                when (screen) {
                    AppScreen.LOADING -> LoadingScreen(progress = state.loadingProgress)

                    AppScreen.MAIN_MENU -> MainMenuScreen(
                        state = state,
                        onPlayClick = { vm.navigateTo(AppScreen.HOME) },
                        onOpenModal = vm::openModal,
                        onOpenMultiplayer = { activeOverlay = CloudOverlay.MULTIPLAYER_LOBBY },
                        adFreeActive = adFreeActive
                    )

                    AppScreen.HOME -> HomeScreen(
                        state = state,
                        onNavigate = { target ->
                            if (target == AppScreen.GAMEPLAY || target == AppScreen.AR_MODE) {
                                UnityAdsManager.onMatchStart()
                            }
                            vm.navigateTo(target)
                        },
                        onOpenModal = vm::openModal,
                        onBack = vm::handleBackPressed,
                        onOpenMultiplayer = { activeOverlay = CloudOverlay.MULTIPLAYER_LOBBY },
                        onOpenLiveEvents = { activeOverlay = CloudOverlay.LIVE_EVENTS },
                        onOpenGyroSettings = { activeOverlay = CloudOverlay.GYRO_AND_GEAR },
                        onOpenAuth = { activeOverlay = CloudOverlay.AUTH },
                        onOpenAdPass = { activeOverlay = CloudOverlay.AD_PASS },
                        onOpenBotArena = { activeOverlay = CloudOverlay.BOT_ARENA },
                        adFreeCountdownLabel = adFreeCountdown,
                        adFreeActive = adFreeActive,
                        authBadgeLabel = authBadgeLabel,
                        equippedAttachments = cloud.equippedAttachments
                    )

                    AppScreen.SHOP -> ShopScreen(
                        state = state,
                        onBack = vm::handleBackPressed,
                        onOpenCoinStore = { vm.openModal(GameModal.COIN_STORE) },
                        onSelectCategory = vm::selectShopCategory,
                        onSetTab = vm::setShopTab,
                        onCycleWeapon = vm::cycleShopWeapon,
                        onSelectSkin = vm::selectShopSkin,
                        onEquipOrBuyWeapon = vm::equipOrBuyWeapon,
                        onEquipOrBuySkin = vm::equipOrBuySkin
                    )

                    AppScreen.GAMEPLAY -> {
                        val shakeA = cloud.explosionShakeAlpha
                        val shakeX = if (shakeA > 0.01f) sin(shakeA * 46f) * shakeA * 14f else 0f
                        val shakeY = if (shakeA > 0.01f) sin(shakeA * 62f + 1.1f) * shakeA * 10f else 0f
                        GameplayScreen(
                            state = state,
                            modifier = Modifier.graphicsLayer {
                                translationX = shakeX
                                translationY = shakeY
                            },
                            hasCameraPermission = hasCameraPermission,
                            onRequestCameraPermission = {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            onCameraError = vm::onCameraUnavailable,
                            onBack = exitGameplayWithAd,
                            onOpenArMode = { vm.navigateTo(AppScreen.AR_MODE) },
                            onOpenModal = vm::openModal,
                            onLookDrag = vm::onLookDrag,
                            onMobileTouchAim = { dx, dy ->
                                val isAds = state.isAiming || state.isScopeActive
                                vm.onMobileTouchAim(
                                    dx * cloud.aimSettings.effectiveTouchSensX(isAds),
                                    dy * cloud.aimSettings.effectiveTouchSensY(isAds)
                                )
                            },
                            onFireStart = { vm.startFiring() },
                            onFireEnd = vm::stopAutoFire,
                            onReload = vm::reload,
                            onToggleAim = vm::toggleAim,
                            onToggleScope = vm::toggleScope,
                            onSelectScopeZoom = vm::setScopeZoom,
                            onActivateSpecial = vm::activateSpecialAbility,
                            onSwitchWeapon = vm::switchWeaponCycle,
                            onToggleCamera = vm::toggleCameraBackground,
                            onMoveJoystick = vm::setMoveJoystick,
                            onJump = vm::jump,
                            onToggleCrouch = vm::toggleCrouch,
                            onToggleSprint = vm::toggleSprint,
                            onGyroAim = vm::onGyroAim,
                            onNextMission = nextMissionWithAd,
                            onDoubleMissionReward = watchDoubleRewardAd,
                            isRewardedAdReady = isRewardedAdReady,
                            equippedAttachments = cloud.equippedAttachments,
                            aimSettings = cloud.aimSettings,
                            gyroRecenterNonce = cloud.gyroRecenterNonce,
                            overlayContent = { yaw, pitch ->
                                MultiplayerCombatOverlay(
                                    cloud = cloud,
                                    localYawDeg = yaw,
                                    localPitchDeg = pitch,
                                    onThrowGrenade = { cloudVm.throwGrenade(yaw, pitch) },
                                    onAlignArSpace = { cloudVm.alignArSpace(yaw, pitch) },
                                    onRecenterOpponent = { cloudVm.recenterOpponent(yaw, pitch) },
                                    onQuickChat = { msg ->
                                        vm.audioEngine.playUiClick()
                                        cloudVm.sendQuickChatEmote(msg)
                                    },
                                    onToggleHitDebug = cloudVm::toggleHitDebugOverlay,
                                    onUiClick = { vm.audioEngine.playUiClick() },
                                    onRematch = {
                                        UnityAdsManager.onRematchReady()
                                        cloudVm.startMatchOrRematch(isRematch = true)
                                    },
                                    onLeaveMatch = {
                                        cloudVm.dismissMvpSummary()
                                        cloudVm.leaveRoom()
                                        exitGameplayWithAd()
                                    },
                                    showArCalibrationPrompt = false
                                )
                            }
                        )
                    }

                    AppScreen.AR_MODE -> {
                        val shakeA = cloud.explosionShakeAlpha
                        val shakeX = if (shakeA > 0.01f) sin(shakeA * 46f) * shakeA * 14f else 0f
                        val shakeY = if (shakeA > 0.01f) sin(shakeA * 62f + 1.1f) * shakeA * 10f else 0f
                        ArModeScreen(
                            state = state,
                            modifier = Modifier.graphicsLayer {
                                translationX = shakeX
                                translationY = shakeY
                            },
                            hasCameraPermission = hasCameraPermission,
                            onRequestCameraPermission = {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            onCameraError = vm::onCameraUnavailable,
                            onBack = vm::handleBackPressed,
                            onToggleArOnOff = vm::toggleArOnOff,
                            onToggleHand = vm::toggleArHand,
                            onAdjustScale = vm::adjustArScale,
                            onDragObject = { dx, dy, rot ->
                                vm.dragArObject(
                                    dx * cloud.aimSettings.effectiveArSensX(),
                                    dy * cloud.aimSettings.effectiveArSensY(),
                                    rot
                                )
                            },
                            onRecenter = vm::recenterArObject,
                            onResetRotation = vm::resetArRotation,
                            onResetPosition = vm::resetArPosition,
                            onSwitchWeapon = vm::switchWeaponCycle,
                            onFireStart = { vm.startArFiring() },
                            onFireEnd = vm::stopAutoFire,
                            onReload = vm::reload,
                            onEffectiveAimChanged = { yaw, pitch ->
                                latestArAim[0] = yaw
                                latestArAim[1] = pitch
                            },
                            equippedAttachments = cloud.equippedAttachments,
                            overlayContent = { yaw, pitch ->
                                MultiplayerCombatOverlay(
                                    cloud = cloud,
                                    localYawDeg = yaw,
                                    localPitchDeg = pitch,
                                    onThrowGrenade = { cloudVm.throwGrenade(yaw, pitch) },
                                    onAlignArSpace = { cloudVm.alignArSpace(yaw, pitch) },
                                    onRecenterOpponent = { cloudVm.recenterOpponent(yaw, pitch) },
                                    onQuickChat = { msg ->
                                        vm.audioEngine.playUiClick()
                                        cloudVm.sendQuickChatEmote(msg)
                                    },
                                    onToggleHitDebug = cloudVm::toggleHitDebugOverlay,
                                    onUiClick = { vm.audioEngine.playUiClick() },
                                    onRematch = {
                                        UnityAdsManager.onRematchReady()
                                        cloudVm.startMatchOrRematch(isRematch = true)
                                    },
                                    onLeaveMatch = {
                                        cloudVm.dismissMvpSummary()
                                        cloudVm.leaveRoom()
                                        vm.handleBackPressed()
                                    },
                                    showArCalibrationPrompt = true
                                )
                            }
                        )
                    }
                }
            }

            // Shared Existing Modals
            ModalRouter(
                state = state,
                achievementValue = { id -> vm.achievementProgressValue(id, state) },
                onDismiss = vm::closeModal,
                onClaimDaily = vm::claimDailyReward,
                onClaimGift = vm::claimGiftBox,
                onBuyPack = vm::purchaseCoinPackDemo,
                onUnlockNoAds = vm::unlockNoAdsWithCoins,
                onClaimAchievement = vm::claimAchievementReward,
                onSelectEnv = vm::updateEnvironment,
                onSoundToggle = vm::updateSoundEnabled,
                onVolumeChange = vm::updateSoundVolume,
                onHapticsToggle = vm::updateHapticsEnabled,
                onSensitivityChange = vm::updateSensitivity,
                onGraphicsChange = vm::updateGraphicsQuality,
                onUpdateCallsign = vm::updateCallsign,
                onResetProgress = vm::resetAllProgress,
                onLaunchMode = vm::launchMode,
                onSelectWeapon = vm::selectWeaponDirectly,
                onGripOffsetXChange = vm::updateGripOffsetX,
                onGripOffsetYChange = vm::updateGripOffsetY,
                onGripRotationChange = vm::updateGripRotationDeg,
                onResetGrip = vm::resetGripAlignment,
                onWatchRewardedAd = watchRewardedAd,
                isRewardedAdReady = isRewardedAdReady,
                onGyroToggle = vm::setGyroEnabled,
                onGyroSensitivityChange = vm::setGyroSensitivity,
                onHudOpacityChange = vm::setHudOpacity,
                onHudScaleChange = vm::setHudScale,
                onMovementControlsToggle = vm::setShowMovementControls,
                eventLeaderboard = cloud.eventLeaderboard,
                activeEventTitle = cloud.activeEvents.firstOrNull { it.id == cloud.selectedEventId }?.title
                    ?: cloud.activeEvents.firstOrNull()?.title.orEmpty(),
                onOpenLiveEvents = {
                    vm.closeModal()
                    activeOverlay = CloudOverlay.LIVE_EVENTS
                }
            )

            // Cloud & Upgrade Overlays
            when (activeOverlay) {
                CloudOverlay.AUTH -> AuthDialogOverlay(
                    authState = cloud.authState,
                    friends = cloud.friends,
                    onContinueWithGoogle = {
                        scope.launch {
                            cloudVm.authManager.signInWithGoogle(context)
                                .onSuccess {
                                    vm.showToast("Linked & signed in as ${it.displayName}")
                                    activeOverlay = CloudOverlay.NONE
                                }
                        }
                    },
                    onPlayAsGuest = {
                        cloudVm.enterGuestMode()
                        activeOverlay = CloudOverlay.NONE
                    },
                    onAddFriend = cloudVm::addFriendByShortId,
                    onRemoveFriend = cloudVm::removeFriend,
                    onSignOut = {
                        scope.launch {
                            cloudVm.safeSignOut()
                            vm.showToast("Signed out")
                            activeOverlay = CloudOverlay.NONE
                        }
                    },
                    onDismiss = { activeOverlay = CloudOverlay.NONE }
                )

                CloudOverlay.MULTIPLAYER_LOBBY -> MultiplayerLobbyOverlay(
                    cloud = cloud,
                    equippedWeaponId = state.equippedWeapon.id,
                    equippedSkinId = state.equippedSkin.id,
                    onCreateRoom = { mode: MultiplayerMode ->
                        cloudVm.createRoom(mode, state.equippedWeapon.id, state.equippedSkin.id)
                    },
                    onJoinRoom = { code ->
                        cloudVm.joinRoom(code, state.equippedWeapon.id, state.equippedSkin.id)
                    },
                    onToggleReady = cloudVm::toggleReady,
                    onStartMatch = { rematch ->
                        if (rematch) UnityAdsManager.onRematchReady()
                        cloudVm.startMatchOrRematch(rematch)
                    },
                    onLeaveRoom = cloudVm::leaveRoom,
                    onEnterArCombat = {
                        activeOverlay = CloudOverlay.NONE
                        UnityAdsManager.onMatchStart()
                        vm.navigateTo(AppScreen.AR_MODE)
                    },
                    onEnterArenaCombat = {
                        activeOverlay = CloudOverlay.NONE
                        UnityAdsManager.onMatchStart()
                        vm.navigateTo(AppScreen.GAMEPLAY)
                    },
                    onOpenAuth = { activeOverlay = CloudOverlay.AUTH },
                    onClose = { activeOverlay = CloudOverlay.NONE }
                )

                CloudOverlay.LIVE_EVENTS -> LiveEventsOverlay(
                    cloud = cloud,
                    onSelectEvent = cloudVm::selectEventForLeaderboard,
                    onPlayEventMultiplayer = { activeOverlay = CloudOverlay.MULTIPLAYER_LOBBY },
                    onOpenAdminPanel = {
                        if (cloud.isAdmin) {
                            cloudVm.refreshAdminRooms()
                            activeOverlay = CloudOverlay.ADMIN_EVENTS
                        }
                    },
                    onClose = { activeOverlay = CloudOverlay.NONE }
                )

                CloudOverlay.ADMIN_EVENTS -> {
                    if (cloud.isAdmin) {
                        AdminEventsOverlay(
                            cloud = cloud,
                            onSaveEvent = cloudVm::saveAdminEvent,
                            onToggleActive = cloudVm::toggleAdminEvent,
                            onDeleteEvent = cloudVm::deleteAdminEvent,
                            onResetLeaderboard = cloudVm::resetAdminLeaderboard,
                            onRefreshRooms = cloudVm::refreshAdminRooms,
                            onCloseRoom = cloudVm::forceCloseAdminRoom,
                            onClose = { activeOverlay = CloudOverlay.LIVE_EVENTS }
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            activeOverlay = CloudOverlay.LIVE_EVENTS
                        }
                    }
                }

                CloudOverlay.GYRO_AND_GEAR -> GyroAndAttachmentsOverlay(
                    aimSettings = cloud.aimSettings,
                    equippedAttachments = cloud.equippedAttachments,
                    onUpdateSettings = { updated ->
                        cloudVm.updateAimSettings(
                            updated,
                            state.progress.soundVolume,
                            state.progress.soundEnabled,
                            state.progress.hapticsEnabled,
                            state.progress.graphicsQuality
                        )
                    },
                    onRecenterGyro = cloudVm::recenterGyro,
                    onResetDefaults = {
                        cloudVm.resetAimSettingsToDefaults(
                            state.progress.soundVolume,
                            state.progress.soundEnabled,
                            state.progress.hapticsEnabled,
                            state.progress.graphicsQuality
                        )
                    },
                    onRecalibrateAr = {
                        vm.recenterArObject()
                        cloudVm.recenterOpponent(state.arYawDeg, state.arPitchDeg)
                        vm.showToast("AR anchor realigned")
                    },
                    onToggleAttachment = cloudVm::toggleAttachment,
                    onOpenAccount = { activeOverlay = CloudOverlay.AUTH },
                    accountLabel = when {
                        signedInUser == null -> "GOOGLE SIGN IN"
                        signedInUser.isGuest -> "PROFILE / LINK"
                        else -> "PROFILE / SWITCH"
                    },
                    isGuestAccount = signedInUser?.isGuest == true,
                    shortPlayerUid = signedInUser?.shortPlayerUid.orEmpty(),
                    onClose = { activeOverlay = CloudOverlay.NONE }
                )

                CloudOverlay.AD_PASS -> AdRewardsPassOverlay(
                    adPass = cloud.adPass,
                    daily = cloud.daily,
                    isRewardedAdReady = isRewardedAdReady,
                    showSimulatedTestAdPlayer = showSimulatedAdForPass,
                    onWatchAdForPass = {
                        UnityAdsManager.showRewarded(
                            activity = activity,
                            onRewardEarned = {
                                cloudVm.recordRewardedAdForPass()
                                vm.addCoins(50)
                            },
                            onUnavailable = {
                                if (com.example.BuildConfig.DEBUG) {
                                    simulatedAdPurposeCrate = false
                                    showSimulatedAdForPass = true
                                } else {
                                    vm.showToast("Rewarded ad loading... try again shortly")
                                }
                            }
                        )
                    },
                    onSimulatedTestAdComplete = {
                        showSimulatedAdForPass = false
                        if (simulatedAdPurposeCrate) {
                            cloudVm.spinAdCrate()
                        } else {
                            cloudVm.recordRewardedAdForPass()
                            vm.addCoins(50)
                        }
                    },
                    onCancelSimulatedTestAd = { showSimulatedAdForPass = false },
                    onClaimTier = cloudVm::claimAdFreeTier,
                    onClaimMilestone = { m -> cloudVm.claimAdMilestone(m) { coins -> vm.addCoins(coins) } },
                    onClaimMission = cloudVm::claimDailyMission,
                    onSpinFreeCrate = cloudVm::spinFreeCrate,
                    onSpinAdCrate = {
                        UnityAdsManager.showRewarded(
                            activity = activity,
                            onRewardEarned = { cloudVm.spinAdCrate() },
                            onUnavailable = {
                                if (com.example.BuildConfig.DEBUG) {
                                    simulatedAdPurposeCrate = true
                                    showSimulatedAdForPass = true
                                } else {
                                    vm.showToast("Rewarded ad loading... try again shortly")
                                }
                            }
                        )
                    },
                    onEquipReticle = cloudVm::equipReticle,
                    onEquipHitColor = cloudVm::equipHitColor,
                    onClose = { activeOverlay = CloudOverlay.NONE }
                )

                CloudOverlay.BOT_ARENA -> BotArenaOverlay(
                    weaponName = state.equippedWeapon.name,
                    baseDamage = state.equippedWeapon.power,
                    onBotEliminated = cloudVm::onBotEliminated,
                    onGrenadeThrown = cloudVm::onBotGrenadeThrown,
                    onClose = { activeOverlay = CloudOverlay.NONE }
                )

                CloudOverlay.NONE -> Unit
            }

            // Floating Toast Notification (supports both local VM & cloud status notices)
            val toastText = state.toastMessage ?: cloud.statusNotice
            AnimatedVisibility(
                visible = toastText != null,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xEB0D151D),
                    border = BorderStroke(1.5.dp, if (state.toastMessage != null) StrikeGreen else TacticalCyan)
                ) {
                    Text(
                        text = toastText ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }
            }
        }
    }
}
