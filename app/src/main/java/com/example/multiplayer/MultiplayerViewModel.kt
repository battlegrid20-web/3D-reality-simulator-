package com.example.multiplayer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.firebase.ActiveRoomSummary
import com.example.firebase.AuthManager
import com.example.firebase.AuthUiState
import com.example.firebase.EventLeaderboardEntry
import com.example.firebase.EventsAndAdminRepository
import com.example.firebase.FriendRecord
import com.example.firebase.LiveEventModel
import com.example.firebase.UserProfileRepository
import com.example.gyro.AimSettings
import com.example.model.ActiveGrenadeState
import com.example.model.GameCatalog
import com.example.progression.AdFreeTier
import com.example.progression.AdPassManager
import com.example.progression.AdPassState
import com.example.progression.DailyMissionsManager
import com.example.progression.DailyProgressionState
import com.example.progression.IntermediateAdMilestone
import com.example.progression.KillstreakManager
import com.example.progression.KillstreakState
import com.example.progression.MissionMetric
import com.example.render.Grenade3DMeshBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CloudUiState(
    val authState: AuthUiState = AuthUiState.SignedOut,
    val isAdmin: Boolean = false,
    val activeRoom: MultiplayerRoom? = null,
    val players: List<RoomPlayerState> = emptyList(),
    val combatFeed: List<RoomCombatEvent> = emptyList(),
    val activeEvents: List<LiveEventModel> = emptyList(),
    val adminEvents: List<LiveEventModel> = emptyList(),
    val adminRooms: List<ActiveRoomSummary> = emptyList(),
    val selectedEventId: String = "",
    val eventLeaderboard: List<EventLeaderboardEntry> = emptyList(),
    val friends: List<FriendRecord> = emptyList(),
    val equippedAttachments: Set<String> = emptySet(),
    val aimSettings: AimSettings = AimSettings(),
    val activeGrenades: List<ActiveGrenadeState> = emptyList(),
    val grenadeAmmo: Int = 3,
    val cookingGrenade: Boolean = false,
    val floatingDamage: List<FloatingDamageNumber> = emptyList(),
    val damageFlashAlpha: Float = 0f,
    val lastHitDirDeg: Float = 0f,
    val hitMarkerAlpha: Float = 0f,
    val headshotMarker: Boolean = false,
    val localHp: Int = 100,
    val localMaxHp: Int = 100,
    val localAlive: Boolean = true,
    val respawnSecondsLeft: Int = 0,
    val arAnchor: ArAnchorAlignment = ArAnchorAlignment(),
    val hitStaggerPulse: Float = 0f,
    val adPass: AdPassState = AdPassState(),
    val daily: DailyProgressionState = DailyProgressionState(),
    val killstreaks: KillstreakState = KillstreakState(),
    val showMvpSummary: Boolean = false,
    val finalKillSlowMoSec: Float = 0f,
    val finalKillBanner: String? = null,
    val matchCoinsEarned: Int = 0,
    val matchWinnerName: String? = null,
    val explosionShakeAlpha: Float = 0f,
    val gyroRecenterNonce: Int = 0,
    val statusNotice: String? = null,
    val isBusy: Boolean = false,
    val transportLabel: String = "Cloud Sync",
    val hitDebug: HitDebugState = HitDebugState()
)

/**
 * Modular ViewModel powering Google Sign-In, Cloud Profile/Settings Sync,
 * Multiplayer Rooms & Combat Sync, Live Events, Admin Panel, Attachments, and 3D Grenades.
 */
class CloudGameViewModel(application: Application) : AndroidViewModel(application) {
    val authManager = AuthManager(application)
    private val profileRepo = UserProfileRepository(application)
    private val eventsRepo = EventsAndAdminRepository(application)
    private val adPassManager = AdPassManager(application)
    private val dailyManager = DailyMissionsManager(application)
    val transport: MultiplayerTransport = RtdbConfig.databaseOrNull(application)?.let { rtdb ->
        RtdbTransport(rtdb)
    } ?: FirestoreTransport(application)

    private val _state = MutableStateFlow(
        CloudUiState(
            authState = authManager.authState.value,
            transportLabel = transport.backendName,
            adPass = adPassManager.loadLocal(),
            daily = dailyManager.load()
        )
    )
    val state: StateFlow<CloudUiState> = _state.asStateFlow()

    private var roomJob: Job? = null
    private var playersJob: Job? = null
    private var hitsJob: Job? = null
    private var grenadesJob: Job? = null
    private var feedJob: Job? = null
    private var eventsJob: Job? = null
    private var adminEventsJob: Job? = null
    private var leaderboardJob: Job? = null
    private var physicsJob: Job? = null
    private var noticeJob: Job? = null
    private var nextFxId = 1L
    private var localShotSeq = 0
    private var localGrenadeSeq = 0
    private var lastFlinchSeenMs = 0L
    private var localRespawnDeadlineMs = 0L
    private val seenHitIds = mutableSetOf<String>()
    private var finalKillTriggered = false
    private var onHitAudioCallback: ((isCrit: Boolean, isElim: Boolean) -> Unit)? = null
    private var onDamageTakenAudioCallback: (() -> Unit)? = null
    private var onGrenadePinPullCallback: (() -> Unit)? = null
    private var onGrenadeExplosionCallback: (() -> Unit)? = null
    private var onMatchCoinsCallback: ((Int) -> Unit)? = null

    fun toggleHitDebugOverlay() {
        _state.update { it.copy(hitDebug = it.hitDebug.copy(enabled = !it.hitDebug.enabled)) }
    }

