package com.example.multiplayer

import kotlinx.coroutines.flow.Flow

/**
 * Swap-ready transport interface separating game logic from networking backend.
 * Primary live match implementation: [RtdbTransport] (Firebase Realtime Database).
 * Fallback when `FIREBASE_DATABASE_URL` is unset: [FirestoreTransport].
 * Future low-latency relay stub: [WebSocketRelayTransport].
 */
interface MultiplayerTransport {
    val backendName: String

    suspend fun createRoom(
        hostUid: String,
        hostName: String,
        mode: MultiplayerMode,
        maxPlayers: Int,
        eventId: String,
        weaponId: String,
        skinId: String,
        attachments: List<String>
    ): Result<MultiplayerRoom>

    suspend fun joinRoom(
        roomCode: String,
        playerUid: String,
        playerName: String,
        weaponId: String,
        skinId: String,
        attachments: List<String>
    ): Result<MultiplayerRoom>

    suspend fun leaveRoom(roomCode: String, playerUid: String): Result<Unit>

    suspend fun setReady(roomCode: String, playerUid: String, ready: Boolean): Result<Unit>

    suspend fun updateRoomStatus(
        roomCode: String,
        status: String,
        incrementRound: Boolean = false
    ): Result<Unit>

    suspend fun pushLocalPlayerState(
        roomCode: String,
        state: RoomPlayerState,
        forceImmediate: Boolean = false
    ): Result<Unit>

    suspend fun pushTransform(
        roomCode: String,
        uid: String,
        posX: Float,
        posY: Float,
        posZ: Float,
        yawDeg: Float,
        pitchDeg: Float,
        gyroYaw: Float = yawDeg,
        gyroPitch: Float = pitchDeg,
        arAnchorId: String = "",
        shotSeq: Int = 0,
        grenadeSeq: Int = 0,
        forceImmediate: Boolean = false
    ): Result<Unit> = Result.success(Unit)

    suspend fun applyDamageToTarget(
        roomCode: String,
        target: RoomPlayerState,
        attackerUid: String,
        attackerName: String,
        damage: Int,
        zone: HitZone,
        hitDirDeg: Float,
        weaponId: String = ""
    ): Result<Boolean> // returns true if target was eliminated

    suspend fun applyDamageWithTelemetry(
        roomCode: String,
        target: RoomPlayerState,
        attackerUid: String,
        attackerName: String,
        damage: Int,
        zone: HitZone,
        hitDirDeg: Float,
        weaponId: String = ""
    ): Result<DamageApplyResult> = applyDamageToTarget(
        roomCode = roomCode,
        target = target,
        attackerUid = attackerUid,
        attackerName = attackerName,
        damage = damage,
        zone = zone,
        hitDirDeg = hitDirDeg,
        weaponId = weaponId
    ).map { elim ->
        val before = target.hp.coerceIn(0, target.maxHp.coerceAtLeast(1))
        val after = (before - damage.coerceIn(1, 200)).coerceIn(0, target.maxHp.coerceAtLeast(1))
        DamageApplyResult(eliminated = elim, hpBefore = before, hpAfter = after, maxHp = target.maxHp)
    }

    suspend fun emitGrenadeEvent(
        roomCode: String,
        grenade: RoomGrenadeEvent
    ): Result<Unit> = Result.success(Unit)

    suspend fun emitCombatEvent(
        roomCode: String,
        memberUids: List<String>,
        event: RoomCombatEvent
    ): Result<Unit>

    fun observeRoom(roomCode: String): Flow<MultiplayerRoom?>
    fun observePlayers(roomCode: String, uid: String): Flow<List<RoomPlayerState>>
    fun observeHits(roomCode: String, uid: String): Flow<List<RoomHitRecord>>
    fun observeGrenades(roomCode: String, uid: String): Flow<RoomGrenadeEvent> = kotlinx.coroutines.flow.emptyFlow()
    fun observeCombatFeed(roomCode: String, uid: String): Flow<List<RoomCombatEvent>>
}
