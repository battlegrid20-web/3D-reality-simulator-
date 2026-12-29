package com.example.firebase

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.random.Random

data class FriendRecord(
    val uid: String = "",
    val shortPlayerUid: String = "",
    val displayName: String = "",
    val isGuest: Boolean = false,
    val addedAtMs: Long = 0L
)

data class LocalGuestIdentity(
    val uid: String,
    val shortPlayerUid: String,
    val displayName: String
)

/**
 * Manages unique non-colliding player IDs (`shortPlayerUid`, e.g. `PLR-839201`),
 * persistent Guest identity metadata, and per-user Friends lists across
 * local storage and Cloud Firestore (via atomic collision-checked transactions).
 */
class PlayerIdentityManager(private val appContext: Context) {

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val db get() = FirestoreProvider.dbOrNull(appContext)
    private val playerIdsCol get() = db?.collection("player_ids")
    private val usersCol get() = db?.collection("users")

    fun getOrCreateLocalGuest(): LocalGuestIdentity {
        var uid = prefs.getString(KEY_GUEST_UID, null).orEmpty()
        var shortId = prefs.getString(KEY_GUEST_SHORT_ID, null).orEmpty()
        var name = prefs.getString(KEY_GUEST_NAME, null).orEmpty()

        if (uid.isBlank() || shortId.isBlank() || name.isBlank()) {
            val token = UUID.randomUUID().toString().replace("-", "")
            if (uid.isBlank()) uid = "guest_${token.take(16)}"
            if (shortId.isBlank()) shortId = generateShortPlayerUid()
            if (name.isBlank()) name = "Guest_${token.takeLast(4).uppercase()}"
            prefs.edit()
                .putString(KEY_GUEST_UID, uid)
                .putString(KEY_GUEST_SHORT_ID, shortId)
                .putString(KEY_GUEST_NAME, name)
                .apply()
        }
        return LocalGuestIdentity(uid = uid, shortPlayerUid = shortId, displayName = name)
    }

    fun isGuestSessionSaved(): Boolean = prefs.getBoolean(KEY_GUEST_ACTIVE, false)

