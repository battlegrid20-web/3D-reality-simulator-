package com.example.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TacticalAudioEngine
import com.example.data.GameRepository
import com.example.data.PlayerProgressEntity
import com.example.data.StrikeCamDatabase
import com.example.model.AppScreen
import com.example.model.BulletProjectile
import com.example.model.CoinPack
import com.example.model.EnvironmentMap
import com.example.model.GameCatalog
import com.example.model.GameModal
import com.example.model.GameMode
import com.example.model.GraphicsQuality
import com.example.model.HandAnimState
import com.example.model.HitPopup
import com.example.model.HudTarget
import com.example.model.LeaderboardRow
import com.example.model.ShellCasing
import com.example.model.SkinId
import com.example.model.SmokePuff
import com.example.model.WeaponCategory
import com.example.model.WeaponSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class GameUiState(
    val currentScreen: AppScreen = AppScreen.LOADING,
    val previousScreen: AppScreen = AppScreen.MAIN_MENU,
    val activeModal: GameModal = GameModal.NONE,
    val loadingProgress: Float = 0f,
    val progress: PlayerProgressEntity = PlayerProgressEntity(),
    val unlockedWeapons: Set<String> = setOf("m9_tac"),
    val unlockedSkins: Set<String> = setOf("default"),
    val claimedAchievements: Set<String> = emptySet(),
    val leaderboard: List<LeaderboardRow> = GameCatalog.starterLeaderboard,
    // Shop state
    val shopCategory: WeaponCategory = WeaponCategory.ALL,
    val shopSelectedWeaponId: String = "m9_tac",
    val shopSelectedSkinId: SkinId = SkinId.DEFAULT,
    val shopTabIndex: Int = 0, // 0 = WEAPONS, 1 = SKINS
    // Gameplay runtime state
    val activeGameMode: GameMode = GameMode.STANDARD,
    val ammoInMag: Int = 15,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val isAiming: Boolean = false,
    val isScopeActive: Boolean = false,
    val scopeZoomSelected: Float = 2.0f, // Adjustable 2x / 4x / 6x / 8x / 10x sniper zoom
    val currentFov: Float = 60f, // ScopeZoom: normalFOV = 60f, 10x = 6f
    val isCameraBgActive: Boolean = false,
    val cameraPermissionDenied: Boolean = false,
    val isSpecialActive: Boolean = false,
    val specialCooldownFrac: Float = 0f, // 1f = on cooldown, 0f = ready
    val specialActiveSecs: Float = 0f,
    val recoilProgress: Float = 0f,
    val recoilAngleDeg: Float = 0f,
    val muzzleFlashAlpha: Float = 0f,
    val switchDropProgress: Float = 0f,
    val handAnimState: HandAnimState = HandAnimState.IDLE,
    val handBreathPhase: Float = 0f,
    // FPSWeaponGrip + WeaponGripFix socket offsets: default (0.02, -0.03, 0.08)
    val gripOffsetX: Float = 2f,
    val gripOffsetY: Float = -3f,
    val gripRotationDeg: Float = 0f,
    val crosshairSpread: Float = 0f,
    val hitMarkerAlpha: Float = 0f,
    val sessionScore: Int = 0,
    val sessionCombo: Int = 0,
    val sessionCoinsEarned: Int = 0,
    // Mission / Game Over state
    val currentMission: Int = 1,
    val missionTargetsHit: Int = 0,
    val missionTargetGoal: Int = 5,
    val missionBonusCoins: Int = 0,
    val isMissionComplete: Boolean = false,
    val missionRewardDoubled: Boolean = false,
    val targets: List<HudTarget> = emptyList(),
    val shells: List<ShellCasing> = emptyList(),
    val smokePuffs: List<SmokePuff> = emptyList(),
    val bullets: List<BulletProjectile> = emptyList(),
    val hitPopups: List<HitPopup> = emptyList(),
    // Camera aim look offset & MobileTouchAim 360-degree horizontal rotation (rotationX clamped -80..80)
    val lookOffsetX: Float = 0f,
    val lookOffsetY: Float = 0f,
    val cameraRotationX: Float = 0f,
    val cameraRotationY: Float = 0f, // 0..360 deg full horizontal spin
    val cameraRecoilKickX: Float = 0f, // PistolFire: -2 deg camera pitch kick per shot
    val touchAimSensitivity: Float = 0.15f,
    // Character Movement (Joystick, Jump, Crouch, Sprint)
    val moveInputX: Float = 0f,
    val moveInputY: Float = 0f,
    val playerPosX: Float = 0f,      // -1.0..1.0 strafe position
    val playerPosZ: Float = 0f,      // -0.6..0.9 forward/back position
    val playerHeightY: Float = 0f,   // jump height (meters)
    val verticalVelocity: Float = 0f,
    val isGrounded: Boolean = true,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val walkBobPhase: Float = 0f,
    val moveMagnitude: Float = 0f,
    val jumpLandDip: Float = 0f,
    // Optional Gyroscope Aim Settings
    val gyroEnabled: Boolean = false,
    val gyroSensitivity: Float = 1.0f,
    // Adjustable HUD Layout Settings
    val hudOpacity: Float = 0.72f,
    val hudScale: Float = 1.0f,
    val showMovementControls: Boolean = true,
    // AR mode state
    val arEnabled: Boolean = true,
    val arShowHand: Boolean = true,
    val arScale: Float = 1.0f,
    val arYawDeg: Float = -24f,
    val arPitchDeg: Float = 4f,
    val arPosX: Float = 0f,
    val arPosY: Float = 0.04f,
    val arCoreSupported: Boolean = false,
    val arNotice: String? = null,
    // Toast banner
    val toastMessage: String? = null
) {
    val equippedWeapon: WeaponSpec get() = GameCatalog.weaponById(progress.equippedWeaponId)
    val equippedSkin: SkinId get() = GameCatalog.skinById(progress.equippedSkinId)
    val selectedEnv: EnvironmentMap get() = GameCatalog.envById(progress.selectedEnvId)
    val graphicsQuality: GraphicsQuality
        get() = GraphicsQuality.entries.firstOrNull { it.name == progress.graphicsQuality } ?: GraphicsQuality.HIGH
    val canClaimDaily: Boolean
        get() = (System.currentTimeMillis() / 86_400_000L) > progress.lastDailyClaimEpochDay
    val giftCooldownRemainingSec: Int
        get() {
            val elapsed = System.currentTimeMillis() - progress.lastGiftClaimMs
            val interval = 180_000L // 3 minutes gift crate cooldown
            return ((interval - elapsed).coerceAtLeast(0L) / 1000L).toInt()
        }
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = StrikeCamDatabase.getInstance(application)
    private val repository = GameRepository(db.dao())
    val audioEngine = TacticalAudioEngine(application)

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var lastShotTimeMs = 0L
    private var nextParticleId = 1L
    private var particleLoopJob: Job? = null
    private var reloadJob: Job? = null
    private var autoFireJob: Job? = null
    private var specialJob: Job? = null
    private var toastJob: Job? = null
    private var onShotFiredCallback: ((weaponId: String, isAr: Boolean) -> Unit)? = null

    fun bindShotFiredCallback(cb: (weaponId: String, isAr: Boolean) -> Unit) {
        onShotFiredCallback = cb
    }

    init {
        val arSupported = detectArCoreCapability(application)
        _uiState.update { it.copy(arCoreSupported = arSupported) }

        viewModelScope.launch {
            repository.ensureSeeded()
            combine(
                repository.progress,
                repository.unlockedWeapons,
                repository.unlockedSkins,
                repository.claimedAchievements,
                repository.leaderboard
            ) { prog, weapons, skins, claimed, lb ->
                audioEngine.soundEnabled = prog.soundEnabled
                audioEngine.volume = prog.soundVolume
                audioEngine.hapticsEnabled = prog.hapticsEnabled

                val rows = lb.mapIndexed { idx, e ->
                    LeaderboardRow(idx + 1, e.callsign, e.score, e.weaponName, e.isPlayer)
                }
                Triple(prog, Pair(weapons, skins), Pair(claimed, rows))
            }.collect { (prog, unlocks, achLb) ->
                _uiState.update { state ->
                    state.copy(
                        progress = prog,
                        unlockedWeapons = unlocks.first,
                        unlockedSkins = unlocks.second,
                        claimedAchievements = achLb.first,
                        leaderboard = achLb.second.ifEmpty { GameCatalog.starterLeaderboard },
                        ammoInMag = if (state.currentScreen == AppScreen.LOADING) {
                            GameCatalog.weaponById(prog.equippedWeaponId).magSize
                        } else state.ammoInMag
                    )
                }
            }
        }

        startLoadingSequence()
        startGameLoop()
    }

    private fun detectArCoreCapability(app: Application): Boolean {
        return try {
            app.packageManager.getPackageInfo("com.google.ar.core", PackageManager.GET_ACTIVITIES)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun startLoadingSequence() {
        viewModelScope.launch {
            var p = 0f
            while (p < 1f) {
                delay(45L)
                p = (p + 0.032f).coerceAtMost(1f)
                _uiState.update { it.copy(loadingProgress = p) }
            }
            delay(180L)
            _uiState.update {
                it.copy(currentScreen = AppScreen.MAIN_MENU, previousScreen = AppScreen.MAIN_MENU)
            }
        }
    }

    private fun startGameLoop() {
        particleLoopJob?.cancel()
        particleLoopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                delay(16L) // Target 60 FPS smooth physics, animations, and recoil recovery
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs
                _uiState.update { st ->
                    val newRecoil = (st.recoilProgress - dt * 6.2f).coerceAtLeast(0f)
                    val lerpFactor = (dt * 9f).coerceIn(0f, 1f)
                    val newRecoilDeg = st.recoilAngleDeg * (1f - lerpFactor)
                    val newCamKick = st.cameraRecoilKickX * (1f - (dt * 8.2f).coerceIn(0f, 1f))
                    val newFlash = (st.muzzleFlashAlpha - dt * 12f).coerceAtLeast(0f)
                    val newSpread = (st.crosshairSpread - dt * 3.8f).coerceAtLeast(0f)
                    val newHit = (st.hitMarkerAlpha - dt * 3.8f).coerceAtLeast(0f)
                    val newSwitch = (st.switchDropProgress - dt * 4.8f).coerceAtLeast(0f)
                    val targetFov = when {
                        st.isScopeActive -> (60f / st.scopeZoomSelected.coerceIn(1.4f, 10f)).coerceIn(6f, 38f)
                        st.isAiming -> 48f
                        st.isSprinting && st.moveMagnitude > 0.2f -> 66f
                        else -> 60f
                    }
                    val fovLerp = (dt * 11f).coerceIn(0f, 1f)
                    val newFov = st.currentFov + (targetFov - st.currentFov) * fovLerp
                    val newBreath = (st.handBreathPhase + dt * 2.1f) % (2f * PI.toFloat())
                    val newHandState = when {
                        st.isReloading -> HandAnimState.RELOAD
                        newRecoil > 0.12f -> HandAnimState.FIRE
                        else -> HandAnimState.IDLE
                    }

                    // Smooth character movement (forward/backward/strafe + sprint/crouch speed)
                    val mag = hypot(st.moveInputX, st.moveInputY).coerceIn(0f, 1f)
                    val activeSprint = st.isSprinting && !st.isCrouching && !st.isAiming && mag > 0.25f
                    val speed = when {
                        activeSprint -> 1.85f
                        st.isCrouching -> 0.58f
                        else -> 1.05f
                    }
                    val nextPosX = (st.playerPosX + st.moveInputX * speed * dt).coerceIn(-1.0f, 1.0f)
                    val nextPosZ = (st.playerPosZ + st.moveInputY * speed * dt).coerceIn(-0.6f, 0.9f)
                    val bobRate = if (activeSprint) 11.5f else 7.4f
                    val nextBob = if (mag > 0.08f && st.isGrounded) {
                        (st.walkBobPhase + dt * bobRate * mag) % (4f * PI.toFloat())
                    } else st.walkBobPhase

                    // Jump gravity & landing inertia physics
                    var nextHeight = st.playerHeightY
                    var nextVel = st.verticalVelocity
                    var nextGrounded = st.isGrounded
                    var nextLandDip = st.jumpLandDip * (1f - (dt * 8.5f).coerceIn(0f, 1f))
                    if (!st.isGrounded || st.verticalVelocity != 0f) {
                        nextVel -= 14.5f * dt
                        nextHeight += nextVel * dt
                        if (nextHeight <= 0f) {
                            nextHeight = 0f
                            nextVel = 0f
                            nextGrounded = true
                            nextLandDip = 0.055f
                        }
                    }

                    val updatedShells = st.shells.mapNotNull { c ->
                        val age = c.age + dt
                        if (age > 1.15f) null
                        else c.copy(
                            x = c.x + c.vx * dt,
                            y = c.y + c.vy * dt,
                            vy = c.vy + 2.8f * dt,
                            rotation = c.rotation + c.vRot * dt,
                            alpha = (1f - age / 1.15f).coerceIn(0f, 1f),
                            age = age
                        )
                    }

                    val updatedSmoke = st.smokePuffs.mapNotNull { s ->
                        val a = s.alpha - dt * 1.15f
                        if (a <= 0.02f) null
                        else s.copy(
                            x = s.x + s.vx * dt,
                            y = s.y + s.vy * dt,
                            radius = s.radius + dt * 2.2f,
                            alpha = a
                        )
                    }

                    val updatedBullets = st.bullets.mapNotNull { b ->
                        val age = b.age + dt
                        if (age > 0.42f) null
                        else b.copy(
                            dist = b.dist + b.speed * dt,
                            alpha = (1f - age / 0.42f).coerceIn(0f, 1f),
                            age = age
                        )
                    }

                    val updatedPopups = st.hitPopups.mapNotNull { h ->
                        val age = h.age + dt
                        if (age > 0.85f) null else h.copy(age = age, normY = h.normY - dt * 0.08f)
                    }

                    val now = System.currentTimeMillis()
                    val movedTargets = if (st.currentScreen == AppScreen.GAMEPLAY) {
                        val speedScale = if (st.isSpecialActive) 0.35f else 1.0f
                        val active = st.targets.map { t ->
                            if (t.driftSpeed == 0f) t
                            else {
                                val phase = t.driftPhase + dt * t.driftSpeed * speedScale
                                val nx = (t.normX + sin(phase.toDouble()).toFloat() * 0.0018f).coerceIn(0.24f, 0.76f)
                                t.copy(normX = nx, driftPhase = phase)
                            }
                        }
                        if (active.size < maxTargetsForMode(st.activeGameMode) && Random.nextFloat() < 0.024f) {
                            active + spawnTarget(st.activeGameMode, now)
                        } else active
                    } else st.targets

                    st.copy(
                        recoilProgress = newRecoil,
                        recoilAngleDeg = if (newRecoilDeg < 0.05f) 0f else newRecoilDeg,
                        cameraRecoilKickX = if (abs(newCamKick) < 0.04f) 0f else newCamKick,
                        muzzleFlashAlpha = newFlash,
                        crosshairSpread = newSpread,
                        hitMarkerAlpha = newHit,
                        switchDropProgress = newSwitch,
                        currentFov = newFov,
                        handAnimState = newHandState,
                        handBreathPhase = newBreath,
                        playerPosX = nextPosX,
                        playerPosZ = nextPosZ,
                        playerHeightY = nextHeight,
                        verticalVelocity = nextVel,
                        isGrounded = nextGrounded,
                        isSprinting = activeSprint,
                        walkBobPhase = nextBob,
                        moveMagnitude = st.moveMagnitude + (mag - st.moveMagnitude) * (dt * 12f).coerceIn(0f, 1f),
                        jumpLandDip = if (nextLandDip < 0.001f) 0f else nextLandDip,
                        shells = updatedShells,
                        smokePuffs = updatedSmoke,
                        bullets = updatedBullets,
                        hitPopups = updatedPopups,
                        targets = movedTargets
                    )
                }
            }
        }
    }

    private fun maxTargetsForMode(mode: GameMode): Int = when (mode) {
        GameMode.BLITZ -> 5
        GameMode.SNIPER_DUEL -> 3
        else -> 4
    }

    private fun missionGoalFor(mission: Int): Int = (4 + mission).coerceIn(5, 10)

    private fun spawnTarget(mode: GameMode, now: Long): HudTarget {
        val isGold = Random.nextFloat() < (if (mode == GameMode.BLITZ) 0.32f else 0.18f)
        val size = when (mode) {
            GameMode.SNIPER_DUEL -> Random.nextFloat() * 14f + 30f
            GameMode.BLITZ -> Random.nextFloat() * 16f + 38f
            else -> Random.nextFloat() * 18f + 42f
        }
        return HudTarget(
            id = nextParticleId++,
            normX = Random.nextFloat() * 0.44f + 0.28f,
            normY = Random.nextFloat() * 0.30f + 0.25f,
            sizeDp = size,
            isGold = isGold,
            spawnTimeMs = now,
            driftSpeed = if (mode == GameMode.BLITZ || mode == GameMode.NIGHT_OPS) (Random.nextFloat() * 2.2f + 1.1f) else 0.7f,
            driftPhase = Random.nextFloat() * (2f * PI.toFloat())
        )
    }

    // ---- Navigation ----

    fun navigateTo(screen: AppScreen) {
        audioEngine.playUiClick()
        if (screen == AppScreen.GAMEPLAY) {
            val w = _uiState.value.equippedWeapon
            val initialTargets = List(3) { spawnTarget(_uiState.value.activeGameMode, System.currentTimeMillis()) }
            _uiState.update {
                it.copy(
                    previousScreen = it.currentScreen,
                    currentScreen = screen,
                    activeModal = GameModal.NONE,
                    ammoInMag = w.magSize,
                    isReloading = false,
                    reloadProgress = 0f,
                    isScopeActive = false,
                    isAiming = false,
                    sessionScore = 0,
                    sessionCombo = 0,
                    sessionCoinsEarned = 0,
                    currentMission = 1,
                    missionTargetsHit = 0,
                    missionTargetGoal = missionGoalFor(1),
                    missionBonusCoins = 0,
                    isMissionComplete = false,
                    missionRewardDoubled = false,
                    lookOffsetX = 0f,
                    lookOffsetY = 0f,
                    cameraRotationX = 0f,
                    cameraRotationY = 0f,
                    cameraRecoilKickX = 0f,
                    targets = initialTargets,
                    switchDropProgress = 1f
                )
            }
        } else if (screen == AppScreen.AR_MODE) {
            viewModelScope.launch {
                repository.updateProgress { it.copy(arSessions = it.arSessions + 1) }
            }
            _uiState.update {
                it.copy(
                    previousScreen = it.currentScreen,
                    currentScreen = screen,
                    activeModal = GameModal.NONE,
                    arNotice = if (it.arCoreSupported) null else "ARCore unavailable • 3D Sensor Simulation active"
                )
            }
        } else if (screen == AppScreen.SHOP) {
            _uiState.update {
                it.copy(
                    previousScreen = it.currentScreen,
                    currentScreen = screen,
                    activeModal = GameModal.NONE,
                    shopSelectedWeaponId = it.progress.equippedWeaponId,
                    shopSelectedSkinId = it.equippedSkin
                )
            }
        } else {
            // Save score if leaving gameplay
            val state = _uiState.value
            if (state.currentScreen == AppScreen.GAMEPLAY && state.sessionScore > 0) {
                viewModelScope.launch {
                    repository.recordScore(
                        callsign = state.progress.callsign,
                        score = state.sessionScore,
                        weaponName = state.equippedWeapon.name
                    )
                    if (state.sessionScore > state.progress.bestScore) {
                        repository.updateProgress { it.copy(bestScore = state.sessionScore) }
                    }
                }
            }
            stopAutoFire()
            _uiState.update {
                it.copy(
                    previousScreen = it.currentScreen,
                    currentScreen = screen,
                    activeModal = GameModal.NONE,
                    isScopeActive = false,
                    isAiming = false
                )
            }
        }
    }

    fun handleBackPressed() {
        val state = _uiState.value
        if (state.activeModal != GameModal.NONE) {
            closeModal()
            return
        }
        when (state.currentScreen) {
            AppScreen.GAMEPLAY, AppScreen.SHOP, AppScreen.AR_MODE -> navigateTo(AppScreen.HOME)
            AppScreen.HOME -> navigateTo(AppScreen.MAIN_MENU)
            AppScreen.MAIN_MENU, AppScreen.LOADING -> Unit
        }
    }

    fun openModal(modal: GameModal) {
        audioEngine.playUiClick()
        _uiState.update { it.copy(activeModal = modal) }
    }

    fun closeModal() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(activeModal = GameModal.NONE) }
    }

    fun launchMode(mode: GameMode) {
        _uiState.update {
            val envId = if (mode == GameMode.NIGHT_OPS) EnvironmentMap.CYBER_STUDIO.id else it.progress.selectedEnvId
            it.copy(
                activeGameMode = mode,
                progress = it.progress.copy(selectedEnvId = envId)
            )
        }
        if (mode == GameMode.NIGHT_OPS) {
            viewModelScope.launch {
                repository.updateProgress { it.copy(selectedEnvId = EnvironmentMap.CYBER_STUDIO.id) }
            }
        }
        navigateTo(AppScreen.GAMEPLAY)
    }

    // ---- Shop & Skin System ----

    fun selectShopCategory(category: WeaponCategory) {
        audioEngine.playUiClick()
        val firstInCat = if (category == WeaponCategory.ALL) {
            GameCatalog.weapons.first()
        } else {
            GameCatalog.weapons.firstOrNull { it.category == category } ?: GameCatalog.weapons.first()
        }
        _uiState.update {
            it.copy(shopCategory = category, shopSelectedWeaponId = firstInCat.id)
        }
    }

    fun setShopTab(index: Int) {
        audioEngine.playUiClick()
        _uiState.update { it.copy(shopTabIndex = index) }
    }

    fun cycleShopWeapon(delta: Int) {
        audioEngine.playUiClick()
        val st = _uiState.value
        val list = if (st.shopCategory == WeaponCategory.ALL) {
            GameCatalog.weapons
        } else {
            GameCatalog.weapons.filter { it.category == st.shopCategory }
        }
        if (list.isEmpty()) return
        val curIdx = list.indexOfFirst { it.id == st.shopSelectedWeaponId }.coerceAtLeast(0)
        val nextIdx = (curIdx + delta + list.size) % list.size
        _uiState.update { it.copy(shopSelectedWeaponId = list[nextIdx].id) }
    }

    fun selectShopSkin(skin: SkinId) {
        audioEngine.playUiClick()
        _uiState.update { it.copy(shopSelectedSkinId = skin) }
    }

    /**
     * Exact port of Unity WeaponShop.PurchaseWeapon(int index):
     * - Returns false if index is out of range or player lacks coins
     * - Returns true if already unlocked or purchase succeeds
     * - Persists coins and unlocked state immediately to Room
     */
    fun purchaseWeapon(index: Int): Boolean {
        val weapons = GameCatalog.weapons
        if (index < 0 || index >= weapons.size) return false
        val w = weapons[index]
        val st = _uiState.value
        if (st.unlockedWeapons.contains(w.id)) return true
        if (st.progress.coins < w.coinPrice) {
            showToast("Need ${w.coinPrice - st.progress.coins} more coins")
            return false
        }
        audioEngine.playCoinChime()
        _uiState.update { cur ->
            cur.copy(
                unlockedWeapons = cur.unlockedWeapons + w.id,
                progress = cur.progress.copy(
                    coins = cur.progress.coins - w.coinPrice,
                    equippedWeaponId = w.id
                ),
                ammoInMag = w.magSize,
                switchDropProgress = 0.85f
            )
        }
        viewModelScope.launch {
            repository.unlockWeapon(w.id)
            repository.updateProgress {
                it.copy(coins = (it.coins - w.coinPrice).coerceAtLeast(0), equippedWeaponId = w.id)
            }
        }
        showToast("Unlocked ${w.name}!")
        return true
    }

    /**
     * Exact port of Unity WeaponShop.AddCoins(int amount):
     * Adds non-negative amount and persists immediately to Room.
     */
    fun addCoins(amount: Int) {
        val delta = amount.coerceAtLeast(0)
        if (delta == 0) return
        audioEngine.playCoinChime()
        _uiState.update { cur ->
            cur.copy(
                progress = cur.progress.copy(
                    coins = cur.progress.coins + delta,
                    totalCoinsEarned = cur.progress.totalCoinsEarned + delta
                )
            )
        }
        viewModelScope.launch {
            repository.updateProgress {
                it.copy(
                    coins = it.coins + delta,
                    totalCoinsEarned = it.totalCoinsEarned + delta
                )
            }
        }
    }

    fun equipOrBuyWeapon(weapon: WeaponSpec) {
        val st = _uiState.value
        if (st.unlockedWeapons.contains(weapon.id)) {
            audioEngine.playUiClick()
            viewModelScope.launch {
                repository.updateProgress { it.copy(equippedWeaponId = weapon.id) }
            }
            _uiState.update {
                it.copy(ammoInMag = weapon.magSize, switchDropProgress = 0.85f)
            }
            showToast("${weapon.name} equipped")
        } else {
            val index = GameCatalog.weapons.indexOfFirst { it.id == weapon.id }
            if (!purchaseWeapon(index)) {
                openModal(GameModal.COIN_STORE)
            }
        }
    }

    fun equipOrBuySkin(skin: SkinId) {
        val st = _uiState.value
        if (st.unlockedSkins.contains(skin.id)) {
            audioEngine.playUiClick()
            viewModelScope.launch {
                repository.updateProgress { it.copy(equippedSkinId = skin.id) }
            }
            showToast("${skin.displayName} skin applied")
        } else if (st.progress.coins >= skin.coinPrice) {
            audioEngine.playCoinChime()
            viewModelScope.launch {
                repository.unlockSkin(skin.id)
                repository.updateProgress {
                    it.copy(coins = it.coins - skin.coinPrice, equippedSkinId = skin.id)
                }
            }
            showToast("Unlocked ${skin.displayName} skin!")
        } else {
            showToast("Need ${skin.coinPrice - st.progress.coins} more coins")
            openModal(GameModal.COIN_STORE)
        }
    }

    // ---- Gameplay Controls ----

    /**
     * Smooth 360-degree horizontal camera rotation + controlled vertical aiming (-80..80 deg).
     * Driven strictly by unconsumed right-side touch drags so buttons never accidentally spin aim.
     */
    fun onMobileTouchAim(deltaPxX: Float, deltaPxY: Float) {
        _uiState.update { st ->
            val sens = st.touchAimSensitivity * st.progress.sensitivity
            var newRotY = (st.cameraRotationY + deltaPxX * sens) % 360f
            if (newRotY < 0f) newRotY += 360f
            val newRotX = (st.cameraRotationX - deltaPxY * sens).coerceIn(-80f, 80f)
            // Signed horizontal yaw (-180..180) drives smooth panoramic lookOffset
            val signedYaw = if (newRotY > 180f) newRotY - 360f else newRotY
            val newLookX = ((signedYaw / 90f) * 0.34f).coerceIn(-0.34f, 0.34f)
            val newLookY = (-newRotX / 80f * 0.26f).coerceIn(-0.26f, 0.26f)
            st.copy(
                cameraRotationX = newRotX,
                cameraRotationY = newRotY,
                lookOffsetX = newLookX,
                lookOffsetY = newLookY
            )
        }
    }

    /** Optional Gyroscope aiming delta (remapped degrees). */
    fun onGyroAim(dYawDeg: Float, dPitchDeg: Float) {
        _uiState.update { st ->
            if (!st.gyroEnabled || st.isMissionComplete) return@update st
            var newRotY = (st.cameraRotationY + dYawDeg) % 360f
            if (newRotY < 0f) newRotY += 360f
            val newRotX = (st.cameraRotationX + dPitchDeg).coerceIn(-80f, 80f)
            val signedYaw = if (newRotY > 180f) newRotY - 360f else newRotY
            val newLookX = ((signedYaw / 90f) * 0.34f).coerceIn(-0.34f, 0.34f)
            val newLookY = (-newRotX / 80f * 0.26f).coerceIn(-0.26f, 0.26f)
            st.copy(
                cameraRotationX = newRotX,
                cameraRotationY = newRotY,
                lookOffsetX = newLookX,
                lookOffsetY = newLookY
            )
        }
    }

    fun setMoveJoystick(x: Float, y: Float) {
        _uiState.update { it.copy(moveInputX = x.coerceIn(-1f, 1f), moveInputY = y.coerceIn(-1f, 1f)) }
    }

    fun jump() {
        val st = _uiState.value
        if (!st.isGrounded) return
        _uiState.update {
            it.copy(
                isGrounded = false,
                isCrouching = false,
                verticalVelocity = 4.6f
            )
        }
    }

    fun toggleCrouch() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(isCrouching = !it.isCrouching, isSprinting = false) }
    }

    fun toggleSprint() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(isSprinting = !it.isSprinting, isCrouching = false, isAiming = false) }
    }

    fun setGyroEnabled(enabled: Boolean) {
        audioEngine.playUiClick()
        _uiState.update { it.copy(gyroEnabled = enabled) }
        showToast(if (enabled) "Gyroscope aim ON" else "Gyroscope aim OFF")
    }

    fun setGyroSensitivity(value: Float) {
        _uiState.update { it.copy(gyroSensitivity = value.coerceIn(0.2f, 2.5f)) }
    }

    fun setHudOpacity(value: Float) {
        _uiState.update { it.copy(hudOpacity = value.coerceIn(0.35f, 1.0f)) }
    }

    fun setHudScale(value: Float) {
        _uiState.update { it.copy(hudScale = value.coerceIn(0.85f, 1.2f)) }
    }

    fun setShowMovementControls(show: Boolean) {
        audioEngine.playUiClick()
        _uiState.update { it.copy(showMovementControls = show) }
    }

    fun onLookDrag(dxNorm: Float, dyNorm: Float) {
        val sens = _uiState.value.progress.sensitivity
        _uiState.update {
            it.copy(
                lookOffsetX = (it.lookOffsetX + dxNorm * sens).coerceIn(-0.34f, 0.34f),
                lookOffsetY = (it.lookOffsetY + dyNorm * sens).coerceIn(-0.26f, 0.26f)
            )
        }
    }

    fun startFiring() {
        fireOnce()
        val weapon = _uiState.value.equippedWeapon
        if (weapon.isAutomatic || _uiState.value.isSpecialActive) {
            autoFireJob?.cancel()
            autoFireJob = viewModelScope.launch {
                while (true) {
                    val delayMs = if (_uiState.value.isSpecialActive) {
                        (weapon.fireDelayMs * 0.58f).toLong().coerceAtLeast(60L)
                    } else weapon.fireDelayMs
                    delay(delayMs)
                    if (!fireOnce()) break
                }
            }
        }
    }

    fun stopAutoFire() {
        autoFireJob?.cancel()
        autoFireJob = null
    }

    fun fireOnce(): Boolean {
        val st = _uiState.value
        val now = System.currentTimeMillis()
        val weapon = st.equippedWeapon
        val minDelay = if (st.isSpecialActive) (weapon.fireDelayMs * 0.58f).toLong() else weapon.fireDelayMs
        if (now - lastShotTimeMs < minDelay) return true
        if (st.isMissionComplete) return false
        if (st.isReloading) return false
        if (st.ammoInMag <= 0) {
            audioEngine.playDryFire(weapon.category)
            showToast("Empty — Tap Reload!")
            return false
        }

        lastShotTimeMs = now
        audioEngine.playGunshot(weapon.category, weapon.id)
        onShotFiredCallback?.invoke(weapon.id, false)

        // Spawn flying shell casing & smoke puff relative to projected 3D ejection port / muzzle tip!
        val newShell = ShellCasing(
            id = nextParticleId++,
            x = 0.0f,
            y = 0.0f,
            vx = 0.85f + Random.nextFloat() * 0.55f,
            vy = -1.25f - Random.nextFloat() * 0.45f,
            rotation = Random.nextFloat() * 3.14f,
            vRot = 12f + Random.nextFloat() * 10f,
            alpha = 1f,
            age = 0f
        )
        val newSmoke = SmokePuff(
            id = nextParticleId++,
            x = 0.0f,
            y = -0.02f,
            vx = (Random.nextFloat() - 0.5f) * 0.14f,
            vy = -0.35f - Random.nextFloat() * 0.25f,
            radius = 0.7f + Random.nextFloat() * 0.4f,
            alpha = 0.75f
        )

        // Exact zoomed screen-space target hit check matching GameplayScreen projection!
        var hitTarget: HudTarget? = null
        val scopeHitBonus = if (st.isScopeActive) 0.025f else if (st.isAiming) 0.018f else 0.012f
        val bgZoom = (60f / st.currentFov.coerceIn(6f, 68f))
        val moveDepthScale = (1f + st.playerPosZ * 0.16f).coerceIn(0.88f, 1.18f)
        val eyeOffsetY = (if (st.isCrouching) 0.06f else 0f) - st.playerHeightY * 0.09f
        val camKickOffsetY = (-st.cameraRecoilKickX / 80f) * 0.26f
        val effectiveLookX = (st.lookOffsetX - st.playerPosX * 0.16f).coerceIn(-0.46f, 0.46f)
        val effectiveLookY = (st.lookOffsetY + camKickOffsetY + eyeOffsetY).coerceIn(-0.36f, 0.36f)
        val aimX = 0.5f - effectiveLookX * 0.55f
        val aimY = 0.5f - effectiveLookY * 0.55f
        for (target in st.targets) {
            val screenX = 0.5f + ((target.normX - 0.5f) + effectiveLookX * 0.55f) * bgZoom * moveDepthScale
            val screenY = 0.5f + ((target.normY - 0.5f) + effectiveLookY * 0.55f) * bgZoom * moveDepthScale
            val hitRadius = ((target.sizeDp * bgZoom * moveDepthScale * 0.68f) / 680f).coerceIn(0.035f, 0.18f) + scopeHitBonus
            if (hypot(screenX - 0.5f, screenY - 0.5f) <= hitRadius) {
                hitTarget = target
                break
            }
        }

        val wasHit = hitTarget != null
        val coinsGain = if (wasHit) {
            val base = if (hitTarget!!.isGold) 18 else 6
            val scopeBonus = if (st.isScopeActive) 4 else 0
            val specialMult = if (st.isSpecialActive) 2 else 1
            (base + scopeBonus) * specialMult
        } else 0
        val scoreGain = if (wasHit) {
            val base = if (hitTarget!!.isGold) 150 else 75
            val comboBoost = (st.sessionCombo * 15).coerceAtMost(150)
            base + comboBoost
        } else 0

        if (wasHit) {
            audioEngine.playTargetHit(hitTarget!!.isGold)
        }

        val nextMissionHits = st.missionTargetsHit + if (wasHit) 1 else 0
        val completedNow = wasHit && !st.isMissionComplete && nextMissionHits >= st.missionTargetGoal
        val missionBonus = if (completedNow) st.activeGameMode.coinBonus + st.currentMission * 15 else 0
        val totalCoinsGain = coinsGain + missionBonus

        if (completedNow) {
            stopAutoFire()
            audioEngine.playCoinChime()
        }

        _uiState.update { cur ->
            val updatedTargets = if (hitTarget != null) {
                cur.targets.filterNot { it.id == hitTarget.id } + spawnTarget(cur.activeGameMode, now)
            } else cur.targets
            val updatedPopups = if (hitTarget != null) {
                cur.hitPopups + HitPopup(
                    id = nextParticleId++,
                    text = "+$coinsGain",
                    normX = aimX,
                    normY = aimY - 0.03f,
                    age = 0f,
                    color = if (hitTarget.isGold) Color(0xFFF5C451) else Color(0xFF6EF57F)
                )
            } else cur.hitPopups

            cur.copy(
                ammoInMag = (cur.ammoInMag - 1).coerceAtLeast(0),
                recoilProgress = 1f,
                recoilAngleDeg = (cur.recoilAngleDeg + 5f * weapon.recoilKick).coerceIn(0f, 15f),
                // PistolFire: cameraAim.localRotation *= Quaternion.Euler(-recoilAmount, 0, 0) (recoilAmount = 2f)
                cameraRecoilKickX = (cur.cameraRecoilKickX - 2f * weapon.recoilKick).coerceIn(-12f, 0f),
                muzzleFlashAlpha = 1f,
                handAnimState = HandAnimState.FIRE, // PlayerHandController.PlayFire()
                crosshairSpread = (cur.crosshairSpread + weapon.recoilKick * 0.7f).coerceAtMost(1.8f),
                hitMarkerAlpha = if (wasHit) 1f else cur.hitMarkerAlpha,
                sessionScore = cur.sessionScore + scoreGain,
                sessionCombo = if (wasHit) cur.sessionCombo + 1 else 0,
                sessionCoinsEarned = cur.sessionCoinsEarned + totalCoinsGain,
                missionTargetsHit = nextMissionHits,
                missionBonusCoins = if (completedNow) missionBonus else cur.missionBonusCoins,
                isMissionComplete = cur.isMissionComplete || completedNow,
                isScopeActive = if (completedNow) false else cur.isScopeActive,
                isAiming = if (completedNow) false else cur.isAiming,
                targets = updatedTargets,
                shells = (cur.shells + newShell).takeLast(14),
                smokePuffs = (cur.smokePuffs + newSmoke).takeLast(10),
                bullets = (cur.bullets + BulletProjectile(
                    id = nextParticleId++,
                    dist = 0.08f,
                    speed = 13.5f,
                    alpha = 1f,
                    age = 0f
                )).takeLast(12),
                hitPopups = updatedPopups
            )
        }

        val finalScore = st.sessionScore + scoreGain
        viewModelScope.launch {
            repository.updateProgress { prog ->
                prog.copy(
                    coins = prog.coins + totalCoinsGain,
                    totalCoinsEarned = prog.totalCoinsEarned + totalCoinsGain,
                    totalShots = prog.totalShots + 1,
                    totalHits = prog.totalHits + if (wasHit) 1 else 0,
                    scopeHits = prog.scopeHits + if (wasHit && st.isScopeActive) 1 else 0,
                    bestScore = if (completedNow && finalScore > prog.bestScore) finalScore else prog.bestScore
                )
            }
            if (completedNow && finalScore > 0) {
                repository.recordScore(
                    callsign = st.progress.callsign,
                    score = finalScore,
                    weaponName = weapon.name
                )
            }
        }
        return true
    }

    fun startArFiring() {
        fireArShot()
        val weapon = _uiState.value.equippedWeapon
        if (weapon.isAutomatic) {
            autoFireJob?.cancel()
            autoFireJob = viewModelScope.launch {
                while (true) {
                    delay(weapon.fireDelayMs.coerceAtLeast(65L))
                    if (!fireArShot()) break
                }
            }
        }
    }

    fun fireArShot(): Boolean {
        val st = _uiState.value
        val now = System.currentTimeMillis()
        val weapon = st.equippedWeapon
        if (now - lastShotTimeMs < weapon.fireDelayMs) return true
        if (st.isReloading) return false
        if (st.ammoInMag <= 0) {
            audioEngine.playDryFire(weapon.category)
            showToast("Empty — Tap Reload!")
            return false
        }

        lastShotTimeMs = now
        audioEngine.playGunshot(weapon.category, weapon.id)
        onShotFiredCallback?.invoke(weapon.id, true)

        val newShell = ShellCasing(
            id = nextParticleId++,
            x = 0.0f,
            y = 0.0f,
            vx = 0.85f + Random.nextFloat() * 0.55f,
            vy = -1.25f - Random.nextFloat() * 0.45f,
            rotation = Random.nextFloat() * 3.14f,
            vRot = 12f + Random.nextFloat() * 10f,
            alpha = 1f,
            age = 0f
        )
        val newSmoke = SmokePuff(
            id = nextParticleId++,
            x = 0.0f,
            y = -0.02f,
            vx = (Random.nextFloat() - 0.5f) * 0.14f,
            vy = -0.35f - Random.nextFloat() * 0.25f,
            radius = 0.75f + Random.nextFloat() * 0.45f,
            alpha = 0.82f
        )
        val newBullet = BulletProjectile(
            id = nextParticleId++,
            dist = 0.06f,
            speed = 11.5f,
            alpha = 1f,
            age = 0f
        )

        _uiState.update { cur ->
            cur.copy(
                ammoInMag = (cur.ammoInMag - 1).coerceAtLeast(0),
                recoilProgress = 1f,
                recoilAngleDeg = (cur.recoilAngleDeg + 5f * weapon.recoilKick).coerceIn(0f, 15f),
                muzzleFlashAlpha = 1f,
                handAnimState = HandAnimState.FIRE,
                shells = (cur.shells + newShell).takeLast(14),
                smokePuffs = (cur.smokePuffs + newSmoke).takeLast(10),
                bullets = (cur.bullets + newBullet).takeLast(12)
            )
        }
        return true
    }

    fun startNextMission() {
        audioEngine.playUiClick()
        stopAutoFire()
        reloadJob?.cancel()
        val w = _uiState.value.equippedWeapon
        val nextMission = _uiState.value.currentMission + 1
        val initialTargets = List(3) { spawnTarget(_uiState.value.activeGameMode, System.currentTimeMillis()) }
        _uiState.update {
            it.copy(
                currentMission = nextMission,
                missionTargetsHit = 0,
                missionTargetGoal = missionGoalFor(nextMission),
                missionBonusCoins = 0,
                isMissionComplete = false,
                missionRewardDoubled = false,
                ammoInMag = w.magSize,
                isReloading = false,
                reloadProgress = 0f,
                isScopeActive = false,
                isAiming = false,
                cameraRecoilKickX = 0f,
                targets = initialTargets,
                switchDropProgress = 1f
            )
        }
    }

    fun doubleMissionReward() {
        val st = _uiState.value
        if (!st.isMissionComplete || st.missionRewardDoubled || st.missionBonusCoins <= 0) return
        val extra = st.missionBonusCoins
        audioEngine.playCoinChime()
        _uiState.update {
            it.copy(
                missionRewardDoubled = true,
                sessionCoinsEarned = it.sessionCoinsEarned + extra
            )
        }
        addCoins(extra)
        showToast("2x Mission Reward! +$extra Bonus Coins!")
    }

    fun reload() {
        val st = _uiState.value
        val weapon = st.equippedWeapon
        if (st.isReloading || st.ammoInMag >= weapon.magSize) return
        stopAutoFire()
        reloadJob?.cancel()
        val keyframes = com.example.render.WeaponReloadController.audioKeyframesFor(weapon)
        val fired = BooleanArray(keyframes.size)
        reloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isReloading = true,
                    reloadProgress = 0f,
                    isScopeActive = false,
                    handAnimState = HandAnimState.RELOAD
                )
            }
            val stepMs = 24L
            val total = weapon.reloadMs.coerceAtLeast(600L)
            val startNs = System.nanoTime()
            while (true) {
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                val p = (elapsedMs.toFloat() / total).coerceIn(0f, 1f)
                for (i in keyframes.indices) {
                    if (!fired[i] && p >= keyframes[i].progress) {
                        fired[i] = true
                        audioEngine.playReloadCue(weapon, keyframes[i].cue)
                    }
                }
                _uiState.update { it.copy(reloadProgress = p) }
                if (elapsedMs >= total) break
                delay(stepMs)
            }
            _uiState.update {
                it.copy(
                    isReloading = false,
                    reloadProgress = 0f,
                    ammoInMag = weapon.magSize,
                    handAnimState = HandAnimState.IDLE
                )
            }
        }
    }

    fun toggleAim() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(isAiming = !it.isAiming, isScopeActive = false) }
    }

    fun toggleScope() {
        val opening = !_uiState.value.isScopeActive
        audioEngine.playScopeToggle(opening)
        _uiState.update {
            val defaultZoom = if (opening) {
                when {
                    it.equippedWeapon.scopeZoom >= 7.5f -> 8f
                    it.equippedWeapon.scopeZoom >= 5.0f -> 6f
                    it.equippedWeapon.scopeZoom >= 3.0f -> 4f
                    else -> 2f
                }
            } else it.scopeZoomSelected
            it.copy(
                isScopeActive = opening,
                isAiming = opening,
                scopeZoomSelected = defaultZoom
            )
        }
    }

    fun setScopeZoom(zoom: Float) {
        val clamped = zoom.coerceIn(2f, 10f)
        audioEngine.playZoomTick()
        _uiState.update { it.copy(scopeZoomSelected = clamped) }
    }

    fun activateSpecialAbility() {
        val st = _uiState.value
        if (st.isSpecialActive || st.specialCooldownFrac > 0.01f) {
            showToast("Special recharging...")
            return
        }
        audioEngine.playCoinChime()
        showToast("OVERDRIVE ACTIVE • 2x Coins & Rapid Fire!")
        specialJob?.cancel()
        specialJob = viewModelScope.launch {
            _uiState.update { it.copy(isSpecialActive = true, specialActiveSecs = 6f, specialCooldownFrac = 1f) }
            var activeLeft = 6f
            while (activeLeft > 0f) {
                delay(100L)
                activeLeft = (activeLeft - 0.1f).coerceAtLeast(0f)
                _uiState.update { it.copy(specialActiveSecs = activeLeft) }
            }
            _uiState.update { it.copy(isSpecialActive = false, specialActiveSecs = 0f) }
            var cdLeft = 10f
            while (cdLeft > 0f) {
                delay(100L)
                cdLeft = (cdLeft - 0.1f).coerceAtLeast(0f)
                _uiState.update { it.copy(specialCooldownFrac = (cdLeft / 10f).coerceIn(0f, 1f)) }
            }
        }
    }

    // ---- WeaponSwitcher (exact NextWeapon / PreviousWeapon / SelectWeapon port) ----

    fun nextWeapon() {
        val owned = ownedWeapons()
        if (owned.size <= 1) {
            showToast("Unlock more weapons in the Shop!")
            return
        }
        val currentIdx = owned.indexOfFirst { it.id == _uiState.value.progress.equippedWeaponId }.coerceAtLeast(0)
        selectWeapon((currentIdx + 1) % owned.size)
    }

    fun previousWeapon() {
        val owned = ownedWeapons()
        if (owned.size <= 1) {
            showToast("Unlock more weapons in the Shop!")
            return
        }
        val currentIdx = owned.indexOfFirst { it.id == _uiState.value.progress.equippedWeaponId }.coerceAtLeast(0)
        selectWeapon((currentIdx - 1 + owned.size) % owned.size)
    }

    fun selectWeapon(index: Int) {
        val owned = ownedWeapons()
        if (owned.isEmpty()) return
        val clamped = index.coerceIn(0, owned.lastIndex)
        val target = owned[clamped]
        audioEngine.playWeaponSwitch(target.category)
        stopAutoFire()
        reloadJob?.cancel()
        _uiState.update {
            it.copy(
                ammoInMag = target.magSize,
                isReloading = false,
                reloadProgress = 0f,
                recoilProgress = 0f,
                recoilAngleDeg = 0f,
                isScopeActive = false,
                isAiming = false,
                scopeZoomSelected = target.scopeZoom.coerceIn(2f, 10f),
                switchDropProgress = 1f
            )
        }
        viewModelScope.launch {
            repository.updateProgress { it.copy(equippedWeaponId = target.id) }
        }
        showToast("${target.name} (${clamped + 1}/${owned.size})")
    }

    fun switchWeaponCycle() = nextWeapon()

    fun selectWeaponDirectly(weapon: WeaponSpec) {
        val owned = ownedWeapons()
        val idx = owned.indexOfFirst { it.id == weapon.id }
        if (idx < 0) {
            showToast("Unlock ${weapon.name} in Shop")
            return
        }
        selectWeapon(idx)
    }

    private fun ownedWeapons(): List<WeaponSpec> =
        GameCatalog.weapons.filter { _uiState.value.unlockedWeapons.contains(it.id) }

    fun toggleCameraBackground(hasPermission: Boolean) {
        if (!hasPermission) {
            _uiState.update { it.copy(cameraPermissionDenied = true, isCameraBgActive = false) }
            showToast("Camera permission needed for live background")
            return
        }
        audioEngine.playUiClick()
        _uiState.update {
            it.copy(
                cameraPermissionDenied = false,
                isCameraBgActive = !it.isCameraBgActive
            )
        }
    }

    fun onCameraPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                cameraPermissionDenied = !granted,
                isCameraBgActive = if (granted && it.currentScreen == AppScreen.GAMEPLAY) true else it.isCameraBgActive
            )
        }
        if (!granted) {
            showToast("Camera denied — using 3D environment fallback")
        }
    }

    fun onCameraUnavailable(reason: String) {
        _uiState.update {
            it.copy(
                isCameraBgActive = false,
                arNotice = "Camera unavailable ($reason) • 3D Studio fallback active"
            )
        }
    }

    // ---- AR Controls ----

    fun toggleArOnOff() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(arEnabled = !it.arEnabled) }
    }

    fun toggleArHand() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(arShowHand = !it.arShowHand) }
    }

    fun adjustArScale(delta: Float) {
        _uiState.update { it.copy(arScale = (it.arScale + delta).coerceIn(0.6f, 1.85f)) }
    }

    fun dragArObject(dxNorm: Float, dyNorm: Float, rotateMode: Boolean) {
        _uiState.update {
            if (rotateMode) {
                var nextYaw = it.arYawDeg + dxNorm * 135f
                while (nextYaw > 180f) nextYaw -= 360f
                while (nextYaw < -180f) nextYaw += 360f
                it.copy(
                    arYawDeg = nextYaw,
                    arPitchDeg = (it.arPitchDeg + dyNorm * 95f).coerceIn(-42f, 42f)
                )
            } else {
                it.copy(
                    arPosX = (it.arPosX + dxNorm * 0.92f).coerceIn(-0.34f, 0.34f),
                    arPosY = (it.arPosY + dyNorm * 0.92f).coerceIn(-0.24f, 0.24f)
                )
            }
        }
    }

    fun resetArRotation() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(arYawDeg = -24f, arPitchDeg = 4f) }
        showToast("Rotation reset")
    }

    fun resetArPosition() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(arPosX = 0f, arPosY = 0.04f, arScale = 1f) }
        showToast("Position & scale reset")
    }

    fun recenterArObject() {
        audioEngine.playUiClick()
        _uiState.update {
            it.copy(arPosX = 0f, arPosY = 0.04f, arYawDeg = -24f, arPitchDeg = 4f, arScale = 1f)
        }
        showToast("Virtual weapon re-centered")
    }

    // ---- Rewards, Store, Achievements, Settings, Profile ----

    fun claimDailyReward() {
        val st = _uiState.value
        if (!st.canClaimDaily) {
            showToast("Daily reward already claimed today")
            return
        }
        val day = ((st.progress.dailyStreak - 1) % 7) + 1
        val reward = GameCatalog.dailyRewards.first { it.day == day }
        audioEngine.playCoinChime()
        val epochDay = System.currentTimeMillis() / 86_400_000L
        viewModelScope.launch {
            repository.updateProgress {
                it.copy(
                    coins = it.coins + reward.coins,
                    totalCoinsEarned = it.totalCoinsEarned + reward.coins,
                    dailyStreak = (it.dailyStreak % 7) + 1,
                    lastDailyClaimEpochDay = epochDay
                )
            }
        }
        showToast("Claimed Day $day reward: +${reward.coins} Coins!")
    }

    fun claimGiftBox() {
        val st = _uiState.value
        if (st.giftCooldownRemainingSec > 0) {
            showToast("Next gift in ${st.giftCooldownRemainingSec}s")
            return
        }
        val giftCoins = listOf(45, 65, 90, 120).random()
        audioEngine.playCoinChime()
        viewModelScope.launch {
            repository.updateProgress {
                it.copy(
                    coins = it.coins + giftCoins,
                    totalCoinsEarned = it.totalCoinsEarned + giftCoins,
                    lastGiftClaimMs = System.currentTimeMillis()
                )
            }
        }
        showToast("Mystery Gift opened: +$giftCoins Coins!")
    }

    /**
     * Unlocks the Ad-Free Pass using virtual coins ONLY — no real money ever involved.
     * Disables banner & interstitial ads while keeping optional rewarded coin ads available.
     */
    fun unlockNoAdsWithCoins() {
        val st = _uiState.value
        if (st.progress.noAds) {
            showToast("Ad-Free Pass is already active")
            return
        }
        val cost = GameCatalog.NO_ADS_COIN_COST
        if (st.progress.coins < cost) {
            showToast("Need ${cost - st.progress.coins} more virtual coins")
            return
        }
        audioEngine.playCoinChime()
        viewModelScope.launch {
            repository.updateProgress {
                it.copy(
                    coins = (it.coins - cost).coerceAtLeast(0),
                    noAds = true
                )
            }
        }
        showToast("Ad-Free Pass unlocked with Virtual Coins!")
    }

    fun purchaseCoinPackDemo(pack: CoinPack) {
        unlockNoAdsWithCoins()
    }

    fun claimAchievementReward(achievementId: String) {
        val def = GameCatalog.achievements.firstOrNull { it.id == achievementId } ?: return
        val st = _uiState.value
        if (st.claimedAchievements.contains(achievementId)) return
        if (achievementProgressValue(achievementId, st) < def.target) return
        audioEngine.playCoinChime()
        viewModelScope.launch {
            repository.claimAchievement(achievementId)
            repository.updateProgress {
                it.copy(
                    coins = it.coins + def.rewardCoins,
                    totalCoinsEarned = it.totalCoinsEarned + def.rewardCoins
                )
            }
        }
        showToast("Achievement claimed: +${def.rewardCoins} Coins!")
    }

    fun achievementProgressValue(id: String, st: GameUiState = _uiState.value): Int = when (id) {
        "first_shot" -> st.progress.totalShots
        "marksman_50" -> st.progress.totalHits
        "scope_pro" -> st.progress.scopeHits
        "arsenal_4" -> st.unlockedWeapons.size
        "skin_fan" -> st.unlockedSkins.size
        "ar_explorer" -> st.progress.arSessions
        else -> 0
    }

    fun updateEnvironment(env: EnvironmentMap) {
        audioEngine.playUiClick()
        viewModelScope.launch {
            repository.updateProgress { it.copy(selectedEnvId = env.id) }
        }
        showToast("Environment: ${env.title}")
    }

    fun updateSoundEnabled(enabled: Boolean) {
        audioEngine.soundEnabled = enabled
        viewModelScope.launch {
            repository.updateProgress { it.copy(soundEnabled = enabled) }
        }
    }

    fun updateSoundVolume(volume: Float) {
        audioEngine.volume = volume
        viewModelScope.launch {
            repository.updateProgress { it.copy(soundVolume = volume) }
        }
    }

    fun updateHapticsEnabled(enabled: Boolean) {
        audioEngine.hapticsEnabled = enabled
        viewModelScope.launch {
            repository.updateProgress { it.copy(hapticsEnabled = enabled) }
        }
    }

    fun updateSensitivity(value: Float) {
        viewModelScope.launch {
            repository.updateProgress { it.copy(sensitivity = value) }
        }
    }

    fun updateGripOffsetX(value: Float) {
        _uiState.update { it.copy(gripOffsetX = value.coerceIn(-40f, 40f)) }
    }

    fun updateGripOffsetY(value: Float) {
        _uiState.update { it.copy(gripOffsetY = value.coerceIn(-40f, 40f)) }
    }

    fun updateGripRotationDeg(value: Float) {
        _uiState.update { it.copy(gripRotationDeg = value.coerceIn(-25f, 25f)) }
    }

    fun resetGripAlignment() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(gripOffsetX = 2f, gripOffsetY = -3f, gripRotationDeg = 0f) }
        showToast("Grip reset to socket default")
    }

    fun updateGraphicsQuality(quality: GraphicsQuality) {
        audioEngine.playUiClick()
        viewModelScope.launch {
            repository.updateProgress { it.copy(graphicsQuality = quality.name) }
        }
    }

    fun updateCallsign(name: String) {
        val cleaned = name.trim().take(16).ifEmpty { "Operator_01" }
        viewModelScope.launch {
            repository.updateProgress { it.copy(callsign = cleaned) }
        }
        showToast("Callsign updated")
    }

    fun resetAllProgress() {
        audioEngine.playUiClick()
        viewModelScope.launch {
            repository.resetProgress()
        }
        showToast("Progress reset to 396 coins")
    }

    fun showToast(msg: String) {
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            _uiState.update { it.copy(toastMessage = msg) }
            delay(2300L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopAutoFire()
        reloadJob?.cancel()
        particleLoopJob?.cancel()
        specialJob?.cancel()
        toastJob?.cancel()
    }
}
