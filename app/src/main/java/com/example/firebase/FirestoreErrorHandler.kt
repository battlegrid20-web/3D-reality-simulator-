package com.example.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

/**
 * Provides the single named Firestore database instance configured in firebase_applet_config.xml.
 * NEVER uses parameterless FirebaseFirestore.getInstance().
 */
object FirestoreProvider {
    private const val TAG = "FirestoreProvider"

    @Volatile
    private var cachedDb: FirebaseFirestore? = null

    fun isConfigured(context: Context): Boolean {
        return try {
            FirebaseApp.getApps(context.applicationContext).isNotEmpty()
        } catch (_: Throwable) {
            false
        }
    }

    fun dbOrNull(context: Context): FirebaseFirestore? {
        if (!isConfigured(context)) return null
        return try {
            db(context)
        } catch (t: Throwable) {
            Log.w(TAG, "Cloud database unavailable in this build", t)
            null
        }
    }

    fun db(context: Context): FirebaseFirestore {
        return cachedDb ?: synchronized(this) {
            cachedDb ?: run {
                val appCtx = context.applicationContext
                val dbId = appCtx.getString(R.string.firestore_database_id)
                Log.d(TAG, "Initializing Firestore for database: $dbId")
                FirebaseFirestore.getInstance(dbId).also { cachedDb = it }
            }
        }
    }

    fun authOrNull(context: Context): FirebaseAuth? {
        return try {
            if (!isConfigured(context)) return null
            FirebaseAuth.getInstance()
        } catch (_: Throwable) {
            null
        }
    }

    fun auth(): FirebaseAuth = FirebaseAuth.getInstance()
}

/**
 * Structured Firestore error logger matching the app's security audit convention.
 */
fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
) {
    val auth = try { FirebaseAuth.getInstance() } catch (_: Throwable) { null }
    val user = auth?.currentUser
    val code = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
        ?.code
        ?.name ?: error::class.simpleName.orEmpty()

    val payload = buildString {
        append("{")
        append("\"error\":\"").append((error.message ?: "unknown").replace("\"", "\\\"")).append("\",")
        append("\"code\":\"").append(code).append("\",")
        append("\"operationType\":\"").append(operationType.name).append("\",")
        append("\"path\":\"").append(path.orEmpty()).append("\",")
        append("\"uid\":\"").append(user?.uid.orEmpty()).append("\",")
        append("\"emailVerified\":").append(user?.isEmailVerified ?: false)
        append("}")
    }
    Log.e("FirestoreError", payload, error)
}
