package com.example.firebase

import android.content.Context
import com.example.gyro.AimSettings
import com.example.gyro.GyroAimMode
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class CloudUserProfile(
    val uid: String = "",
    val shortPlayerUid: String = "",
    val isGuest: Boolean = false,
    val displayName: String = "",
    val photoUrl: String = "",
    val equippedWeaponId: String = "m9_tac",
    val equippedSkinId: String = "default",
    val attachments: List<String> = emptyList(),
    val coins: Int = 0,
    val totalKills: Int = 0,
    val totalWins: Int = 0,
    val totalScore: Int = 0,
    val aimSettings: AimSettings = AimSettings(),
    val soundVolume: Float = 0.85f,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val graphicsQuality: String = "HIGH"
)

class UserProfileRepository(context: Context) {
    private val appContext = context.applicationContext
    private val usersCol get() = FirestoreProvider.dbOrNull(appContext)?.collection("users")

    suspend fun loadProfile(uid: String): Result<CloudUserProfile?> {
        val users = usersCol ?: return Result.success(null)
        val path = "users/$uid"
        return try {
            val snap = users.document(uid).get().await()
            if (!snap.exists()) return Result.success(null)
            Result.success(snap.toCloudProfile(uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun upsertProfile(
        uid: String,
        displayName: String,
        photoUrl: String,
        equippedWeaponId: String,
        equippedSkinId: String,
        attachments: List<String>,
        coins: Int,
        totalKills: Int,
        totalWins: Int,
        totalScore: Int,
        aimSettings: AimSettings,
        soundVolume: Float,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        graphicsQuality: String,
        shortPlayerUid: String = "",
        isGuest: Boolean = false
    ): Result<Unit> {
        val users = usersCol ?: return Result.success(Unit)
        val path = "users/$uid"
        return try {
            val docRef = users.document(uid)
            val exists = docRef.get().await().exists()
            val safeName = displayName.trim().ifBlank { "Operator" }.take(40)
            val payload = hashMapOf<String, Any>(
                "displayName" to safeName,
                "photoUrl" to photoUrl.take(500),
                "isGuest" to isGuest,
                "equippedWeaponId" to equippedWeaponId.take(40),
                "equippedSkinId" to equippedSkinId.take(40),
                "attachments" to attachments.take(5),
                "coins" to coins.coerceIn(0, 10_000_000),
                "totalKills" to totalKills.coerceIn(0, 1_000_000),
                "totalWins" to totalWins.coerceIn(0, 1_000_000),
                "totalScore" to totalScore.coerceIn(0, 100_000_000),
                "gyroMode" to aimSettings.gyroMode.name,
                "masterSensitivity" to aimSettings.masterSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "horizontalSensitivity" to aimSettings.horizontalSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "verticalSensitivity" to aimSettings.verticalSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "adsSensitivity" to aimSettings.adsSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "gyroSensitivity" to aimSettings.gyroSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "gyroSmoothing" to aimSettings.gyroSmoothing.coerceIn(0.0f, 0.95f).toDouble(),
                "invertTouchX" to aimSettings.invertTouchX,
                "invertTouchY" to aimSettings.invertTouchY,
                "invertGyroX" to aimSettings.invertGyroX,
                "invertGyroY" to aimSettings.invertGyroY,
                "invertArX" to aimSettings.invertArX,
                "invertArY" to aimSettings.invertArY,
                "soundVolume" to soundVolume.coerceIn(0f, 1f).toDouble(),
                "musicVolume" to aimSettings.musicVolume.coerceIn(0f, 1f).toDouble(),
                "soundEnabled" to soundEnabled,
                "hapticsEnabled" to hapticsEnabled,
                "graphicsQuality" to graphicsQuality.take(16),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (shortPlayerUid.isNotBlank()) {
                payload["shortPlayerUid"] = shortPlayerUid.take(16)
            }
            if (!exists) {
                payload["uid"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncSettingsOnly(
        uid: String,
        aimSettings: AimSettings,
        soundVolume: Float,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        graphicsQuality: String
    ): Result<Unit> {
        val users = usersCol ?: return Result.success(Unit)
        val path = "users/$uid"
        return try {
            val payload = mapOf<String, Any>(
                "gyroMode" to aimSettings.gyroMode.name,
                "masterSensitivity" to aimSettings.masterSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "horizontalSensitivity" to aimSettings.horizontalSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "verticalSensitivity" to aimSettings.verticalSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "adsSensitivity" to aimSettings.adsSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "gyroSensitivity" to aimSettings.gyroSensitivity.coerceIn(0.1f, 3.0f).toDouble(),
                "gyroSmoothing" to aimSettings.gyroSmoothing.coerceIn(0.0f, 0.95f).toDouble(),
                "invertTouchX" to aimSettings.invertTouchX,
                "invertTouchY" to aimSettings.invertTouchY,
                "invertGyroX" to aimSettings.invertGyroX,
                "invertGyroY" to aimSettings.invertGyroY,
                "invertArX" to aimSettings.invertArX,
                "invertArY" to aimSettings.invertArY,
                "soundVolume" to soundVolume.coerceIn(0f, 1f).toDouble(),
                "musicVolume" to aimSettings.musicVolume.coerceIn(0f, 1f).toDouble(),
                "soundEnabled" to soundEnabled,
                "hapticsEnabled" to hapticsEnabled,
                "graphicsQuality" to graphicsQuality.take(16),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            users.document(uid).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toCloudProfile(uid: String): CloudUserProfile {
        val d = data.orEmpty()
        val rawMode = d["gyroMode"] as? String ?: GyroAimMode.ADS_ONLY.name
        val mode = GyroAimMode.entries.firstOrNull { it.name == rawMode } ?: GyroAimMode.ADS_ONLY
        val rawAttachments = (d["attachments"] as? List<*>)?.mapNotNull { it as? String }?.take(5) ?: emptyList()

        return CloudUserProfile(
            uid = uid,
            shortPlayerUid = (d["shortPlayerUid"] as? String).orEmpty(),
            isGuest = d["isGuest"] as? Boolean ?: false,
            displayName = (d["displayName"] as? String).orEmpty(),
            photoUrl = (d["photoUrl"] as? String).orEmpty(),
            equippedWeaponId = (d["equippedWeaponId"] as? String) ?: "m9_tac",
            equippedSkinId = (d["equippedSkinId"] as? String) ?: "default",
            attachments = rawAttachments,
            coins = (d["coins"] as? Number)?.toInt() ?: 0,
            totalKills = (d["totalKills"] as? Number)?.toInt() ?: 0,
            totalWins = (d["totalWins"] as? Number)?.toInt() ?: 0,
            totalScore = (d["totalScore"] as? Number)?.toInt() ?: 0,
            aimSettings = AimSettings(
                gyroMode = mode,
                masterSensitivity = (d["masterSensitivity"] as? Number)?.toFloat() ?: 1.0f,
                horizontalSensitivity = (d["horizontalSensitivity"] as? Number)?.toFloat() ?: 1.0f,
                verticalSensitivity = (d["verticalSensitivity"] as? Number)?.toFloat() ?: 1.0f,
                adsSensitivity = (d["adsSensitivity"] as? Number)?.toFloat() ?: 0.72f,
                gyroSensitivity = (d["gyroSensitivity"] as? Number)?.toFloat() ?: 1.1f,
                gyroSmoothing = (d["gyroSmoothing"] as? Number)?.toFloat() ?: 0.42f,
                invertTouchX = d["invertTouchX"] as? Boolean ?: false,
                invertTouchY = d["invertTouchY"] as? Boolean ?: false,
                invertGyroX = d["invertGyroX"] as? Boolean ?: false,
                invertGyroY = d["invertGyroY"] as? Boolean ?: false,
                invertArX = d["invertArX"] as? Boolean ?: false,
                invertArY = d["invertArY"] as? Boolean ?: false,
                musicVolume = (d["musicVolume"] as? Number)?.toFloat() ?: 0.45f
            ),
            soundVolume = (d["soundVolume"] as? Number)?.toFloat() ?: 0.85f,
            soundEnabled = d["soundEnabled"] as? Boolean ?: true,
            hapticsEnabled = d["hapticsEnabled"] as? Boolean ?: true,
            graphicsQuality = (d["graphicsQuality"] as? String) ?: "HIGH"
        )
    }
}
