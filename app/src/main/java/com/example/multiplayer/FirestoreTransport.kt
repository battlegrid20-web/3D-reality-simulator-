package com.example.multiplayer

import android.content.Context
import com.example.firebase.FirestoreProvider
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/**
 * Active Firestore-backed [MultiplayerTransport] with 60–80ms throttled state pushes
 * and smooth client-side interpolation for transforms.
 */
class FirestoreTransport(context: Context) : MultiplayerTransport {
    override val backendName: String = "Cloud Sync (Standard)"

    private val appContext = context.applicationContext
    private val db get() = FirestoreProvider.dbOrNull(appContext)
    private val roomsCol get() = db?.collection("rooms")

    private var lastPushMs = 0L
    private val writeThrottleMs = 70L

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    override suspend fun createRoom(
        hostUid: String,
        hostName: String,
        mode: MultiplayerMode,
        maxPlayers: Int,
        eventId: String,
        weaponId: String,
        skinId: String,
        attachments: List<String>
    ): Result<MultiplayerRoom> {
        val rooms = roomsCol ?: return Result.failure(IllegalStateException("Online rooms unavailable in this build"))
        val code = generateRoomCode()
        val path = "rooms/$code"
        return try {
            val roomPayload = mapOf<String, Any>(
                "code" to code,
                "hostUid" to hostUid,
                "status" to "waiting",
                "mode" to mode.id,
                "memberUids" to listOf(hostUid),
                "maxPlayers" to maxPlayers.coerceIn(2, 8),
                "eventId" to eventId.take(80),
                "matchRound" to 1,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            rooms.document(code).set(roomPayload).await()

            val playerPayload = buildPlayerMap(
                RoomPlayerState(
                    uid = hostUid,
                    displayName = hostName.trim().ifBlank { "Host" }.take(40),
                    memberUids = listOf(hostUid),
                    ready = true,
                    alive = true,
                    hp = 100,
                    maxHp = 100,
                    weaponId = weaponId,
                    skinId = skinId,
                    attachments = attachments.take(5)
                )
            )
            rooms.document(code).collection("players").document(hostUid).set(playerPayload).await()

            Result.success(
                MultiplayerRoom(
                    code = code,
                    hostUid = hostUid,
                    status = "waiting",
                    mode = mode.id,
                    memberUids = listOf(hostUid),
                    maxPlayers = maxPlayers.coerceIn(2, 8),
                    eventId = eventId,
                    matchRound = 1
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun joinRoom(
        roomCode: String,
        playerUid: String,
        playerName: String,
        weaponId: String,
        skinId: String,
        attachments: List<String>
    ): Result<MultiplayerRoom> {
        val code = roomCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code"))
        }
        val rooms = roomsCol ?: return Result.failure(IllegalStateException("Online rooms unavailable in this build"))
        val path = "rooms/$code"
        return try {
            val roomRef = rooms.document(code)
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Room $code not found"))
            }
            val room = snap.toRoom()
            if (room.status != "waiting" && playerUid !in room.memberUids) {
                return Result.failure(IllegalStateException("Match already in progress"))
            }
            val updatedMembers = if (playerUid in room.memberUids) {
                room.memberUids
            } else {
                if (room.memberUids.size >= room.maxPlayers) {
                    return Result.failure(IllegalStateException("Room is full"))
                }
                room.memberUids + playerUid
            }

            if (updatedMembers != room.memberUids) {
                roomRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val spawnSlot = updatedMembers.indexOf(playerUid).coerceAtLeast(0)
            val spawnX = ((spawnSlot % 4) - 1.5f) * 2.2f
            val playerState = RoomPlayerState(
                uid = playerUid,
                displayName = playerName.trim().ifBlank { "Player" }.take(40),
                memberUids = updatedMembers,
                ready = false,
                alive = true,
                hp = 100,
                maxHp = 100,
                weaponId = weaponId,
                skinId = skinId,
                attachments = attachments.take(5),
                posX = spawnX
            )
            roomRef.collection("players").document(playerUid).set(buildPlayerMap(playerState)).await()

            // Best-effort memberUids sync on sibling player docs so list listeners stay aligned
            for (member in room.memberUids) {
                if (member != playerUid) {
                    try {
                        roomRef.collection("players").document(member).update(
                            mapOf(
                                "memberUids" to updatedMembers,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (_: Exception) {
                        // Peer will self-sync on next throttled update
                    }
                }
            }

            Result.success(room.copy(memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun leaveRoom(roomCode: String, playerUid: String): Result<Unit> {
        val rooms = roomsCol ?: return Result.success(Unit)
        val code = roomCode.trim().uppercase()
        return try {
            val roomRef = rooms.document(code)
            val snap = roomRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val room = snap.toRoom()
            val remaining = room.memberUids.filter { it != playerUid }
            try {
                roomRef.collection("players").document(playerUid).delete().await()
            } catch (_: Exception) {}
            if (remaining.isEmpty() && room.hostUid == playerUid) {
                roomRef.delete().await()
            } else if (remaining != room.memberUids && remaining.isNotEmpty()) {
                roomRef.update(
                    mapOf(
                        "memberUids" to remaining,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "rooms/$code")
            Result.failure(e)
        }
    }

    override suspend fun setReady(roomCode: String, playerUid: String, ready: Boolean): Result<Unit> {
        val rooms = roomsCol ?: return Result.failure(IllegalStateException("Online rooms unavailable in this build"))
        return try {
            rooms.document(roomCode).collection("players").document(playerUid)
                .update(
                    mapOf(
                        "ready" to ready,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode/players/$playerUid")
            Result.failure(e)
        }
    }

    override suspend fun updateRoomStatus(
        roomCode: String,
        status: String,
        incrementRound: Boolean
    ): Result<Unit> {
        val rooms = roomsCol ?: return Result.failure(IllegalStateException("Online rooms unavailable in this build"))
        return try {
            val roomRef = rooms.document(roomCode)
            val payload = hashMapOf<String, Any>(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (incrementRound) {
                val snap = roomRef.get().await()
                val curRound = (snap.data?.get("matchRound") as? Number)?.toInt() ?: 1
                payload["matchRound"] = (curRound + 1).coerceAtMost(999)
            }
            roomRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode")
            Result.failure(e)
        }
    }

    override suspend fun pushLocalPlayerState(
        roomCode: String,
        state: RoomPlayerState,
        forceImmediate: Boolean
    ): Result<Unit> {
        val now = System.currentTimeMillis()
        if (!forceImmediate && now - lastPushMs < writeThrottleMs) {
            return Result.success(Unit)
        }
        val rooms = roomsCol ?: return Result.success(Unit)
        lastPushMs = now
        return try {
            rooms.document(roomCode)
                .collection("players")
                .document(state.uid)
                .set(buildPlayerMap(state))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rooms/$roomCode/players/${state.uid}")
            Result.failure(e)
        }
    }

    override suspend fun applyDamageToTarget(
        roomCode: String,
        target: RoomPlayerState,
        attackerUid: String,
        attackerName: String,
        damage: Int,
        zone: HitZone,
        hitDirDeg: Float,
        weaponId: String
    ): Result<Boolean> = applyDamageWithTelemetry(
        roomCode = roomCode,
        target = target,
        attackerUid = attackerUid,
        attackerName = attackerName,
        damage = damage,
        zone = zone,
        hitDirDeg = hitDirDeg,
        weaponId = weaponId
    ).map { it.eliminated }

    override suspend fun applyDamageWithTelemetry(
        roomCode: String,
        target: RoomPlayerState,
        attackerUid: String,
        attackerName: String,
        damage: Int,
        zone: HitZone,
        hitDirDeg: Float,
        weaponId: String
    ): Result<DamageApplyResult> {
        val fsDb = db ?: return Result.failure(IllegalStateException("Online rooms unavailable in this build"))
        val rooms = roomsCol ?: return Result.failure(IllegalStateException("Online rooms unavailable in this build"))
        val clampedDmg = damage.coerceIn(1, 200)
        val now = System.currentTimeMillis()
        val targetRef = rooms.document(roomCode).collection("players").document(target.uid)
        return try {
            // Atomic transaction prevents concurrent hits from overwriting HP decrements
            val txResult = fsDb.runTransaction { tx ->
                val snap = tx.get(targetRef)
                val maxHp = ((snap.data?.get("maxHp") as? Number)?.toInt() ?: target.maxHp).coerceIn(50, 200)
                val curHp = ((snap.data?.get("hp") as? Number)?.toInt() ?: target.hp).coerceIn(0, maxHp)
                val curDeaths = (snap.data?.get("deaths") as? Number)?.toInt() ?: target.deaths
                val nextHp = (curHp - clampedDmg).coerceIn(0, maxHp)
                val didElim = curHp > 0 && nextHp == 0
                tx.update(
                    targetRef,
                    mapOf(
                        "hp" to nextHp,
                        "alive" to (nextHp > 0),
                        "deaths" to if (didElim) curDeaths + 1 else curDeaths,
                        "lastHitByUid" to attackerUid,
                        "lastHitDamage" to clampedDmg,
                        "lastHitDirDeg" to hitDirDeg.coerceIn(-360f, 360f).toDouble(),
                        "flinchAtMs" to now,
                        "respawnAtMs" to if (didElim) now + 3000L else 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                DamageApplyResult(eliminated = didElim, hpBefore = curHp, hpAfter = nextHp, maxHp = maxHp)
            }.await()

            // Dedicated real-time hit record so target device reacts instantly
            val hitRef = rooms.document(roomCode).collection("hits").add(
                mapOf(
                    "memberUids" to target.memberUids.take(8),
                    "attackerUid" to attackerUid,
                    "attackerName" to attackerName.ifBlank { "Opponent" }.take(40),
                    "targetUid" to target.uid,
                    "damage" to clampedDmg,
                    "hitZone" to zone.id,
                    "hitDirDeg" to hitDirDeg.coerceIn(-360f, 360f).toDouble(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            emitCombatEvent(
                roomCode = roomCode,
                memberUids = target.memberUids,
                event = RoomCombatEvent(
                    actorUid = attackerUid,
                    actorName = attackerName.take(40),
                    targetUid = target.uid,
                    targetName = target.displayName.take(40),
                    eventType = if (txResult.eliminated) "elim" else "hit",
                    damage = clampedDmg,
                    hitZone = zone.id
                )
            )
            Result.success(txResult.copy(hitId = hitRef.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode/players/${target.uid}")
            Result.failure(e)
        }
    }

    override suspend fun emitCombatEvent(
        roomCode: String,
        memberUids: List<String>,
        event: RoomCombatEvent
    ): Result<Unit> {
        val rooms = roomsCol ?: return Result.success(Unit)
        return try {
            val payload = hashMapOf<String, Any>(
                "memberUids" to memberUids.take(8),
                "actorUid" to event.actorUid,
                "actorName" to event.actorName.ifBlank { "Player" }.take(40),
                "targetUid" to event.targetUid.take(128),
                "targetName" to event.targetName.take(40),
                "eventType" to event.eventType,
                "damage" to event.damage.coerceIn(0, 200),
                "hitZone" to event.hitZone,
                "createdAt" to FieldValue.serverTimestamp()
            )
            rooms.document(roomCode).collection("events_feed").add(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms/$roomCode/events_feed")
            Result.failure(e)
        }
    }

    override fun observeRoom(roomCode: String): Flow<MultiplayerRoom?> = callbackFlow {
        val rooms = roomsCol
        if (rooms == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = rooms.document(roomCode).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.GET, "rooms/$roomCode")
                close(err)
                return@addSnapshotListener
            }
            trySend(if (snap != null && snap.exists()) snap.toRoom() else null)
        }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(null)
    }

    override fun observePlayers(roomCode: String, uid: String): Flow<List<RoomPlayerState>> = callbackFlow {
        val rooms = roomsCol
        if (rooms == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = rooms.document(roomCode)
            .collection("players")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "rooms/$roomCode/players")
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.map { it.toPlayerState() }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException) throw error
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr != null) handleFirestoreError(fsErr, OperationType.LIST, "rooms/$roomCode/players")
        emit(emptyList())
    }

    override fun observeHits(roomCode: String, uid: String): Flow<List<RoomHitRecord>> = callbackFlow {
        val rooms = roomsCol
        if (rooms == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = rooms.document(roomCode)
            .collection("hits")
            .whereArrayContains("memberUids", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(10)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val hits = snap?.documents?.map { doc ->
                    val d = doc.data.orEmpty()
                    RoomHitRecord(
                        id = doc.id,
                        attackerUid = (d["attackerUid"] as? String).orEmpty(),
                        attackerName = (d["attackerName"] as? String).orEmpty(),
                        targetUid = (d["targetUid"] as? String).orEmpty(),
                        damage = (d["damage"] as? Number)?.toInt() ?: 0,
                        hitZone = (d["hitZone"] as? String) ?: "torso",
                        hitDirDeg = (d["hitDirDeg"] as? Number)?.toFloat() ?: 0f,
                        createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }.orEmpty()
                trySend(hits)
            }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
    }

    override fun observeCombatFeed(roomCode: String, uid: String): Flow<List<RoomCombatEvent>> = callbackFlow {
        val rooms = roomsCol
        if (rooms == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = rooms.document(roomCode)
            .collection("events_feed")
            .whereArrayContains("memberUids", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(12)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val events = snap?.documents?.map { doc ->
                    val d = doc.data.orEmpty()
                    RoomCombatEvent(
                        id = doc.id,
                        actorUid = (d["actorUid"] as? String).orEmpty(),
                        actorName = (d["actorName"] as? String).orEmpty(),
                        targetUid = (d["targetUid"] as? String).orEmpty(),
                        targetName = (d["targetName"] as? String).orEmpty(),
                        eventType = (d["eventType"] as? String) ?: "shot",
                        damage = (d["damage"] as? Number)?.toInt() ?: 0,
                        hitZone = (d["hitZone"] as? String) ?: "none",
                        createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }.orEmpty()
                trySend(events)
            }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
    }

    private fun buildPlayerMap(s: RoomPlayerState): Map<String, Any> = mapOf(
        "uid" to s.uid,
        "displayName" to s.displayName.take(40),
        "memberUids" to s.memberUids.take(8),
        "ready" to s.ready,
        "alive" to s.alive,
        "hp" to s.hp.coerceIn(0, 200),
        "maxHp" to s.maxHp.coerceIn(50, 200),
        "score" to s.score.coerceIn(0, 1_000_000),
        "kills" to s.kills.coerceIn(0, 10_000),
        "deaths" to s.deaths.coerceIn(0, 10_000),
        "weaponId" to s.weaponId.take(40),
        "skinId" to s.skinId.take(40),
        "attachments" to s.attachments.take(5),
        "posX" to s.posX.coerceIn(-20f, 20f).toDouble(),
        "posY" to s.posY.coerceIn(-5f, 10f).toDouble(),
        "posZ" to s.posZ.coerceIn(-20f, 20f).toDouble(),
        "yawDeg" to s.yawDeg.coerceIn(-360f, 360f).toDouble(),
        "pitchDeg" to s.pitchDeg.coerceIn(-90f, 90f).toDouble(),
        "shotSeq" to s.shotSeq.coerceAtLeast(0),
        "grenadeSeq" to s.grenadeSeq.coerceAtLeast(0),
        "grenadeX" to s.grenadeX.coerceIn(-30f, 30f).toDouble(),
        "grenadeY" to s.grenadeY.coerceIn(-10f, 30f).toDouble(),
        "grenadeZ" to s.grenadeZ.coerceIn(-30f, 30f).toDouble(),
        "lastHitByUid" to s.lastHitByUid.take(128),
        "lastHitDamage" to s.lastHitDamage.coerceIn(0, 200),
        "lastHitDirDeg" to s.lastHitDirDeg.coerceIn(-360f, 360f).toDouble(),
        "flinchAtMs" to s.flinchAtMs.coerceAtLeast(0L),
        "respawnAtMs" to s.respawnAtMs.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun DocumentSnapshot.toRoom(): MultiplayerRoom {
        val d = data.orEmpty()
        return MultiplayerRoom(
            code = (d["code"] as? String) ?: id,
            hostUid = (d["hostUid"] as? String).orEmpty(),
            status = (d["status"] as? String) ?: "waiting",
            mode = (d["mode"] as? String) ?: MultiplayerMode.AR_COMBAT.id,
            memberUids = (d["memberUids"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            maxPlayers = (d["maxPlayers"] as? Number)?.toInt() ?: 6,
            eventId = (d["eventId"] as? String).orEmpty(),
            matchRound = (d["matchRound"] as? Number)?.toInt() ?: 1
        )
    }

    private fun DocumentSnapshot.toPlayerState(): RoomPlayerState {
        val d = data.orEmpty()
        return RoomPlayerState(
            uid = (d["uid"] as? String) ?: id,
            displayName = (d["displayName"] as? String) ?: "Operator",
            memberUids = (d["memberUids"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            ready = d["ready"] as? Boolean ?: false,
            alive = d["alive"] as? Boolean ?: true,
            hp = (d["hp"] as? Number)?.toInt() ?: 100,
            maxHp = (d["maxHp"] as? Number)?.toInt() ?: 100,
            score = (d["score"] as? Number)?.toInt() ?: 0,
            kills = (d["kills"] as? Number)?.toInt() ?: 0,
            deaths = (d["deaths"] as? Number)?.toInt() ?: 0,
            weaponId = (d["weaponId"] as? String) ?: "m9_tac",
            skinId = (d["skinId"] as? String) ?: "default",
            attachments = (d["attachments"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            posX = (d["posX"] as? Number)?.toFloat() ?: 0f,
            posY = (d["posY"] as? Number)?.toFloat() ?: 0f,
            posZ = (d["posZ"] as? Number)?.toFloat() ?: 0f,
            yawDeg = (d["yawDeg"] as? Number)?.toFloat() ?: 0f,
            pitchDeg = (d["pitchDeg"] as? Number)?.toFloat() ?: 0f,
            shotSeq = (d["shotSeq"] as? Number)?.toInt() ?: 0,
            grenadeSeq = (d["grenadeSeq"] as? Number)?.toInt() ?: 0,
            grenadeX = (d["grenadeX"] as? Number)?.toFloat() ?: 0f,
            grenadeY = (d["grenadeY"] as? Number)?.toFloat() ?: 0f,
            grenadeZ = (d["grenadeZ"] as? Number)?.toFloat() ?: 0f,
            lastHitByUid = (d["lastHitByUid"] as? String).orEmpty(),
            lastHitDamage = (d["lastHitDamage"] as? Number)?.toInt() ?: 0,
            lastHitDirDeg = (d["lastHitDirDeg"] as? Number)?.toFloat() ?: 0f,
            flinchAtMs = (d["flinchAtMs"] as? Number)?.toLong() ?: 0L,
            respawnAtMs = (d["respawnAtMs"] as? Number)?.toLong() ?: 0L
        )
    }
}
