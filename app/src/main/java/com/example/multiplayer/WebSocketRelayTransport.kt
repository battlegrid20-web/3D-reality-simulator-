package com.example.multiplayer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Swap-ready stub for upgrading multiplayer from Firestore realtime sync to a
 * dedicated WebSocket relay server (15–30Hz binary/JSON frames) with zero UI changes.
 */
@Suppress("UNUSED_PARAMETER")
class WebSocketRelayTransport(
    private val relayEndpointUrl: String = ""
) : MultiplayerTransport {
    override val backendName: String = "WebSocket Relay (Upgrade Stub)"

    private fun notConfigured() =
        Result.failure<Nothing>(IllegalStateException("WebSocket relay endpoint is not configured; using FirestoreTransport."))

    override suspend fun createRoom(
        hostUid: String, hostName: String, mode: MultiplayerMode, maxPlayers: Int,
        eventId: String, weaponId: String, skinId: String, attachments: List<String>
    ): Result<MultiplayerRoom> = notConfigured()

    override suspend fun joinRoom(
        roomCode: String, playerUid: String, playerName: String,
        weaponId: String, skinId: String, attachments: List<String>
    ): Result<MultiplayerRoom> = notConfigured()

    override suspend fun leaveRoom(roomCode: String, playerUid: String): Result<Unit> = notConfigured()
    override suspend fun setReady(roomCode: String, playerUid: String, ready: Boolean): Result<Unit> = notConfigured()
    override suspend fun updateRoomStatus(roomCode: String, status: String, incrementRound: Boolean): Result<Unit> = notConfigured()
    override suspend fun pushLocalPlayerState(roomCode: String, state: RoomPlayerState, forceImmediate: Boolean): Result<Unit> = notConfigured()
    override suspend fun applyDamageToTarget(
        roomCode: String, target: RoomPlayerState, attackerUid: String, attackerName: String,
        damage: Int, zone: HitZone, hitDirDeg: Float, weaponId: String
    ): Result<Boolean> = notConfigured()
    override suspend fun emitCombatEvent(roomCode: String, memberUids: List<String>, event: RoomCombatEvent): Result<Unit> = notConfigured()

    override fun observeRoom(roomCode: String): Flow<MultiplayerRoom?> = emptyFlow()
    override fun observePlayers(roomCode: String, uid: String): Flow<List<RoomPlayerState>> = emptyFlow()
    override fun observeHits(roomCode: String, uid: String): Flow<List<RoomHitRecord>> = emptyFlow()
    override fun observeCombatFeed(roomCode: String, uid: String): Flow<List<RoomCombatEvent>> = emptyFlow()
}
