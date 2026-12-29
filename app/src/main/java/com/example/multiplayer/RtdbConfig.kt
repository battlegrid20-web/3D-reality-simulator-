package com.example.multiplayer

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.database.FirebaseDatabase

/**
 * Resolves the Firebase Realtime Database URL safely from:
 * 1. BuildConfig.FIREBASE_DATABASE_URL (injected via .env / AI Studio Secrets panel)
 * 2. Optional `firebase_database_url` string resource (from google-services.json `firebase_url`)
 *
 * Returns null if still unset or using the YOUR_PROJECT_ID placeholder so the app
 * never crashes with an invalid DatabaseException on launch.
 */
object RtdbConfig {
    private const val TAG = "RtdbConfig"

    @Volatile
    private var cachedDb: FirebaseDatabase? = null

    fun resolveDatabaseUrl(context: Context): String? {
        val fromEnv = runCatching { BuildConfig.FIREBASE_DATABASE_URL.trim() }.getOrNull().orEmpty()
        if (isValidRtdbUrl(fromEnv)) return fromEnv.trimEnd('/')

        val resId = context.resources.getIdentifier(
            "firebase_database_url",
            "string",
            context.packageName
        )
        if (resId != 0) {
            val fromRes = runCatching { context.getString(resId).trim() }.getOrNull().orEmpty()
            if (isValidRtdbUrl(fromRes)) return fromRes.trimEnd('/')
        }
        return null
    }

    fun isConfigured(context: Context): Boolean =
        com.example.firebase.FirestoreProvider.isConfigured(context) &&
            resolveDatabaseUrl(context) != null

    fun databaseOrNull(context: Context): FirebaseDatabase? {
        if (!com.example.firebase.FirestoreProvider.isConfigured(context)) return null
        val url = resolveDatabaseUrl(context) ?: return null
        cachedDb?.let { return it }
        return synchronized(this) {
            cachedDb ?: runCatching {
                FirebaseDatabase.getInstance(url).also { cachedDb = it }
            }.onFailure { err ->
                Log.w(TAG, "Failed to initialize FirebaseDatabase for URL: $url", err)
            }.getOrNull()
        }
    }

    private fun isValidRtdbUrl(url: String): Boolean {
        if (url.isBlank()) return false
        if (url.contains("YOUR_PROJECT_ID", ignoreCase = true)) return false
        if (!url.startsWith("https://")) return false
        return url.contains("firebaseio.com", ignoreCase = true) ||
            url.contains("firebasedatabase.app", ignoreCase = true)
    }
}
