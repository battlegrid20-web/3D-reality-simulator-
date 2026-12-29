package com.example.multiplayer

import android.util.Log
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.random.Random
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Firebase Realtime Database (RTDB) implementation of [MultiplayerTransport] for
 * low-latency live matches.
 *
 * RTDB Path Layout:
 * - `rooms/{roomCode}/meta`              -> hostUid, status, mode, maxPlayers, eventId, matchRound, createdAt, updatedAt
 * - `rooms/{roomCode}/players/{uid}`     -> name, isGuest, ready, alive, online, hp, maxHp, score, kills, deaths, loadout, lastSeenAt
 * - `rooms/{roomCode}/transforms/{uid}`  -> pos, rot, gyroYaw, gyroPitch, arAnchorId, shotSeq, grenadeSeq, updatedAt (50-100ms throttled)
 * - `rooms/{roomCode}/hits/{hitId}`      -> attackerUid, attackerName, targetUid, damage, hitZone, weaponId, hitDirDeg, ts
 * - `rooms/{roomCode}/grenades/{id}`     -> throwerUid, throwerName, startPos, velocity, fuseMs, ts
 * - `rooms/{roomCode}/feed/{id}`         -> lightweight combat feed entries
 */
class RtdbTransport(
    private val database: FirebaseDatabase
) : MultiplayerTransport {

    companion object {
        private const val TAG = "RtdbTransport"
        private const val TRANSFORM_THROTTLE_MS = 60L
        private const val MAX_ROOM_PLAYERS = 8
    }

    override val backendName: String = "Live Sync (60ms)"

    private val roomsRef: DatabaseReference = database.getReference("rooms")
    private val connectedRef: DatabaseReference = database.getReference(".info/connected")

    @Volatile
    private var lastTransformPushMs = 0L

    private var presenceRoomCode: String? = null
    private var presenceUid: String? = null
    private var presenceListener: ValueEventListener? = null

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    /**
     * Registers RTDB `onDisconnect()` handlers so closing the app or losing network
     * marks the player offline and clears stale transform frames automatically.
     */
    private fun bindPresence(roomCode: String, uid: String) {
        unbindPresence()
        presenceRoomCode = roomCode
        presenceUid = uid

        val playerRef = roomsRef.child(roomCode).child("players").child(uid)
        val transformRef = roomsRef.child(roomCode).child("transforms").child(uid)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                if (!connected) return
                playerRef.child("online").onDisconnect().setValue(false)
                playerRef.child("lastSeenAt").onDisconnect().setValue(ServerValue.TIMESTAMP)
                transformRef.onDisconnect().removeValue()

                playerRef.child("online").setValue(true)
                playerRef.child("lastSeenAt").setValue(ServerValue.TIMESTAMP)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Presence listener cancelled: ${error.message}")
            }
        }
        presenceListener = listener
        connectedRef.addValueEventListener(listener)
    }

    private fun unbindPresence() {
        presenceListener?.let { connectedRef.removeEventListener(it) }
        presenceListener = null
        val code = presenceRoomCode
        val uid = presenceUid
        if (!code.isNullOrBlank() && !uid.isNullOrBlank()) {
            runCatching {
                val playerRef = roomsRef.child(code).child("players").child(uid)
                val transformRef = roomsRef.child(code).child("transforms").child(uid)
                playerRef.child("online").onDisconnect().cancel()
                playerRef.child("lastSeenAt").onDisconnect().cancel()
                transformRef.onDisconnect().cancel()
            }
        }
        presenceRoomCode = null
        presenceUid = null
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
        val code = generateRoomCode()
        val safeMax = maxPlayers.coerceIn(2, MAX_ROOM_PLAYERS)
        return try {
            val metaMap = mapOf<String, Any>(
                "code" to code,
                "hostUid" to hostUid,
                "status" to "waiting",
                "mode" to mode.id,
                "maxPlayers" to safeMax,
                "eventId" to eventId.take(80),
                "matchRound" to 1,
                "createdAt" to ServerValue.TIMESTAMP,
                "updatedAt" to ServerValue.TIMESTAMP
            )
            val playerMap = buildPlayerMap(
                uid = hostUid,
                displayName = hostName.trim().ifBlank { "Host" }.take(40),
                isGuest = false,
                ready = true,
                alive = true,
                online = true,
                hp = 100,
                maxHp = 100,
                score = 0,
                kills = 0,
                deaths = 0,
                weaponId = weaponId,
                skinId = skinId,
                attachments = attachments.take(5)
            )
            val rootUpdate = hashMapOf<String, Any?>(
                "meta" to metaMap,
                "players/$hostUid" to playerMap
            )
            roomsRef.child(code).updateChildren(rootUpdate).await()
            bindPresence(code, hostUid)

            Result.success(
                MultiplayerRoom(
                    code = code,
                    hostUid = hostUid,
                    status = "waiting",
                    mode = mode.id,
                    memberUids = listOf(hostUid),
                    maxPlayers = safeMax,
                    eventId = eventId,
                    matchRound = 1
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "createRoom failed for $code", e)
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
        return try {
            val roomRef = roomsRef.child(code)
            val metaSnap = roomRef.child("meta").get().await()
            if (!metaSnap.exists()) {
                return Result.failure(IllegalStateException("Room $code not found"))
            }
            val meta = parseMeta(code, metaSnap)
            val playersSnap = roomRef.child("players").get().await()
            val memberUids = playersSnap.children.mapNotNull { it.key }.toMutableList()

            if (meta.status != "waiting" && playerUid !in memberUids) {
                return Result.failure(IllegalStateException("Match already in progress"))
            }
            if (playerUid !in memberUids && memberUids.size >= meta.maxPlayers) {
                return Result.failure(IllegalStateException("Room is full"))
            }
            if (playerUid !in memberUids) {
                memberUids.add(playerUid)
            }

            val spawnSlot = memberUids.indexOf(playerUid).coerceAtLeast(0)
            val spawnX = ((spawnSlot % 4) - 1.5f) * 2.2f

            val playerMap = buildPlayerMap(
                uid = playerUid,
                displayName = playerName.trim().ifBlank { "Player" }.take(40),
                isGuest = false,
                ready = false,
                alive = true,
                online = true,
                hp = 100,
                maxHp = 100,
                score = 0,
                kills = 0,
                deaths = 0,
                weaponId = weaponId,
                skinId = skinId,
                attachments = attachments.take(5)
            )
            val transformMap = buildTransformMap(
                posX = spawnX,
                posY = 0f,
                posZ = 0f,
                yawDeg = 0f,
                pitchDeg = 0f,
                gyroYaw = 0f,
                gyroPitch = 0f,
                arAnchorId = "",
                shotSeq = 0,
                grenadeSeq = 0
            )
            val updates = hashMapOf<String, Any?>(
                "players/$playerUid" to playerMap,
                "transforms/$playerUid" to transformMap
            )
            roomRef.updateChildren(updates).await()
            bindPresence(code, playerUid)

            Result.success(meta.copy(memberUids = memberUids))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "joinRoom failed for $code", e)
            Result.failure(e)
        }
    }

    override suspend fun leaveRoom(roomCode: String, playerUid: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        unbindPresence()
        return try {
            val roomRef = roomsRef.child(code)
            val metaSnap = roomRef.child("meta").get().await()
            if (!metaSnap.exists()) return Result.success(Unit)
            val hostUid = metaSnap.child("hostUid").getValue(String::class.java).orEmpty()

            val removalUpdates = hashMapOf<String, Any?>(
                "players/$playerUid" to null,
                "transforms/$playerUid" to null
            )
            roomRef.updateChildren(removalUpdates).await()

            val remaining = roomRef.child("players").get().await().childrenCount
            if (remaining == 0L && hostUid == playerUid) {
                roomRef.removeValue().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "leaveRoom failed for $code", e)
            Result.failure(e)
        }
    }

    override suspend fun setReady(roomCode: String, playerUid: String, ready: Boolean): Result<Unit> {
        return try {
            roomsRef.child(roomCode).child("players").child(playerUid)
                .updateChildren(
                    mapOf(
                        "ready" to ready,
                        "online" to true,
                        "lastSeenAt" to ServerValue.TIMESTAMP,
                        "updatedAt" to ServerValue.TIMESTAMP
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "setReady failed", e)
            Result.failure(e)
        }
    }

    override suspend fun updateRoomStatus(
        roomCode: String,
        status: String,
        incrementRound: Boolean
    ): Result<Unit> {
        return try {
            val metaRef = roomsRef.child(roomCode).child("meta")
            val updates = hashMapOf<String, Any?>(
                "status" to status,
                "updatedAt" to ServerValue.TIMESTAMP
            )
            if (incrementRound) {
                val curRound = metaRef.child("matchRound").get().await()
                    .getValue(Long::class.java)?.toInt() ?: 1
                updates["matchRound"] = (curRound + 1).coerceAtMost(999)
            }
            metaRef.updateChildren(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "updateRoomStatus failed", e)
            Result.failure(e)
        }
    }

    override suspend fun pushLocalPlayerState(
        roomCode: String,
        state: RoomPlayerState,
        forceImmediate: Boolean
    ): Result<Unit> {
        return try {
            val playerMap = buildPlayerMap(
                uid = state.uid,
                displayName = state.displayName.take(40),
                isGuest = state.isGuest,
                ready = state.ready,
                alive = state.alive,
                online = true,
                hp = state.hp.coerceIn(0, state.maxHp.coerceIn(50, 200)),
                maxHp = state.maxHp.coerceIn(50, 200),
                score = state.score.coerceIn(0, 1_000_000),
                kills = state.kills.coerceIn(0, 10_000),
                deaths = state.deaths.coerceIn(0, 10_000),
                weaponId = state.weaponId,
                skinId = state.skinId,
                attachments = state.attachments.take(5),
                respawnAtMs = state.respawnAtMs
            )
            roomsRef.child(roomCode).child("players").child(state.uid)
                .updateChildren(playerMap)
                .await()

            pushTransform(
                roomCode = roomCode,
                uid = state.uid,
                posX = state.posX,
                posY = state.posY,
                posZ = state.posZ,
                yawDeg = state.yawDeg,
                pitchDeg = state.pitchDeg,
                gyroYaw = state.gyroYaw,
                gyroPitch = state.gyroPitch,
                arAnchorId = state.arAnchorId,
                shotSeq = state.shotSeq,
                grenadeSeq = state.grenadeSeq,
                forceImmediate = forceImmediate
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "pushLocalPlayerState failed", e)
            Result.failure(e)
        }
    }

    override suspend fun pushTransform(
        roomCode: String,
        uid: String,
        posX: Float,
        posY: Float,
        posZ: Float,
        yawDeg: Float,
        pitchDeg: Float,
        gyroYaw: Float,
        gyroPitch: Float,
        arAnchorId: String,
        shotSeq: Int,
        grenadeSeq: Int,
        forceImmediate: Boolean
    ): Result<Unit> {
        val now = System.currentTimeMillis()
        if (!forceImmediate && now - lastTransformPushMs < TRANSFORM_THROTTLE_MS) {
            return Result.success(Unit)
        }
        lastTransformPushMs = now
        return try {
            val map = buildTransformMap(
                posX = posX,
                posY = posY,
                posZ = posZ,
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                gyroYaw = gyroYaw,
                gyroPitch = gyroPitch,
                arAnchorId = arAnchorId,
                shotSeq = shotSeq,
                grenadeSeq = grenadeSeq
            )
            roomsRef.child(roomCode).child("transforms").child(uid).setValue(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "pushTransform failed", e)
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

    /**
     * Atomically decrements target HP (clamped `0..maxHp`) via RTDB `runTransaction`,
     * captures exact `hpBefore -> hpAfter`, and pushes a dedicated hit event to
     * `rooms/{roomCode}/hits/{hitId}`.
     */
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
        val clampedDmg = damage.coerceIn(1, 200)
        val now = System.currentTimeMillis()
        val targetRef = roomsRef.child(roomCode).child("players").child(target.uid)

        return try {
            val txResult = suspendCancellableCoroutine<DamageApplyResult> { cont ->
                var didElim = false
                var capturedBefore = target.hp.coerceIn(0, target.maxHp.coerceIn(50, 200))
                var capturedAfter = (capturedBefore - clampedDmg).coerceIn(0, target.maxHp.coerceIn(50, 200))
                var capturedMax = target.maxHp.coerceIn(50, 200)

                targetRef.runTransaction(object : Transaction.Handler {
                    override fun doTransaction(currentData: MutableData): Transaction.Result {
                        // Guard against Firebase's initial optimistic null pass so we never overwrite player fields
                        if (currentData.value == null) {
                            return Transaction.success(currentData)
                        }
                        val maxHp = (currentData.child("maxHp").getValue(Long::class.java)?.toInt() ?: target.maxHp)
                            .coerceIn(50, 200)
                        val curHp = (currentData.child("hp").getValue(Long::class.java)?.toInt() ?: target.hp)
                            .coerceIn(0, maxHp)
                        val curDeaths = currentData.child("deaths").getValue(Long::class.java)?.toInt() ?: target.deaths

                        val nextHp = (curHp - clampedDmg).coerceIn(0, maxHp)
                        didElim = curHp > 0 && nextHp == 0
                        capturedBefore = curHp
                        capturedAfter = nextHp
                        capturedMax = maxHp

                        currentData.child("hp").value = nextHp
                        currentData.child("alive").value = nextHp > 0
                        if (didElim) {
                            currentData.child("deaths").value = curDeaths + 1
                            currentData.child("respawnAtMs").value = now + 3000L
                        }
                        currentData.child("lastHitByUid").value = attackerUid
                        currentData.child("lastHitDamage").value = clampedDmg
                        currentData.child("lastHitDirDeg").value = hitDirDeg.coerceIn(-360f, 360f).toDouble()
                        currentData.child("flinchAtMs").value = now
                        currentData.child("updatedAt").value = ServerValue.TIMESTAMP
                        return Transaction.success(currentData)
                    }

                    override fun onComplete(
                        error: DatabaseError?,
                        committed: Boolean,
                        snapshot: DataSnapshot?
                    ) {
                        if (!cont.isActive) return
                        if (error != null) {
                            cont.resumeWith(Result.failure(error.toException()))
                        } else if (!committed) {
                            cont.resumeWith(Result.failure(IllegalStateException("HP transaction aborted")))
                        } else {
                            cont.resume(
                                DamageApplyResult(
                                    eliminated = didElim,
                                    hpBefore = capturedBefore,
                                    hpAfter = capturedAfter,
                                    maxHp = capturedMax
                                )
                            )
                        }
                    }
                })
            }

            // Dedicated real-time hit event pushed under rooms/{roomCode}/hits/{hitId}
            val hitMap = mapOf<String, Any>(
                "attackerUid" to attackerUid,
                "attackerName" to attackerName.ifBlank { "Opponent" }.take(40),
                "targetUid" to target.uid,
                "damage" to clampedDmg,
                "hitZone" to zone.id,
                "weaponId" to weaponId.take(40),
                "hitDirDeg" to hitDirDeg.coerceIn(-360f, 360f).toDouble(),
                "ts" to ServerValue.TIMESTAMP
            )
            val hitRef = roomsRef.child(roomCode).child("hits").push()
            val hitId = hitRef.key.orEmpty()
            hitRef.setValue(hitMap).await()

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
            Result.success(txResult.copy(hitId = hitId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "applyDamageWithTelemetry failed", e)
            Result.failure(e)
        }
    }

    override suspend fun emitGrenadeEvent(
        roomCode: String,
        grenade: RoomGrenadeEvent
    ): Result<Unit> {
        return try {
            val map = mapOf<String, Any>(
                "throwerUid" to grenade.throwerUid,
                "throwerName" to grenade.throwerName.ifBlank { "Player" }.take(40),
                "startPos" to mapOf(
                    "x" to grenade.startX.coerceIn(-30f, 30f).toDouble(),
                    "y" to grenade.startY.coerceIn(-10f, 30f).toDouble(),
                    "z" to grenade.startZ.coerceIn(-30f, 30f).toDouble()
                ),
                "velocity" to mapOf(
                    "x" to grenade.velX.coerceIn(-20f, 20f).toDouble(),
                    "y" to grenade.velY.coerceIn(-20f, 20f).toDouble(),
                    "z" to grenade.velZ.coerceIn(-20f, 20f).toDouble()
                ),
                "fuseMs" to grenade.fuseMs.coerceIn(500, 6000),
                "ts" to ServerValue.TIMESTAMP
            )
            roomsRef.child(roomCode).child("grenades").push().setValue(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "emitGrenadeEvent failed", e)
            Result.failure(e)
        }
    }

    override suspend fun emitCombatEvent(
        roomCode: String,
        memberUids: List<String>,
        event: RoomCombatEvent
    ): Result<Unit> {
        return try {
            val map = mapOf<String, Any>(
                "actorUid" to event.actorUid,
                "actorName" to event.actorName.ifBlank { "Player" }.take(40),
                "targetUid" to event.targetUid.take(128),
                "targetName" to event.targetName.take(40),
                "eventType" to event.eventType,
                "damage" to event.damage.coerceIn(0, 200),
                "hitZone" to event.hitZone,
                "ts" to ServerValue.TIMESTAMP
            )
            roomsRef.child(roomCode).child("feed").push().setValue(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "emitCombatEvent failed", e)
            Result.failure(e)
        }
    }

    override fun observeRoom(roomCode: String): Flow<MultiplayerRoom?> = callbackFlow {
        val roomRef = roomsRef.child(roomCode)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val metaSnap = snapshot.child("meta")
                if (!metaSnap.exists()) {
                    trySend(null)
                    return
                }
                val members = snapshot.child("players").children.mapNotNull { it.key }
                trySend(parseMeta(roomCode, metaSnap).copy(memberUids = members))
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        roomRef.addValueEventListener(listener)
        awaitClose { roomRef.removeEventListener(listener) }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(null)
    }

    /**
     * Merges `rooms/{roomCode}/players` and high-frequency `rooms/{roomCode}/transforms`
     * into a unified `List<RoomPlayerState>` stream so consumers stay backend-agnostic.
     */
    override fun observePlayers(roomCode: String, uid: String): Flow<List<RoomPlayerState>> = callbackFlow {
        val playersRef = roomsRef.child(roomCode).child("players")
        val transformsRef = roomsRef.child(roomCode).child("transforms")

        var latestPlayers = emptyMap<String, RoomPlayerState>()
        var latestTransforms = emptyMap<String, TransformSample>()

        fun emitMerged() {
            val allMembers = latestPlayers.keys.toList()
            val merged = latestPlayers.values.map { p ->
                val t = latestTransforms[p.uid]
                if (t != null) {
                    p.copy(
                        memberUids = allMembers,
                        posX = t.posX,
                        posY = t.posY,
                        posZ = t.posZ,
                        yawDeg = t.yawDeg,
                        pitchDeg = t.pitchDeg,
                        gyroYaw = t.gyroYaw,
                        gyroPitch = t.gyroPitch,
                        arAnchorId = t.arAnchorId,
                        shotSeq = t.shotSeq,
                        grenadeSeq = t.grenadeSeq
                    )
                } else {
                    p.copy(memberUids = allMembers)
                }
            }
            trySend(merged)
        }

        val pListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = linkedMapOf<String, RoomPlayerState>()
                snapshot.children.forEach { child ->
                    val key = child.key ?: return@forEach
                    map[key] = parsePlayer(key, child)
                }
                latestPlayers = map
                emitMerged()
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        val tListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = linkedMapOf<String, TransformSample>()
                snapshot.children.forEach { child ->
                    val key = child.key ?: return@forEach
                    map[key] = parseTransform(child)
                }
                latestTransforms = map
                emitMerged()
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "transforms listener cancelled: ${error.message}")
            }
        }

        playersRef.addValueEventListener(pListener)
        transformsRef.addValueEventListener(tListener)
        awaitClose {
            playersRef.removeEventListener(pListener)
            transformsRef.removeEventListener(tListener)
        }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
    }

    override fun observeHits(roomCode: String, uid: String): Flow<List<RoomHitRecord>> = callbackFlow {
        val hitsQuery = roomsRef.child(roomCode).child("hits").limitToLast(15)
        val buffer = ArrayDeque<RoomHitRecord>()
        val existingKeys = mutableSetOf<String>()
        var initialSnapshotLoaded = false

        // Skip pre-existing hits using an initial barrier (prevents wall-clock skew drops between devices!)
        val seedListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                snapshot.children.forEach { child ->
                    child.key?.let { existingKeys.add(it) }
                }
                initialSnapshotLoaded = true
            }

            override fun onCancelled(error: DatabaseError) {
                initialSnapshotLoaded = true
            }
        }
        hitsQuery.addListenerForSingleValueEvent(seedListener)

        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val key = snapshot.key ?: return
                if (!initialSnapshotLoaded || key in existingKeys) return
                existingKeys.add(key)
                val rec = parseHit(snapshot) ?: return
                buffer.addFirst(rec)
                while (buffer.size > 15) buffer.removeLast()
                trySend(buffer.toList())
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        hitsQuery.addChildEventListener(listener)
        awaitClose {
            hitsQuery.removeEventListener(seedListener)
            hitsQuery.removeEventListener(listener)
        }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
    }

    override fun observeGrenades(roomCode: String, uid: String): Flow<RoomGrenadeEvent> = callbackFlow {
        val startMs = System.currentTimeMillis() - 1500L
        val grenQuery = roomsRef.child(roomCode).child("grenades").limitToLast(10)
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val ev = parseGrenade(snapshot) ?: return
                if (ev.throwerUid != uid && ev.tsMs >= startMs) {
                    trySend(ev)
                }
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "grenades listener cancelled: ${error.message}")
            }
        }
        grenQuery.addChildEventListener(listener)
        awaitClose { grenQuery.removeEventListener(listener) }
    }.catch { error ->
        if (error is CancellationException) throw error
    }

    override fun observeCombatFeed(roomCode: String, uid: String): Flow<List<RoomCombatEvent>> = callbackFlow {
        val feedQuery = roomsRef.child(roomCode).child("feed").limitToLast(12)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val items = snapshot.children.mapNotNull { child ->
                    RoomCombatEvent(
                        id = child.key.orEmpty(),
                        actorUid = child.child("actorUid").getValue(String::class.java).orEmpty(),
                        actorName = child.child("actorName").getValue(String::class.java).orEmpty(),
                        targetUid = child.child("targetUid").getValue(String::class.java).orEmpty(),
                        targetName = child.child("targetName").getValue(String::class.java).orEmpty(),
                        eventType = child.child("eventType").getValue(String::class.java) ?: "shot",
                        damage = child.child("damage").getValue(Long::class.java)?.toInt() ?: 0,
                        hitZone = child.child("hitZone").getValue(String::class.java) ?: "none",
                        createdAtMs = child.child("ts").getValue(Long::class.java) ?: System.currentTimeMillis()
                    )
                }.sortedByDescending { it.createdAtMs }
                trySend(items)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        feedQuery.addValueEventListener(listener)
        awaitClose { feedQuery.removeEventListener(listener) }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
    }

    // --- Mapping helpers ---
    private data class TransformSample(
        val posX: Float = 0f,
        val posY: Float = 0f,
        val posZ: Float = 0f,
        val yawDeg: Float = 0f,
        val pitchDeg: Float = 0f,
        val gyroYaw: Float = 0f,
        val gyroPitch: Float = 0f,
        val arAnchorId: String = "",
        val shotSeq: Int = 0,
        val grenadeSeq: Int = 0
    )

    private fun buildPlayerMap(
        uid: String,
        displayName: String,
        isGuest: Boolean,
        ready: Boolean,
        alive: Boolean,
        online: Boolean,
        hp: Int,
        maxHp: Int,
        score: Int,
        kills: Int,
        deaths: Int,
        weaponId: String,
        skinId: String,
        attachments: List<String>,
        respawnAtMs: Long = 0L
    ): Map<String, Any> = mapOf(
        "uid" to uid,
        "name" to displayName,
        "isGuest" to isGuest,
        "ready" to ready,
        "alive" to alive,
        "online" to online,
        "hp" to hp,
        "maxHp" to maxHp,
        "score" to score,
        "kills" to kills,
        "deaths" to deaths,
        "loadout" to mapOf(
            "weaponId" to weaponId.take(40),
            "skinId" to skinId.take(40),
            "attachments" to attachments.take(5)
        ),
        "respawnAtMs" to respawnAtMs.coerceAtLeast(0L),
        "lastSeenAt" to ServerValue.TIMESTAMP,
        "updatedAt" to ServerValue.TIMESTAMP
    )

    private fun buildTransformMap(
        posX: Float,
        posY: Float,
        posZ: Float,
        yawDeg: Float,
        pitchDeg: Float,
        gyroYaw: Float,
        gyroPitch: Float,
        arAnchorId: String,
        shotSeq: Int,
        grenadeSeq: Int
    ): Map<String, Any> = mapOf(
        "pos" to mapOf(
            "x" to posX.coerceIn(-20f, 20f).toDouble(),
            "y" to posY.coerceIn(-5f, 10f).toDouble(),
            "z" to posZ.coerceIn(-20f, 20f).toDouble()
        ),
        "rot" to mapOf(
            "yaw" to yawDeg.coerceIn(-360f, 360f).toDouble(),
            "pitch" to pitchDeg.coerceIn(-90f, 90f).toDouble()
        ),
        "gyroYaw" to gyroYaw.coerceIn(-360f, 360f).toDouble(),
        "gyroPitch" to gyroPitch.coerceIn(-90f, 90f).toDouble(),
        "arAnchorId" to arAnchorId.take(64),
        "shotSeq" to shotSeq.coerceAtLeast(0),
        "grenadeSeq" to grenadeSeq.coerceAtLeast(0),
        "updatedAt" to ServerValue.TIMESTAMP
    )

    private fun parseMeta(roomCode: String, snap: DataSnapshot): MultiplayerRoom = MultiplayerRoom(
        code = snap.child("code").getValue(String::class.java) ?: roomCode,
        hostUid = snap.child("hostUid").getValue(String::class.java).orEmpty(),
        status = snap.child("status").getValue(String::class.java) ?: "waiting",
        mode = snap.child("mode").getValue(String::class.java) ?: MultiplayerMode.AR_COMBAT.id,
        maxPlayers = snap.child("maxPlayers").getValue(Long::class.java)?.toInt() ?: 6,
        eventId = snap.child("eventId").getValue(String::class.java).orEmpty(),
        matchRound = snap.child("matchRound").getValue(Long::class.java)?.toInt() ?: 1
    )

    private fun parsePlayer(key: String, snap: DataSnapshot): RoomPlayerState {
        val loadout = snap.child("loadout")
        val attachList = loadout.child("attachments").children.mapNotNull {
            it.getValue(String::class.java)
        }
        return RoomPlayerState(
            uid = snap.child("uid").getValue(String::class.java) ?: key,
            displayName = snap.child("name").getValue(String::class.java) ?: "Operator",
            isGuest = snap.child("isGuest").getValue(Boolean::class.java) ?: false,
            online = snap.child("online").getValue(Boolean::class.java) ?: true,
            ready = snap.child("ready").getValue(Boolean::class.java) ?: false,
            alive = snap.child("alive").getValue(Boolean::class.java) ?: true,
            hp = snap.child("hp").getValue(Long::class.java)?.toInt() ?: 100,
            maxHp = snap.child("maxHp").getValue(Long::class.java)?.toInt() ?: 100,
            score = snap.child("score").getValue(Long::class.java)?.toInt() ?: 0,
            kills = snap.child("kills").getValue(Long::class.java)?.toInt() ?: 0,
            deaths = snap.child("deaths").getValue(Long::class.java)?.toInt() ?: 0,
            weaponId = loadout.child("weaponId").getValue(String::class.java) ?: "m9_tac",
            skinId = loadout.child("skinId").getValue(String::class.java) ?: "default",
            attachments = attachList,
            lastHitByUid = snap.child("lastHitByUid").getValue(String::class.java).orEmpty(),
            lastHitDamage = snap.child("lastHitDamage").getValue(Long::class.java)?.toInt() ?: 0,
            lastHitDirDeg = snap.child("lastHitDirDeg").getValue(Double::class.java)?.toFloat() ?: 0f,
            flinchAtMs = snap.child("flinchAtMs").getValue(Long::class.java) ?: 0L,
            respawnAtMs = snap.child("respawnAtMs").getValue(Long::class.java) ?: 0L,
            lastSeenAtMs = snap.child("lastSeenAt").getValue(Long::class.java) ?: 0L
        )
    }

    private fun parseTransform(snap: DataSnapshot): TransformSample {
        val pos = snap.child("pos")
        val rot = snap.child("rot")
        return TransformSample(
            posX = pos.child("x").getValue(Double::class.java)?.toFloat() ?: 0f,
            posY = pos.child("y").getValue(Double::class.java)?.toFloat() ?: 0f,
            posZ = pos.child("z").getValue(Double::class.java)?.toFloat() ?: 0f,
            yawDeg = rot.child("yaw").getValue(Double::class.java)?.toFloat() ?: 0f,
            pitchDeg = rot.child("pitch").getValue(Double::class.java)?.toFloat() ?: 0f,
            gyroYaw = snap.child("gyroYaw").getValue(Double::class.java)?.toFloat() ?: 0f,
            gyroPitch = snap.child("gyroPitch").getValue(Double::class.java)?.toFloat() ?: 0f,
            arAnchorId = snap.child("arAnchorId").getValue(String::class.java).orEmpty(),
            shotSeq = snap.child("shotSeq").getValue(Long::class.java)?.toInt() ?: 0,
            grenadeSeq = snap.child("grenadeSeq").getValue(Long::class.java)?.toInt() ?: 0
        )
    }

    private fun parseHit(snap: DataSnapshot): RoomHitRecord? {
        val id = snap.key ?: return null
        return RoomHitRecord(
            id = id,
            attackerUid = snap.child("attackerUid").getValue(String::class.java).orEmpty(),
            attackerName = snap.child("attackerName").getValue(String::class.java).orEmpty(),
            targetUid = snap.child("targetUid").getValue(String::class.java).orEmpty(),
            damage = snap.child("damage").getValue(Long::class.java)?.toInt() ?: 0,
            hitZone = snap.child("hitZone").getValue(String::class.java) ?: "torso",
            weaponId = snap.child("weaponId").getValue(String::class.java).orEmpty(),
            hitDirDeg = snap.child("hitDirDeg").getValue(Double::class.java)?.toFloat() ?: 0f,
            createdAtMs = snap.child("ts").getValue(Long::class.java) ?: System.currentTimeMillis()
        )
    }

    private fun parseGrenade(snap: DataSnapshot): RoomGrenadeEvent? {
        val id = snap.key ?: return null
        val start = snap.child("startPos")
        val vel = snap.child("velocity")
        return RoomGrenadeEvent(
            id = id,
            throwerUid = snap.child("throwerUid").getValue(String::class.java).orEmpty(),
            throwerName = snap.child("throwerName").getValue(String::class.java).orEmpty(),
            startX = start.child("x").getValue(Double::class.java)?.toFloat() ?: 0f,
            startY = start.child("y").getValue(Double::class.java)?.toFloat() ?: 0f,
            startZ = start.child("z").getValue(Double::class.java)?.toFloat() ?: 1f,
            velX = vel.child("x").getValue(Double::class.java)?.toFloat() ?: 0f,
            velY = vel.child("y").getValue(Double::class.java)?.toFloat() ?: 4f,
            velZ = vel.child("z").getValue(Double::class.java)?.toFloat() ?: 6f,
            fuseMs = snap.child("fuseMs").getValue(Long::class.java)?.toInt() ?: 2600,
            tsMs = snap.child("ts").getValue(Long::class.java) ?: System.currentTimeMillis()
        )
    }
}
