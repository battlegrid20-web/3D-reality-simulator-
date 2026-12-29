package com.example.firebase

import android.content.Context
import androidx.annotation.Keep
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

enum class LiveEventType(val label: String) {
    AR_SHOWDOWN("AR SHOWDOWN"),
    GYRO_CUP("GYRO CUP"),
    TEAM_BLITZ("TEAM BLITZ"),
    HEADSHOT_HOUR("HEADSHOT HOUR")
}

@Keep
data class LiveEventModel(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val active: Boolean = false,
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val eventType: LiveEventType = LiveEventType.AR_SHOWDOWN,
    val rewardMultiplier: Float = 2.0f,
    val bannerColor: String = "#2FD4F4",
    val targetScore: Int = 500
)

@Keep
data class EventLeaderboardEntry(
    val uid: String = "",
    val displayName: String = "",
    val score: Int = 0,
    val kills: Int = 0,
    val weaponName: String = ""
)

@Keep
data class ActiveRoomSummary(
    val code: String = "",
    val hostUid: String = "",
    val status: String = "waiting",
    val mode: String = "AR_COMBAT",
    val playerCount: Int = 0,
    val maxPlayers: Int = 6
)

class EventsAndAdminRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db get() = FirestoreProvider.dbOrNull(appContext)
    private val eventsCol get() = db?.collection("events")
    private val configDoc get() = db?.collection("config")?.document("live_event")
    private val roomsCol get() = db?.collection("rooms")

    fun observeActiveEvents(): Flow<List<LiveEventModel>> = callbackFlow {
        val events = eventsCol
        if (events == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = events
            .whereEqualTo("active", true)
            .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "events?active=true")
                    close(err)
                    return@addSnapshotListener
                }
                val items = snap?.documents?.map { it.toEventModel() }
                    ?.sortedByDescending { it.endTimeMs }
                    .orEmpty()
                trySend(items)
            }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException) throw error
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr != null) handleFirestoreError(fsErr, OperationType.LIST, "events")
        emit(emptyList())
    }

    fun observeAllEventsForAdmin(): Flow<List<LiveEventModel>> = callbackFlow {
        val events = eventsCol
        if (events == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = events
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "events(admin)")
                    close(err)
                    return@addSnapshotListener
                }
                val items = snap?.documents?.map { it.toEventModel() }
                    ?.sortedByDescending { it.startTimeMs }
                    .orEmpty()
                trySend(items)
            }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
    }

    fun observeEventLeaderboard(eventId: String): Flow<List<EventLeaderboardEntry>> = callbackFlow {
        val events = eventsCol
        if (events == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = events.document(eventId)
            .collection("leaderboard")
            .orderBy("score", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "events/$eventId/leaderboard")
                    close(err)
                    return@addSnapshotListener
                }
                val rows = snap?.documents?.mapNotNull { doc ->
                    val d = doc.data ?: return@mapNotNull null
                    EventLeaderboardEntry(
                        uid = (d["uid"] as? String) ?: doc.id,
                        displayName = (d["displayName"] as? String) ?: "Player",
                        score = (d["score"] as? Number)?.toInt() ?: 0,
                        kills = (d["kills"] as? Number)?.toInt() ?: 0,
                        weaponName = (d["weaponName"] as? String) ?: "PKV3 Tactical"
                    )
                }.orEmpty()
                trySend(rows)
            }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(emptyList())
    }

    suspend fun submitEventScore(
        eventId: String,
        uid: String,
        displayName: String,
        scoreDelta: Int,
        killsDelta: Int,
        weaponName: String
    ): Result<Unit> {
        if (eventId.isBlank() || uid.isBlank()) return Result.success(Unit)
        val events = eventsCol ?: return Result.success(Unit)
        val path = "events/$eventId/leaderboard/$uid"
        return try {
            val docRef = events.document(eventId).collection("leaderboard").document(uid)
            val snap = docRef.get().await()
            val prevScore = (snap.data?.get("score") as? Number)?.toInt() ?: 0
            val prevKills = (snap.data?.get("kills") as? Number)?.toInt() ?: 0
            val payload = hashMapOf<String, Any>(
                "uid" to uid,
                "displayName" to displayName.trim().ifBlank { "Player" }.take(40),
                "score" to (prevScore + scoreDelta.coerceAtLeast(0)).coerceAtMost(10_000_000),
                "kills" to (prevKills + killsDelta.coerceAtLeast(0)).coerceAtMost(100_000),
                "weaponName" to weaponName.ifBlank { "PKV3 Tactical" }.take(50),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to payload["displayName"]!!,
                        "score" to payload["score"]!!,
                        "kills" to payload["kills"]!!,
                        "weaponName" to payload["weaponName"]!!,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Admin Actions (Strictly Protected by Firestore Rules) ---
    suspend fun saveEvent(event: LiveEventModel, makeFeatured: Boolean): Result<String> {
        val events = eventsCol ?: return Result.failure(IllegalStateException("Cloud service unavailable"))
        val docId = event.id.ifBlank { events.document().id }
        val path = "events/$docId"
        return try {
            val docRef = events.document(docId)
            val existingSnap = docRef.get().await()
            val safePayload = hashMapOf<String, Any>(
                "title" to event.title.trim().take(80).ifBlank { "StrikeCam Event" },
                "subtitle" to event.subtitle.trim().take(160),
                "active" to event.active,
                "startTimeMs" to event.startTimeMs.coerceAtLeast(0L),
                "endTimeMs" to event.endTimeMs.coerceAtLeast(event.startTimeMs),
                "eventType" to event.eventType.name,
                "rewardMultiplier" to event.rewardMultiplier.coerceIn(1f, 10f).toDouble(),
                "bannerColor" to event.bannerColor.ifBlank { "#2FD4F4" }.take(16),
                "targetScore" to event.targetScore.coerceIn(10, 1_000_000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existingSnap.exists()) {
                safePayload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(safePayload).await()
            } else {
                val createdAtVal = existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
                safePayload["createdAt"] = createdAtVal
                docRef.set(safePayload).await()
            }
            if (makeFeatured) {
                configDoc?.set(
                    mapOf(
                        "activeEventId" to docId,
                        "headline" to event.title.trim().take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )?.await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleEventActive(eventId: String, active: Boolean): Result<Unit> {
        val events = eventsCol ?: return Result.failure(IllegalStateException("Cloud service unavailable"))
        return try {
            events.document(eventId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "events/$eventId")
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> {
        val events = eventsCol ?: return Result.failure(IllegalStateException("Cloud service unavailable"))
        return try {
            events.document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "events/$eventId")
            Result.failure(e)
        }
    }

    suspend fun resetEventLeaderboard(eventId: String): Result<Int> {
        val fsDb = db ?: return Result.failure(IllegalStateException("Cloud service unavailable"))
        val events = eventsCol ?: return Result.failure(IllegalStateException("Cloud service unavailable"))
        return try {
            val snap = events.document(eventId).collection("leaderboard").limit(100).get().await()
            val batch = fsDb.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(snap.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "events/$eventId/leaderboard")
            Result.failure(e)
        }
    }

    suspend fun listActiveRoomsForAdmin(): Result<List<ActiveRoomSummary>> {
        val rtdb = com.example.multiplayer.RtdbConfig.databaseOrNull(appContext)
        if (rtdb != null) {
            return try {
                val snap = rtdb.getReference("rooms").limitToLast(50).get().await()
                val list = snap.children.mapNotNull { roomSnap ->
                    val code = roomSnap.key ?: return@mapNotNull null
                    val meta = roomSnap.child("meta")
                    val count = roomSnap.child("players").childrenCount.toInt()
                    ActiveRoomSummary(
                        code = meta.child("code").getValue(String::class.java) ?: code,
                        hostUid = meta.child("hostUid").getValue(String::class.java).orEmpty(),
                        status = meta.child("status").getValue(String::class.java) ?: "waiting",
                        mode = meta.child("mode").getValue(String::class.java) ?: "AR_COMBAT",
                        playerCount = count,
                        maxPlayers = meta.child("maxPlayers").getValue(Long::class.java)?.toInt() ?: 6
                    )
                }
                Result.success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        val rooms = roomsCol ?: return Result.success(emptyList())
        return try {
            val snap = rooms.limit(50).get().await()
            val list = snap.documents.map { doc ->
                val d = doc.data.orEmpty()
                val members = (d["memberUids"] as? List<*>)?.size ?: 0
                ActiveRoomSummary(
                    code = (d["code"] as? String) ?: doc.id,
                    hostUid = (d["hostUid"] as? String).orEmpty(),
                    status = (d["status"] as? String) ?: "waiting",
                    mode = (d["mode"] as? String) ?: "AR_COMBAT",
                    playerCount = members,
                    maxPlayers = (d["maxPlayers"] as? Number)?.toInt() ?: 6
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "rooms(admin)")
            Result.failure(e)
        }
    }

    suspend fun forceCloseRoom(roomCode: String): Result<Unit> {
        val rtdb = com.example.multiplayer.RtdbConfig.databaseOrNull(appContext)
        if (rtdb != null) {
            return try {
                rtdb.getReference("rooms").child(roomCode).removeValue().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        val rooms = roomsCol ?: return Result.failure(IllegalStateException("Cloud service unavailable"))
        return try {
            rooms.document(roomCode).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "rooms/$roomCode")
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toEventModel(): LiveEventModel {
        val d = data.orEmpty()
        val rawType = d["eventType"] as? String ?: LiveEventType.AR_SHOWDOWN.name
        val type = LiveEventType.entries.firstOrNull { it.name == rawType } ?: LiveEventType.AR_SHOWDOWN
        return LiveEventModel(
            id = id,
            title = (d["title"] as? String) ?: "Live Event",
            subtitle = (d["subtitle"] as? String).orEmpty(),
            active = d["active"] as? Boolean ?: false,
            startTimeMs = (d["startTimeMs"] as? Number)?.toLong() ?: 0L,
            endTimeMs = (d["endTimeMs"] as? Number)?.toLong() ?: 0L,
            eventType = type,
            rewardMultiplier = (d["rewardMultiplier"] as? Number)?.toFloat() ?: 2.0f,
            bannerColor = (d["bannerColor"] as? String) ?: "#2FD4F4",
            targetScore = (d["targetScore"] as? Number)?.toInt() ?: 500
        )
    }
}