    fun bindAudioCallbacks(
        onHit: (isCrit: Boolean, isElim: Boolean) -> Unit,
        onDamageTaken: () -> Unit,
        onGrenadePinPull: () -> Unit = {},
        onGrenadeExplosion: () -> Unit = {},
        onMatchCoinsEarned: (Int) -> Unit = {}
    ) {
        onHitAudioCallback = onHit
        onDamageTakenAudioCallback = onDamageTaken
        onGrenadePinPullCallback = onGrenadePinPull
        onGrenadeExplosionCallback = onGrenadeExplosion
        onMatchCoinsCallback = onMatchCoinsEarned
    }

    fun alignArSpace(currentYawDeg: Float, currentPitchDeg: Float) {
        _state.update {
            it.copy(
                arAnchor = ArAnchorAlignment(
                    aligned = true,
                    originYawDeg = currentYawDeg,
                    originPitchDeg = currentPitchDeg,
                    opponentYawOffsetDeg = 0f
                )
            )
        }
        showNotice("AR Space aligned — forward axis locked!")
    }

    fun recenterOpponent(currentYawDeg: Float, currentPitchDeg: Float) {
        _state.update {
            it.copy(
                arAnchor = it.arAnchor.copy(
                    aligned = true,
                    originYawDeg = currentYawDeg,
                    originPitchDeg = currentPitchDeg,
                    opponentYawOffsetDeg = 0f
                )
            )
        }
        showNotice("Opponent re-centered")
    }

    init {
        viewModelScope.launch {
            authManager.authState.collect { auth ->
                _state.update { it.copy(authState = auth) }
                if (auth is AuthUiState.SignedIn) {
                    val user = auth.user
                    val isLocalGuest = !user.isFirebaseSession
                    // Always populate friends immediately (cloud + local merged when signed in)
                    viewModelScope.launch {
                        val loadedFriends = authManager.identityManager.loadFriends(user.uid, isLocalGuest)
                        _state.update { it.copy(friends = loadedFriends) }
                    }
                    if (user.isFirebaseSession) {
                        val admin = authManager.checkAdminPrivilege()
                        _state.update { it.copy(isAdmin = admin) }
                        loadCloudProfile(user.uid)
                        // Claim/confirm collision-free shortPlayerUid (carrying over guest ID if linked)
                        viewModelScope.launch {
                            val preferred = authManager.identityManager.savedPreferredShortId()
                            authManager.identityManager.ensureCloudShortPlayerUid(
                                uid = user.uid,
                                displayName = user.displayName,
                                isGuest = user.isGuest,
                                preferredShortId = preferred
                            ).onSuccess { shortId ->
                                authManager.updateShortPlayerUid(shortId)
                            }
                            authManager.identityManager.migrateLocalFriendsToCloud(user.uid)
                            val refreshed = authManager.identityManager.loadFriends(user.uid, isLocalGuest = false)
                            _state.update { it.copy(friends = refreshed) }
                        }
                        viewModelScope.launch {
                            val syncedAdPass = adPassManager.syncFromCloud(user.uid)
                            _state.update { it.copy(adPass = syncedAdPass) }
                        }
                        startEventsListener(admin)
                    } else {
                        _state.update { it.copy(isAdmin = false) }
                    }
                } else {
                    stopRoomListeners()
                    eventsJob?.cancel()
                    adminEventsJob?.cancel()
                    leaderboardJob?.cancel()
                    _state.update {
                        it.copy(
                            isAdmin = false,
                            activeRoom = null,
                            players = emptyList(),
                            combatFeed = emptyList(),
                            activeEvents = emptyList(),
                            adminEvents = emptyList(),
                            adminRooms = emptyList(),
                            friends = emptyList()
                        )
                    }
                }
            }
        }
        startPhysicsLoop()
    }

    fun enterGuestMode() {
        val snap = authManager.enterGuestSession()
        val localFriends = authManager.identityManager.loadLocalFriends()
        _state.update { it.copy(friends = localFriends) }
        showNotice("Welcome, ${snap.displayName}! ID: ${snap.shortPlayerUid}")
    }

    fun addFriendByShortId(rawId: String) {
        val user = authManager.currentSnapshot() ?: run {
            showNotice("Please enter as Guest or Google first")
            return
        }
        viewModelScope.launch {
            authManager.identityManager.addFriendByShortId(
                ownerUid = user.uid,
                ownerShortId = user.shortPlayerUid,
                rawInput = rawId,
                isLocalGuest = !user.isFirebaseSession
            ).onSuccess { added ->
                val list = authManager.identityManager.loadFriends(user.uid, !user.isFirebaseSession)
                _state.update { it.copy(friends = list) }
                showNotice("Added friend ${added.displayName} (${added.shortPlayerUid})")
            }.onFailure { err ->
                showNotice(err.localizedMessage ?: "Could not add friend")
            }
        }
    }

    fun removeFriend(friend: FriendRecord) {
        val user = authManager.currentSnapshot() ?: return
        viewModelScope.launch {
            authManager.identityManager.removeFriend(user.uid, friend, !user.isFirebaseSession)
            val list = authManager.identityManager.loadFriends(user.uid, !user.isFirebaseSession)
            _state.update { it.copy(friends = list) }
            showNotice("Removed ${friend.displayName}")
        }
    }