    fun setGuestSessionSaved(active: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST_ACTIVE, active).apply()
    }

    fun savedPreferredShortId(): String =
        prefs.getString(KEY_GUEST_SHORT_ID, null).orEmpty()

    /**
     * Claims a unique, collision-free `shortPlayerUid` (e.g. `PLR-839201`) in Firestore
     * using `runTransaction` so two players never share the same ID.
     */
    suspend fun ensureCloudShortPlayerUid(
        uid: String,
        displayName: String,
        isGuest: Boolean,
        preferredShortId: String = ""
    ): Result<String> {
        val path = "users/$uid"
        val fsDb = db
        val users = usersCol
        val ids = playerIdsCol
        if (fsDb == null || users == null || ids == null) {
            return Result.success(
                normalizeShortId(preferredShortId).takeIf { it.matches(SHORT_ID_REGEX) }
                    ?: getOrCreateLocalGuest().shortPlayerUid
            )
        }
        return try {
            // Check if the user profile already owns a shortPlayerUid
            val userDoc = users.document(uid).get().await()
            val existingShort = (userDoc.getString("shortPlayerUid")).orEmpty()
            if (existingShort.matches(SHORT_ID_REGEX)) {
                prefs.edit().putString(KEY_GUEST_SHORT_ID, existingShort).apply()
                return Result.success(existingShort)
            }

            // Try preferred ID first (e.g., carried over when a Guest links Google Account)
            val candidates = mutableListOf<String>()
            val normalizedPreferred = normalizeShortId(preferredShortId)
            if (normalizedPreferred.matches(SHORT_ID_REGEX)) {
                candidates += normalizedPreferred
            }
            repeat(6) { candidates += generateShortPlayerUid() }

            var claimed: String? = null
            for (candidate in candidates) {
                val idRef = ids.document(candidate)
                val success = fsDb.runTransaction { tx ->
                    val snap = tx.get(idRef)
                    if (!snap.exists()) {
                        tx.set(
                            idRef,
                            mapOf(
                                "uid" to uid,
                                "shortPlayerUid" to candidate,
                                "displayName" to displayName.trim().ifBlank { "Player" }.take(40),
                                "isGuest" to isGuest,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        true
                    } else {
                        snap.getString("uid") == uid
                    }
                }.await()
                if (success) {
                    claimed = candidate
                    break
                }
            }

            val finalId = claimed ?: return Result.failure(
                IllegalStateException("Could not reserve a unique Player ID. Please retry.")
            )

            // Persist shortPlayerUid onto the user profile document
            users.document(uid).set(
                mapOf(
                    "uid" to uid,
                    "shortPlayerUid" to finalId,
                    "isGuest" to isGuest,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            prefs.edit().putString(KEY_GUEST_SHORT_ID, finalId).apply()
            Result.success(finalId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun loadLocalFriends(): List<FriendRecord> {
        val raw = prefs.getString(KEY_FRIENDS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                FriendRecord(
                    uid = obj.optString("uid"),
                    shortPlayerUid = obj.optString("shortPlayerUid"),
                    displayName = obj.optString("displayName"),
                    isGuest = obj.optBoolean("isGuest", false),
                    addedAtMs = obj.optLong("addedAtMs", 0L)
                )
            }.filter { it.shortPlayerUid.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun saveLocalFriends(list: List<FriendRecord>) {
        val arr = JSONArray()
        list.take(100).forEach { f ->
            arr.put(
                JSONObject().apply {
                    put("uid", f.uid)
                    put("shortPlayerUid", f.shortPlayerUid)
                    put("displayName", f.displayName)
                    put("isGuest", f.isGuest)
                    put("addedAtMs", f.addedAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_FRIENDS_JSON, arr.toString()).apply()
    }

    suspend fun loadFriends(ownerUid: String, isLocalGuest: Boolean): List<FriendRecord> {
        val local = loadLocalFriends()
        val users = usersCol
        if (isLocalGuest || ownerUid.isBlank() || users == null) return local
        return try {
            val snap = users.document(ownerUid).collection("friends").get().await()
            val cloud = snap.documents.map { d ->
                FriendRecord(
                    uid = d.getString("friendUid") ?: d.id,
                    shortPlayerUid = d.getString("shortPlayerUid").orEmpty(),
                    displayName = d.getString("displayName").orEmpty().ifBlank { "Player" },
                    isGuest = d.getBoolean("isGuest") ?: false,
                    addedAtMs = d.getLong("addedAtMs") ?: 0L
                )
            }.filter { it.shortPlayerUid.isNotBlank() }
            // Merge local + cloud uniquely by shortPlayerUid (keeping existing guest friends when linked)
            val merged = (cloud + local).distinctBy { it.shortPlayerUid }.sortedBy { it.displayName.lowercase() }
            saveLocalFriends(merged)
            merged
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$ownerUid/friends")
            local
        }
    }

    suspend fun migrateLocalFriendsToCloud(ownerUid: String) {
        val local = loadLocalFriends()
        val users = usersCol ?: return
        if (local.isEmpty()) return
        local.forEach { f ->
            if (f.uid.isNotBlank() && f.uid != ownerUid) {
                runCatching {
                    users.document(ownerUid).collection("friends").document(f.uid).set(
                        mapOf(
                            "friendUid" to f.uid,
                            "shortPlayerUid" to f.shortPlayerUid,
                            "displayName" to f.displayName.take(40),
                            "isGuest" to f.isGuest,
                            "addedAtMs" to f.addedAtMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                }
            }
        }
    }

    suspend fun addFriendByShortId(
        ownerUid: String,
        ownerShortId: String,
        rawInput: String,
        isLocalGuest: Boolean
    ): Result<FriendRecord> {
        val normalized = normalizeShortId(rawInput)
        if (!normalized.matches(SHORT_ID_REGEX)) {
            return Result.failure(IllegalArgumentException("Enter a valid Player ID (e.g. PLR-839201)"))
        }
        if (normalized == ownerShortId.uppercase()) {
            return Result.failure(IllegalArgumentException("That is your own Player ID"))
        }

        if (isLocalGuest) {
            val existing = loadLocalFriends()
            if (existing.any { it.shortPlayerUid == normalized }) {
                return Result.failure(IllegalArgumentException("$normalized is already in your friends list"))
            }
            val record = FriendRecord(
                uid = "pending_$normalized",
                shortPlayerUid = normalized,
                displayName = "Player_${normalized.takeLast(4)}",
                isGuest = false,
                addedAtMs = System.currentTimeMillis()
            )
            saveLocalFriends(existing + record)
            return Result.success(record)
        }

        val ids = playerIdsCol
        val users = usersCol
        if (ids == null || users == null) {
            val existing = loadLocalFriends()
            if (existing.any { it.shortPlayerUid == normalized }) {
                return Result.failure(IllegalArgumentException("$normalized is already in your friends list"))
            }
            val record = FriendRecord(
                uid = "pending_$normalized",
                shortPlayerUid = normalized,
                displayName = "Player_${normalized.takeLast(4)}",
                isGuest = false,
                addedAtMs = System.currentTimeMillis()
            )
            saveLocalFriends(existing + record)
            return Result.success(record)
        }
        return try {
            val lookup = ids.document(normalized).get().await()
            if (!lookup.exists()) {
                return Result.failure(IllegalArgumentException("Player $normalized not found"))
            }
            val friendUid = lookup.getString("uid").orEmpty()
            if (friendUid.isBlank() || friendUid == ownerUid) {
                return Result.failure(IllegalArgumentException("Cannot add this Player ID"))
            }
            val friendName = lookup.getString("displayName").orEmpty().ifBlank { "Player" }
            val friendIsGuest = lookup.getBoolean("isGuest") ?: false
            val nowMs = System.currentTimeMillis()

            users.document(ownerUid).collection("friends").document(friendUid).set(
                mapOf(
                    "friendUid" to friendUid,
                    "shortPlayerUid" to normalized,
                    "displayName" to friendName.take(40),
                    "isGuest" to friendIsGuest,
                    "addedAtMs" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            val record = FriendRecord(
                uid = friendUid,
                shortPlayerUid = normalized,
                displayName = friendName,
                isGuest = friendIsGuest,
                addedAtMs = nowMs
            )
            val updated = (loadLocalFriends().filterNot { it.shortPlayerUid == normalized }) + record
            saveLocalFriends(updated)
            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$ownerUid/friends")
            Result.failure(e)
        }
    }

    suspend fun removeFriend(ownerUid: String, friend: FriendRecord, isLocalGuest: Boolean) {
        val next = loadLocalFriends().filterNot { it.shortPlayerUid == friend.shortPlayerUid }
        saveLocalFriends(next)
        val users = usersCol
        if (users != null && !isLocalGuest && ownerUid.isNotBlank() && friend.uid.isNotBlank() && !friend.uid.startsWith("pending_")) {
            runCatching {
                users.document(ownerUid).collection("friends").document(friend.uid).delete().await()
            }.onFailure {
                if (it is CancellationException) throw it
                handleFirestoreError(it, OperationType.DELETE, "users/$ownerUid/friends/${friend.uid}")
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "strikecam_identity_prefs"
        private const val KEY_GUEST_UID = "guest_uid"
        private const val KEY_GUEST_SHORT_ID = "guest_short_id"
        private const val KEY_GUEST_NAME = "guest_name"
        private const val KEY_GUEST_ACTIVE = "guest_active"
        private const val KEY_FRIENDS_JSON = "friends_json"

        val SHORT_ID_REGEX = Regex("^PLR-[0-9]{6}$")

        fun generateShortPlayerUid(): String = "PLR-${Random.nextInt(100000, 1_000_000)}"

        fun normalizeShortId(raw: String): String {
            val cleaned = raw.trim().uppercase().replace(" ", "")
            return when {
                cleaned.matches(SHORT_ID_REGEX) -> cleaned
                cleaned.matches(Regex("^[0-9]{6}$")) -> "PLR-$cleaned"
                cleaned.startsWith("PLR") && cleaned.length == 9 && cleaned.drop(3).all(Char::isDigit) ->
                    "PLR-${cleaned.drop(3)}"
                else -> cleaned
            }
        }
    }
}