    private fun startPhysicsLoop() {
        physicsJob?.cancel()
        physicsJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                delay(20L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.01f, 0.06f)
                lastNs = nowNs

                val current = _state.value
                if (current.activeGrenades.isEmpty() &&
                    current.floatingDamage.isEmpty() &&
                    current.damageFlashAlpha <= 0f &&
                    current.hitMarkerAlpha <= 0f &&
                    current.explosionShakeAlpha <= 0f &&
                    current.finalKillSlowMoSec <= 0f &&
                    current.localAlive &&
                    localRespawnDeadlineMs == 0L
                ) {
                    continue
                }

                val isSlowMo = current.finalKillSlowMoSec > 0f
                val simDt = if (isSlowMo) dt * 0.25f else dt
                val nextSlowMoSec = (current.finalKillSlowMoSec - dt).coerceAtLeast(0f)
                val openMvpNow = isSlowMo && nextSlowMoSec <= 0f

                // Step grenade bounce/fuse physics & trigger radial damage upon detonation
                val updatedGrenades = mutableListOf<ActiveGrenadeState>()
                current.activeGrenades.forEach { g ->
                    val wasExploded = g.exploded
                    val next = Grenade3DMeshBuilder.stepPhysics(g, simDt)
                    if (!wasExploded && next.exploded) {
                        onGrenadeExploded(next)
                    }
                    if (!next.exploded || next.explosionAge < 2.6f) {
                        updatedGrenades += next
                    }
                }

                val updatedPopups = current.floatingDamage
                    .map { it.copy(age = it.age + simDt, normY = it.normY - simDt * 0.14f) }
                    .filter { it.age < 1.0f }

                // Check clock-skew-proof local 3s respawn countdown
                val nowMs = System.currentTimeMillis()
                val respawnLeft = if (!current.localAlive && localRespawnDeadlineMs > 0L) {
                    val remainingMs = (localRespawnDeadlineMs - nowMs).coerceAtLeast(0L)
                    ((remainingMs + 999L) / 1000L).toInt()
                } else 0
                if (!current.localAlive && !isSlowMo && localRespawnDeadlineMs in 1..nowMs) {
                    localRespawnDeadlineMs = 0L
                    respawnLocalPlayer()
                }

                _state.update {
                    it.copy(
                        activeGrenades = updatedGrenades,
                        floatingDamage = updatedPopups,
                        damageFlashAlpha = (it.damageFlashAlpha - simDt * 2.2f).coerceAtLeast(0f),
                        hitStaggerPulse = (it.hitStaggerPulse - simDt * 5.0f).coerceAtLeast(0f),
                        explosionShakeAlpha = (it.explosionShakeAlpha - dt * 2.4f).coerceAtLeast(0f),
                        hitMarkerAlpha = (it.hitMarkerAlpha - simDt * 4.0f).coerceAtLeast(0f),
                        killstreaks = KillstreakManager.tick(it.killstreaks, simDt),
                        finalKillSlowMoSec = nextSlowMoSec,
                        finalKillBanner = if (openMvpNow) null else it.finalKillBanner,
                        showMvpSummary = if (openMvpNow) true else it.showMvpSummary,
                        respawnSecondsLeft = respawnLeft
                    )
                }
            }
        }
    }

    private fun showNotice(msg: String) {
        noticeJob?.cancel()
        _state.update { it.copy(statusNotice = msg) }
        noticeJob = viewModelScope.launch {
            delay(2800L)
            _state.update { it.copy(statusNotice = null) }
        }
    }

    fun clearNotice() {
        _state.update { it.copy(statusNotice = null) }
    }

    fun recenterGyro() {
        _state.update { it.copy(gyroRecenterNonce = it.gyroRecenterNonce + 1) }
        showNotice("Gyroscope recentered")
    }

    fun updateAimSettings(newSettings: AimSettings, soundVol: Float, soundOn: Boolean, hapticsOn: Boolean, gfx: String) {
        _state.update { it.copy(aimSettings = newSettings) }
        val uid = authManager.currentUser()?.uid ?: return
        viewModelScope.launch {
            profileRepo.syncSettingsOnly(uid, newSettings, soundVol, soundOn, hapticsOn, gfx)
        }
    }

    fun resetAimSettingsToDefaults(soundVol: Float, soundOn: Boolean, hapticsOn: Boolean, gfx: String) {
        updateAimSettings(AimSettings(), soundVol, soundOn, hapticsOn, gfx)
        showNotice("Sensitivity & gyro reset to defaults")
    }

    // --- Ad-Free Pass, Daily Missions, Spin Crate & Quick-Chat ---
    fun recordRewardedAdForPass() {
        val uid = authManager.currentUser()?.uid
        viewModelScope.launch {
            val next = adPassManager.recordCompletedRewardedAd(uid, _state.value.adPass)
            _state.update { it.copy(adPass = next) }
            showNotice("Rewarded Ad recorded! (${next.cycleAdsWatched} in cycle)")
        }
    }

    fun claimAdFreeTier(tier: AdFreeTier) {
        val uid = authManager.currentUser()?.uid
        viewModelScope.launch {
            adPassManager.claimAdFreeTier(uid, _state.value.adPass, tier)
                .onSuccess { updated ->
                    _state.update { it.copy(adPass = updated) }
                    showNotice("Unlocked ${tier.label}! (${updated.formatCountdown()})")
                }
                .onFailure { showNotice(it.localizedMessage ?: "Keep watching ads to unlock") }
        }
    }

    fun claimAdMilestone(milestone: IntermediateAdMilestone, onGrantCoins: (Int) -> Unit) {
        val uid = authManager.currentUser()?.uid
        viewModelScope.launch {
            adPassManager.claimMilestone(uid, _state.value.adPass, milestone)
                .onSuccess { updated ->
                    _state.update { it.copy(adPass = updated) }
                    onGrantCoins(milestone.coinsReward)
                    showNotice("Claimed ${milestone.rewardTitle}!")
                }
                .onFailure { showNotice(it.localizedMessage ?: "Milestone not ready") }
        }
    }

    fun claimDailyMission(missionId: String) {
        val next = dailyManager.claimMission(_state.value.daily, missionId)
        _state.update { it.copy(daily = next) }
        showNotice("Mission reward claimed!")
    }

    fun spinFreeCrate() {
        val next = dailyManager.spinCrate(_state.value.daily, fromRewardedAd = false)
        _state.update { it.copy(daily = next) }
        next.lastCrateReward?.let { showNotice("Unlocked: ${it.title}!") }
    }

    fun spinAdCrate() {
        val next = dailyManager.spinCrate(_state.value.daily, fromRewardedAd = true)
        _state.update { it.copy(daily = next) }
        next.lastCrateReward?.let { showNotice("Ad Crate Unlocked: ${it.title}!") }
        recordRewardedAdForPass()
    }

    fun equipReticle(reticleId: String) {
        _state.update { it.copy(daily = dailyManager.equipReticle(it.daily, reticleId)) }
    }

    fun equipHitColor(colorId: String) {
        _state.update { it.copy(daily = dailyManager.equipHitColor(it.daily, colorId)) }
    }

    fun onBotEliminated(headshot: Boolean) {
        _state.update {
            var d = dailyManager.increment(it.daily, MissionMetric.BOT_ELIMS, 1)
            if (headshot) d = dailyManager.increment(d, MissionMetric.GYRO_HEADSHOTS, 1)
            it.copy(daily = d)
        }
    }

    fun onBotGrenadeThrown() {
        _state.update { it.copy(daily = dailyManager.increment(it.daily, MissionMetric.GRENADES_THROWN, 1)) }
    }

    fun dismissMvpSummary() {
        _state.update { it.copy(showMvpSummary = false) }
    }

    fun sendQuickChatEmote(text: String) {
        val room = _state.value.activeRoom ?: return
        val user = authManager.currentSnapshot() ?: return
        viewModelScope.launch {
            transport.emitCombatEvent(
                roomCode = room.code,
                memberUids = room.memberUids,
                event = RoomCombatEvent(
                    actorUid = user.uid,
                    actorName = user.displayName,
                    eventType = "emote",
                    damage = 0,
                    hitZone = text.take(24)
                )
            )
        }
    }

    fun toggleAttachment(attachmentId: String) {
        _state.update { st ->
            val target = GameCatalog.attachmentById(attachmentId) ?: return@update st
            // One attachment per slot
            val next = st.equippedAttachments.filter { existing ->
                GameCatalog.attachmentById(existing)?.slot != target.slot
            }.toMutableSet()
            if (attachmentId !in st.equippedAttachments) {
                next += attachmentId
            }
            st.copy(equippedAttachments = next)
        }
        val uid = authManager.currentUser()?.uid
        val user = authManager.currentSnapshot()
        if (uid != null && user != null) {
            viewModelScope.launch {
                val st = _state.value
                profileRepo.upsertProfile(
                    uid = uid,
                    displayName = user.displayName,
                    photoUrl = user.photoUrl,
                    equippedWeaponId = "m9_tac",
                    equippedSkinId = "default",
                    attachments = st.equippedAttachments.toList(),
                    coins = 0,
                    totalKills = 0,
                    totalWins = 0,
                    totalScore = 0,
                    aimSettings = st.aimSettings,
                    soundVolume = 0.85f,
                    soundEnabled = true,
                    hapticsEnabled = true,
                    graphicsQuality = "HIGH",
                    shortPlayerUid = user.shortPlayerUid,
                    isGuest = user.isGuest
                )
            }
        }
    }

    private fun loadCloudProfile(uid: String) {
        viewModelScope.launch {
            profileRepo.loadProfile(uid).onSuccess { profile ->
                if (profile != null) {
                    _state.update {
                        it.copy(
                            aimSettings = profile.aimSettings,
                            equippedAttachments = profile.attachments.toSet()
                        )
                    }
                    if (profile.shortPlayerUid.isNotBlank()) {
                        authManager.updateShortPlayerUid(profile.shortPlayerUid)
                    }
                }
            }
        }
    }

    private fun startEventsListener(isAdmin: Boolean) {
        eventsJob?.cancel()
        eventsJob = viewModelScope.launch {
            eventsRepo.observeActiveEvents().collect { events ->
                val selected = _state.value.selectedEventId.ifBlank { events.firstOrNull()?.id.orEmpty() }
                _state.update { it.copy(activeEvents = events, selectedEventId = selected) }
                if (selected.isNotBlank()) {
                    observeEventLeaderboard(selected)
                }
            }
        }
        if (isAdmin) {
            adminEventsJob?.cancel()
            adminEventsJob = viewModelScope.launch {
                eventsRepo.observeAllEventsForAdmin().collect { all ->
                    _state.update { it.copy(adminEvents = all) }
                }
            }
            refreshAdminRooms()
        }
    }

    fun selectEventForLeaderboard(eventId: String) {
        _state.update { it.copy(selectedEventId = eventId) }
        observeEventLeaderboard(eventId)
    }

    private fun observeEventLeaderboard(eventId: String) {
        leaderboardJob?.cancel()
        leaderboardJob = viewModelScope.launch {
            eventsRepo.observeEventLeaderboard(eventId).collect { rows ->
                _state.update { it.copy(eventLeaderboard = rows) }
            }
        }
    }

    // --- Admin Actions ---
    fun refreshAdminRooms() {
        if (!_state.value.isAdmin) return
        viewModelScope.launch {
            eventsRepo.listActiveRoomsForAdmin().onSuccess { rooms ->
                _state.update { it.copy(adminRooms = rooms) }
            }
        }
    }

    fun saveAdminEvent(event: LiveEventModel, featured: Boolean) {
        if (!_state.value.isAdmin) {
            showNotice("Admin privileges required")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            eventsRepo.saveEvent(event, featured)
                .onSuccess { showNotice("Event saved & live!") }
                .onFailure { showNotice("Save failed: ${it.localizedMessage}") }
            _state.update { it.copy(isBusy = false) }
        }
    }

    fun toggleAdminEvent(eventId: String, active: Boolean) {
        if (!_state.value.isAdmin) return
        viewModelScope.launch {
            eventsRepo.toggleEventActive(eventId, active)
                .onSuccess { showNotice(if (active) "Event activated" else "Event paused") }
                .onFailure { showNotice("Update failed") }
        }
    }

    fun deleteAdminEvent(eventId: String) {
        if (!_state.value.isAdmin) return
        viewModelScope.launch {
            eventsRepo.deleteEvent(eventId)
                .onSuccess { showNotice("Event deleted") }
                .onFailure { showNotice("Delete failed") }
        }
    }

    fun resetAdminLeaderboard(eventId: String) {
        if (!_state.value.isAdmin) return
        viewModelScope.launch {
            eventsRepo.resetEventLeaderboard(eventId)
                .onSuccess { count -> showNotice("Cleared $count leaderboard rows") }
                .onFailure { showNotice("Reset failed") }
        }
    }

    fun forceCloseAdminRoom(code: String) {
        if (!_state.value.isAdmin) return
        viewModelScope.launch {
            eventsRepo.forceCloseRoom(code)
                .onSuccess {
                    showNotice("Closed room $code")
                    refreshAdminRooms()
                }
        }
    }

    // --- Multiplayer Lobby & Match Actions ---
    fun createRoom(mode: MultiplayerMode, weaponId: String, skinId: String) {
        val user = authManager.currentSnapshot() ?: run {
            showNotice("Tap Continue with Google or Play as Guest first")
            return
        }
        if (!user.isFirebaseSession) {
            showNotice("Link Google Account to join live online rooms")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            val activeEventId = _state.value.activeEvents.firstOrNull()?.id.orEmpty()
            transport.createRoom(
                hostUid = user.uid,
                hostName = user.displayName,
                mode = mode,
                maxPlayers = 6,
                eventId = activeEventId,
                weaponId = weaponId,
                skinId = skinId,
                attachments = _state.value.equippedAttachments.toList()
            ).onSuccess { room ->
                attachRoomListeners(room.code, user.uid)
                localRespawnDeadlineMs = 0L
                _state.update {
                    it.copy(
                        activeRoom = room,
                        localHp = 100,
                        localAlive = true,
                        respawnSecondsLeft = 0,
                        grenadeAmmo = 3,
                        hitDebug = it.hitDebug.copy(
                            lastRaycastTarget = "NONE",
                            lastWriteStatus = "IDLE",
                            lastWriteDetail = "",
                            targetHpBefore = null,
                            targetHpAfter = null
                        )
                    )
                }
                showNotice("Room ${room.code} created!")
            }.onFailure {
                showNotice(it.localizedMessage ?: "Failed to create room")
            }
            _state.update { it.copy(isBusy = false) }
        }
    }

    fun joinRoom(codeInput: String, weaponId: String, skinId: String) {
        val user = authManager.currentSnapshot() ?: run {
            showNotice("Tap Continue with Google or Play as Guest first")
            return
        }
        if (!user.isFirebaseSession) {
            showNotice("Link Google Account to join live online rooms")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            transport.joinRoom(
                roomCode = codeInput,
                playerUid = user.uid,
                playerName = user.displayName,
                weaponId = weaponId,
                skinId = skinId,
                attachments = _state.value.equippedAttachments.toList()
            ).onSuccess { room ->
                attachRoomListeners(room.code, user.uid)
                localRespawnDeadlineMs = 0L
                _state.update {
                    it.copy(
                        activeRoom = room,
                        localHp = 100,
                        localAlive = true,
                        respawnSecondsLeft = 0,
                        grenadeAmmo = 3,
                        hitDebug = it.hitDebug.copy(
                            lastRaycastTarget = "NONE",
                            lastWriteStatus = "IDLE",
                            lastWriteDetail = "",
                            targetHpBefore = null,
                            targetHpAfter = null
                        )
                    )
                }
                showNotice("Joined room ${room.code}!")
            }.onFailure {
                showNotice(it.localizedMessage ?: "Could not join room")
            }
            _state.update { it.copy(isBusy = false) }
        }
    }

    fun toggleReady() {
        val room = _state.value.activeRoom ?: return
        val uid = authManager.currentUser()?.uid ?: return
        val cur = _state.value.players.firstOrNull { it.uid == uid }?.ready ?: false
        viewModelScope.launch {
            transport.setReady(room.code, uid, !cur)
        }
    }

    fun startMatchOrRematch(isRematch: Boolean = false) {
        val room = _state.value.activeRoom ?: return
        val uid = authManager.currentUser()?.uid ?: return
        if (room.hostUid != uid) return
        viewModelScope.launch {
            transport.updateRoomStatus(room.code, "playing", incrementRound = isRematch)
                .onSuccess {
                    localRespawnDeadlineMs = 0L
                    finalKillTriggered = false
                    _state.update {
                        it.copy(
                            localHp = 100,
                            localAlive = true,
                            respawnSecondsLeft = 0,
                            grenadeAmmo = 3,
                            showMvpSummary = false,
                            finalKillSlowMoSec = 0f,
                            finalKillBanner = null,
                            matchCoinsEarned = 0,
                            matchWinnerName = null,
                            killstreaks = if (isRematch) KillstreakManager.resetForNewMatch() else it.killstreaks
                        )
                    }
                    showNotice(if (isRematch) "Rematch started!" else "Match live!")
                }
        }
    }

    fun leaveRoom() {
        val room = _state.value.activeRoom ?: return
        val uid = authManager.currentUser()?.uid ?: return
        viewModelScope.launch {
            stopRoomListeners()
            transport.leaveRoom(room.code, uid)
            localRespawnDeadlineMs = 0L
            finalKillTriggered = false
            _state.update {
                it.copy(
                    activeRoom = null,
                    players = emptyList(),
                    combatFeed = emptyList(),
                    localAlive = true,
                    respawnSecondsLeft = 0,
                    grenadeAmmo = 3,
                    showMvpSummary = false,
                    finalKillSlowMoSec = 0f,
                    finalKillBanner = null,
                    matchWinnerName = null
                )
            }
        }
    }

    private fun triggerFinalKillSequence(winnerName: String, victimName: String, isLocalWinner: Boolean) {
        if (finalKillTriggered) return
        finalKillTriggered = true
        val st = _state.value
        val kills = st.killstreaks.totalElims
        val headshots = st.killstreaks.totalHeadshots
        val winBonus = if (isLocalWinner) 120 else 35
        val coins = (kills * 25 + headshots * 15 + winBonus).coerceAtLeast(25)
        onMatchCoinsCallback?.invoke(coins)
        _state.update {
            it.copy(
                finalKillSlowMoSec = 1.5f,
                finalKillBanner = "$winnerName → $victimName",
                matchWinnerName = if (isLocalWinner) "VICTORY • MVP" else "MATCH COMPLETE",
                matchCoinsEarned = coins,
                damageFlashAlpha = 0.25f
            )
        }
    }

    private fun attachRoomListeners(roomCode: String, uid: String) {
        stopRoomListeners()
        seenHitIds.clear()
        finalKillTriggered = false
        roomJob = viewModelScope.launch {
            transport.observeRoom(roomCode).collect { room ->
                val prevStatus = _state.value.activeRoom?.status
                _state.update { it.copy(activeRoom = room) }
                if (room?.status == "finished" && prevStatus != "finished" && !finalKillTriggered) {
                    val top = _state.value.players.maxByOrNull { it.kills }
                    triggerFinalKillSequence(
                        winnerName = top?.displayName ?: "Champion",
                        victimName = "Final Point",
                        isLocalWinner = top?.uid == uid
                    )
                }
            }
        }
        playersJob = viewModelScope.launch {
            transport.observePlayers(roomCode, uid).collect { players ->
                val me = players.firstOrNull { it.uid == uid }
                if (me != null) {
                    val isAliveNow = me.alive && me.hp > 0
                    if (!isAliveNow && localRespawnDeadlineMs == 0L) {
                        localRespawnDeadlineMs = System.currentTimeMillis() + 3000L
                    } else if (isAliveNow) {
                        localRespawnDeadlineMs = 0L
                    }
                    if (me.flinchAtMs > lastFlinchSeenMs) {
                        lastFlinchSeenMs = me.flinchAtMs
                        onDamageTakenAudioCallback?.invoke()
                        _state.update {
                            it.copy(
                                damageFlashAlpha = 0.90f,
                                hitStaggerPulse = 1.0f,
                                lastHitDirDeg = me.lastHitDirDeg
                            )
                        }
                    }
                }
                _state.update {
                    it.copy(
                        players = players,
                        localHp = me?.hp ?: it.localHp,
                        localMaxHp = me?.maxHp ?: it.localMaxHp,
                        localAlive = if (me != null) (me.alive && me.hp > 0) else it.localAlive
                    )
                }
            }
        }
        hitsJob = viewModelScope.launch {
            transport.observeHits(roomCode, uid).collect { hits ->
                val incoming = hits.filter { it.targetUid == uid && it.id !in seenHitIds }
                if (incoming.isNotEmpty()) {
                    incoming.forEach { seenHitIds.add(it.id) }
                    val latest = incoming.first()
                    onDamageTakenAudioCallback?.invoke()
                    _state.update {
                        it.copy(
                            damageFlashAlpha = 0.92f,
                            hitStaggerPulse = 1.0f,
                            lastHitDirDeg = latest.hitDirDeg
                        )
                    }
                }
            }
        }
        grenadesJob = viewModelScope.launch {
            transport.observeGrenades(roomCode, uid).collect { ev ->
                val remoteGrenade = ActiveGrenadeState(
                    id = nextFxId++,
                    posX = ev.startX,
                    posY = ev.startY,
                    posZ = ev.startZ,
                    velX = ev.velX,
                    velY = ev.velY,
                    velZ = ev.velZ,
                    spinDeg = 0f,
                    fuseRemainingSec = (ev.fuseMs / 1000f).coerceIn(0.5f, 6.0f),
                    pinPulled = true
                )
                _state.update { it.copy(activeGrenades = it.activeGrenades + remoteGrenade) }
            }
        }
        feedJob = viewModelScope.launch {
            transport.observeCombatFeed(roomCode, uid).collect { feed ->
                _state.update { it.copy(combatFeed = feed) }
            }
        }
    }

    private fun stopRoomListeners() {
        roomJob?.cancel()
        playersJob?.cancel()
        hitsJob?.cancel()
        grenadesJob?.cancel()
        feedJob?.cancel()
        roomJob = null
        playersJob = null
        hitsJob = null
        grenadesJob = null
        feedJob = null
        localRespawnDeadlineMs = 0L
    }

    suspend fun safeSignOut() {
        authManager.signOut {
            val room = _state.value.activeRoom
            val uid = authManager.currentUser()?.uid
            stopRoomListeners()
            if (room != null && uid != null) {
                transport.leaveRoom(room.code, uid)
            }
        }
    }

    // --- In-Match Combat Sync (Bullets, Hit Detection, Grenades) ---
    fun syncLocalPose(weaponId: String, skinId: String, yawDeg: Float, pitchDeg: Float, posX: Float = 0f, posY: Float = 0f) {
        val room = _state.value.activeRoom ?: return
        val user = authManager.currentSnapshot() ?: return
        val anchorId = if (_state.value.arAnchor.aligned) "anchor_aligned" else ""
        viewModelScope.launch {
            if (transport is RtdbTransport) {
                transport.pushTransform(
                    roomCode = room.code,
                    uid = user.uid,
                    posX = posX,
                    posY = posY,
                    posZ = 0f,
                    yawDeg = yawDeg,
                    pitchDeg = pitchDeg,
                    gyroYaw = yawDeg - _state.value.arAnchor.originYawDeg,
                    gyroPitch = pitchDeg - _state.value.arAnchor.originPitchDeg,
                    arAnchorId = anchorId,
                    shotSeq = localShotSeq,
                    grenadeSeq = localGrenadeSeq
                )
            } else {
                val me = _state.value.players.firstOrNull { it.uid == user.uid }
                transport.pushLocalPlayerState(
                    roomCode = room.code,
                    state = (me ?: RoomPlayerState(uid = user.uid, displayName = user.displayName)).copy(
                        memberUids = room.memberUids.ifEmpty { listOf(user.uid) },
                        weaponId = weaponId,
                        skinId = skinId,
                        attachments = _state.value.equippedAttachments.toList(),
                        yawDeg = yawDeg,
                        pitchDeg = pitchDeg,
                        posX = posX,
                        posY = posY,
                        shotSeq = localShotSeq,
                        grenadeSeq = localGrenadeSeq
                    )
                )
            }
        }
    }

    fun onLocalShotFired(weaponId: String, yawDeg: Float, pitchDeg: Float, isArCombat: Boolean) {
        val room = _state.value.activeRoom ?: return
        val user = authManager.currentSnapshot() ?: return
        if (!_state.value.localAlive) return
        localShotSeq++
        val remotes = _state.value.players.filter { it.uid != user.uid }
        val weapon = GameCatalog.weaponById(weaponId)
        val effectiveDmg = GameCatalog.effectiveDamage(weapon.power, _state.value.equippedAttachments)
        val hit = HitboxEvaluator.evaluateCenterRayHit(
            remotes = remotes,
            localYawDeg = yawDeg,
            localPitchDeg = pitchDeg,
            baseDamage = effectiveDmg,
            attachments = _state.value.equippedAttachments,
            anchor = _state.value.arAnchor
        )

        if (hit == null) {
            _state.update { st ->
                st.copy(
                    killstreaks = KillstreakManager.recordShot(st.killstreaks),
                    hitDebug = st.hitDebug.copy(
                        shotsEvaluated = st.hitDebug.shotsEvaluated + 1,
                        lastRaycastTarget = "MISS (${remotes.size} opp)"
                    )
                )
            }
        } else {
            val isHeadshot = hit.zone == HitZone.HEAD
            onHitAudioCallback?.invoke(isHeadshot, false)
            _state.update { st ->
                var nextDaily = dailyManager.increment(st.daily, MissionMetric.SHOTS_LANDED, 1)
                if (isHeadshot) nextDaily = dailyManager.increment(nextDaily, MissionMetric.GYRO_HEADSHOTS, 1)
                st.copy(
                    killstreaks = KillstreakManager.recordHit(
                        KillstreakManager.recordShot(st.killstreaks),
                        isHeadshot
                    ),
                    hitMarkerAlpha = 1f,
                    headshotMarker = isHeadshot,
                    daily = nextDaily,
                    floatingDamage = st.floatingDamage + FloatingDamageNumber(
                        id = nextFxId++,
                        text = if (isHeadshot) "-${hit.damage} CRIT" else "-${hit.damage}",
                        normX = hit.screenX,
                        normY = hit.screenY - 0.08f,
                        headshot = isHeadshot
                    ),
                    hitDebug = st.hitDebug.copy(
                        shotsEvaluated = st.hitDebug.shotsEvaluated + 1,
                        lastRaycastTarget = "${hit.target.displayName.take(12)} [${hit.zone.id.uppercase()}] -${hit.damage}",
                        lastWriteStatus = "PENDING",
                        lastWriteDetail = "writing...",
                        targetHpBefore = hit.target.hp,
                        targetHpAfter = null
                    )
                )
            }
            val dir = HitboxEvaluator.computeHitDirectionDeg(0f, 0f, hit.target.posX, hit.target.posZ)
            viewModelScope.launch {
                val res = transport.applyDamageWithTelemetry(
                    roomCode = room.code,
                    target = hit.target,
                    attackerUid = user.uid,
                    attackerName = user.displayName,
                    damage = hit.damage,
                    zone = hit.zone,
                    hitDirDeg = dir,
                    weaponId = weaponId
                )
                res.onSuccess { dmgRes ->
                    _state.update { st ->
                        st.copy(
                            hitDebug = st.hitDebug.copy(
                                lastWriteStatus = "OK",
                                lastWriteDetail = if (dmgRes.hitId.isNotBlank()) "hitId=${dmgRes.hitId.take(8)}" else "committed",
                                targetHpBefore = dmgRes.hpBefore,
                                targetHpAfter = dmgRes.hpAfter,
                                hitsConfirmed = st.hitDebug.hitsConfirmed + 1
                            )
                        )
                    }
                    if (dmgRes.eliminated) {
                        onHitAudioCallback?.invoke(isHeadshot, true)
                        _state.update { it.copy(killstreaks = KillstreakManager.recordElimination(it.killstreaks)) }
                        val me = _state.value.players.firstOrNull { it.uid == user.uid }
                        val nextKills = (me?.kills ?: 0) + 1
                        val scoreGain = if (isHeadshot) 150 else 100
                        val multiplier = _state.value.activeEvents.firstOrNull()?.rewardMultiplier ?: 1f
                        val totalGain = (scoreGain * multiplier).toInt()
                        if (me != null) {
                            transport.pushLocalPlayerState(
                                room.code,
                                me.copy(kills = nextKills, score = me.score + totalGain),
                                forceImmediate = true
                            )
                        }
                        if (room.eventId.isNotBlank()) {
                            eventsRepo.submitEventScore(
                                eventId = room.eventId,
                                uid = user.uid,
                                displayName = user.displayName,
                                scoreDelta = totalGain,
                                killsDelta = 1,
                                weaponName = weapon.name
                            )
                        }
                        if (nextKills >= 5 || _state.value.killstreaks.totalElims >= 5) {
                            transport.updateRoomStatus(room.code, "finished", incrementRound = false)
                            triggerFinalKillSequence(
                                winnerName = user.displayName,
                                victimName = hit.target.displayName,
                                isLocalWinner = true
                            )
                        } else {
                            showNotice("ELIMINATED ${hit.target.displayName} (+$totalGain)")
                        }
                    }
                }.onFailure { err ->
                    val detail = (err.localizedMessage ?: err::class.simpleName ?: "write failed").take(42)
                    _state.update { st ->
                        st.copy(
                            hitDebug = st.hitDebug.copy(
                                lastWriteStatus = "ERR",
                                lastWriteDetail = detail
                            )
                        )
                    }
                    showNotice("Hit write failed: $detail")
                }
            }
        }
        if (isArCombat) {
            syncLocalPose(weaponId, "default", yawDeg, pitchDeg)
        }
    }

    fun setCookingGrenade(cooking: Boolean) {
        if (cooking && !_state.value.cookingGrenade) {
            onGrenadePinPullCallback?.invoke()
        }
        _state.update { it.copy(cookingGrenade = cooking) }
    }

    fun throwGrenade(yawDeg: Float, pitchDeg: Float) {
        val st = _state.value
        if (st.grenadeAmmo <= 0) {
            showNotice("No grenades remaining!")
            return
        }
        onGrenadePinPullCallback?.invoke()
        localGrenadeSeq++
        val vx = (yawDeg / 55f).coerceIn(-2.2f, 2.2f)
        val vy = 4.2f + (pitchDeg / 22f).coerceIn(-1.2f, 2.6f)
        val g = ActiveGrenadeState(
            id = nextFxId++,
            posX = 0.2f,
            posY = 0.2f,
            posZ = 1.0f,
            velX = vx,
            velY = vy,
            velZ = 6.4f,
            spinDeg = 0f,
            fuseRemainingSec = 2.6f,
            pinPulled = true
        )
        _state.update {
            it.copy(
                activeGrenades = it.activeGrenades + g,
                grenadeAmmo = (it.grenadeAmmo - 1).coerceAtLeast(0),
                cookingGrenade = false
            )
        }
        val room = st.activeRoom
        val user = authManager.currentSnapshot()
        if (room != null && user != null) {
            viewModelScope.launch {
                transport.emitGrenadeEvent(
                    roomCode = room.code,
                    grenade = RoomGrenadeEvent(
                        throwerUid = user.uid,
                        throwerName = user.displayName,
                        startX = g.posX,
                        startY = g.posY,
                        startZ = g.posZ,
                        velX = g.velX,
                        velY = g.velY,
                        velZ = g.velZ,
                        fuseMs = (g.fuseRemainingSec * 1000f).toInt().coerceIn(500, 6000)
                    )
                )
                transport.emitCombatEvent(
                    room.code,
                    room.memberUids,
                    RoomCombatEvent(
                        actorUid = user.uid,
                        actorName = user.displayName,
                        eventType = "grenade",
                        damage = 0,
                        hitZone = "blast"
                    )
                )
            }
        }
    }

    private fun onGrenadeExploded(g: ActiveGrenadeState) {
        onGrenadeExplosionCallback?.invoke()
        _state.update { it.copy(explosionShakeAlpha = 1.0f) }
        val room = _state.value.activeRoom ?: return
        val user = authManager.currentSnapshot() ?: return
        val remotes = _state.value.players.filter { it.uid != user.uid && it.alive }
        remotes.forEach { target ->
            val dmg = Grenade3DMeshBuilder.computeBlastDamage(
                g.posX, g.posY, g.posZ,
                target.posX, target.posY, target.posZ.coerceAtLeast(2.2f)
            )
            if (dmg > 0) {
                viewModelScope.launch {
                    transport.applyDamageToTarget(
                        roomCode = room.code,
                        target = target,
                        attackerUid = user.uid,
                        attackerName = user.displayName,
                        damage = dmg,
                        zone = HitZone.BLAST,
                        hitDirDeg = 0f,
                        weaponId = "frag_grenade"
                    )
                }
            }
        }
    }

    private fun respawnLocalPlayer() {
        val room = _state.value.activeRoom ?: return
        val uid = authManager.currentUser()?.uid ?: return
        val me = _state.value.players.firstOrNull { it.uid == uid } ?: return
        localRespawnDeadlineMs = 0L
        viewModelScope.launch {
            transport.pushLocalPlayerState(
                room.code,
                me.copy(hp = me.maxHp, alive = true, respawnAtMs = 0L),
                forceImmediate = true
            ).onFailure {
                if (!_state.value.localAlive) {
                    localRespawnDeadlineMs = System.currentTimeMillis() + 800L
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        authManager.release()
        stopRoomListeners()
    }
}
