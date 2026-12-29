package com.example.firebase

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.ads.findActivity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

const val ADMIN_EMAIL_ALLOWLIST = "abhinavrai009566@gmail.com"

data class AuthUserSnapshot(
    val uid: String = "",
    val shortPlayerUid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val emailVerified: Boolean = false,
    val isGuest: Boolean = false,
    val isFirebaseSession: Boolean = true,
    val adminAccess: Boolean = false
)

sealed interface AuthUiState {
    data object Loading : AuthUiState
    data object SignedOut : AuthUiState
    data class SignedIn(val user: AuthUserSnapshot) : AuthUiState
    data class Error(val message: String) : AuthUiState
}

/**
 * Manages Firebase Authentication via Jetpack Credential Manager (Google Sign-In / account linking)
 * and persistent Guest identity state with unique shortPlayerUid.
 */
class AuthManager(private val appContext: Context) {
    private val TAG = "AuthManager"
    private val auth: FirebaseAuth? = FirestoreProvider.authOrNull(appContext)
    val identityManager = PlayerIdentityManager(appContext)
    private val credentialManager: CredentialManager? by lazy {
        runCatching { CredentialManager.create(appContext) }.getOrNull()
    }
    private val webClientId: String by lazy {
        runCatching {
            val resId = appContext.resources.getIdentifier(
                "default_web_client_id",
                "string",
                appContext.packageName
            )
            if (resId != 0) appContext.getString(resId).trim() else ""
        }.getOrDefault("")
    }

    private fun initialAuthState(): AuthUiState {
        val current = auth?.currentUser
        if (current != null) return AuthUiState.SignedIn(current.toSnapshot())
        if (identityManager.isGuestSessionSaved()) {
            return AuthUiState.SignedIn(localGuestSnapshot())
        }
        return AuthUiState.SignedOut
    }

    private val _authState = MutableStateFlow<AuthUiState>(initialAuthState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val current = firebaseAuth.currentUser
        _authState.value = when {
            current != null -> AuthUiState.SignedIn(current.toSnapshot())
            identityManager.isGuestSessionSaved() -> AuthUiState.SignedIn(localGuestSnapshot())
            else -> AuthUiState.SignedOut
        }
    }

    init {
        auth?.addAuthStateListener(authListener)
    }

    fun release() {
        auth?.removeAuthStateListener(authListener)
    }

    fun currentUser(): FirebaseUser? = auth?.currentUser

    fun currentSnapshot(): AuthUserSnapshot? = when (val st = _authState.value) {
        is AuthUiState.SignedIn -> st.user
        else -> auth?.currentUser?.toSnapshot()
    }

    private fun localGuestSnapshot(): AuthUserSnapshot {
        val g = identityManager.getOrCreateLocalGuest()
        return AuthUserSnapshot(
            uid = g.uid,
            shortPlayerUid = g.shortPlayerUid,
            displayName = g.displayName,
            email = "",
            photoUrl = "",
            emailVerified = false,
            isGuest = true,
            isFirebaseSession = false,
            adminAccess = false
        )
    }

    fun enterGuestSession(): AuthUserSnapshot {
        identityManager.setGuestSessionSaved(true)
        val snap = localGuestSnapshot()
        _authState.value = AuthUiState.SignedIn(snap)
        return snap
    }

    fun updateShortPlayerUid(shortId: String) {
        val cur = (_authState.value as? AuthUiState.SignedIn)?.user ?: return
        if (shortId.isBlank() || cur.shortPlayerUid == shortId) return
        _authState.value = AuthUiState.SignedIn(cur.copy(shortPlayerUid = shortId))
    }

    fun isVerifiedAdmin(): Boolean {
        val user = auth?.currentUser ?: return false
        return !user.isAnonymous &&
            user.isEmailVerified &&
            user.email.equals(ADMIN_EMAIL_ALLOWLIST, ignoreCase = true)
    }

    private fun FirebaseUser.toSnapshot(): AuthUserSnapshot {
        val anon = isAnonymous
        val fallbackName = if (anon) {
            "Guest_${uid.takeLast(4).uppercase()}"
        } else {
            email?.substringBefore("@")?.take(24) ?: "Player_${uid.take(4).uppercase()}"
        }
        val cachedShort = identityManager.savedPreferredShortId()
        return AuthUserSnapshot(
            uid = uid,
            shortPlayerUid = cachedShort,
            displayName = displayName?.takeIf { it.isNotBlank() } ?: fallbackName,
            email = email.orEmpty(),
            photoUrl = photoUrl?.toString().orEmpty(),
            emailVerified = isEmailVerified,
            isGuest = anon,
            isFirebaseSession = true,
            adminAccess = !anon && isEmailVerified && email.equals(ADMIN_EMAIL_ALLOWLIST, ignoreCase = true)
        )
    }

    /**
     * Silent startup attempt using GetGoogleIdOption (one option per request).
     * Quietly stays SignedOut if no saved credential is available.
     */
    suspend fun trySilentSignIn(activityContext: Context) {
        val firebaseAuth = auth ?: return
        if (firebaseAuth.currentUser != null || webClientId.isBlank()) return
        val activity = activityContext.findActivity() ?: return
        try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val cm = credentialManager ?: return
            val result = cm.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
                firebaseAuth.signInWithCredential(firebaseCred).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            // Expected when no prior authorized Google account exists.
        } catch (e: GetCredentialCancellationException) {
            Log.d(TAG, "Silent sign-in cancelled")
        } catch (e: Exception) {
            Log.d(TAG, "Silent sign-in skipped: ${e.message}")
        }
    }

    /**
     * Interactive Google Sign-In via GetSignInWithGoogleOption.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<AuthUserSnapshot> {
        val firebaseAuth = auth
        if (firebaseAuth == null || webClientId.isBlank()) {
            val err = IllegalStateException("Google Sign-In is not configured in this build. Continue as Guest.")
            _authState.value = AuthUiState.Error(err.message ?: "Sign-in unavailable")
            return Result.failure(err)
        }
        val activity = activityContext.findActivity()
            ?: return Result.failure(IllegalStateException("Activity context unavailable for Google Sign-In"))
        _authState.value = AuthUiState.Loading
        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val cm = credentialManager
                ?: throw IllegalStateException("Google Sign-In service unavailable on this device. Continue as Guest.")
            val result = cm.getCredential(activity, request)
            val credential = result.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val err = IllegalStateException("Unexpected credential type returned")
                _authState.value = AuthUiState.Error(err.message ?: "Sign-in failed")
                return Result.failure(err)
            }
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
            val existingUser = firebaseAuth.currentUser
            val authResult = if (existingUser != null && existingUser.isAnonymous) {
                try {
                    existingUser.linkWithCredential(firebaseCred).await()
                } catch (_: Exception) {
                    // If that Google account already exists in Firebase, sign into it cleanly.
                    firebaseAuth.signInWithCredential(firebaseCred).await()
                }
            } else {
                firebaseAuth.signInWithCredential(firebaseCred).await()
            }
            val user = authResult.user
                ?: throw IllegalStateException("Sign-in failed — no account returned. Please try again.")
            identityManager.setGuestSessionSaved(false)
            val snap = user.toSnapshot()
            _authState.value = AuthUiState.SignedIn(snap)
            Result.success(snap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val fallback = if (identityManager.isGuestSessionSaved()) {
                AuthUiState.SignedIn(localGuestSnapshot())
            } else {
                AuthUiState.SignedOut
            }
            _authState.value = fallback
            Result.failure(e)
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Google Sign-In credential error", e)
            val raw = e.localizedMessage.orEmpty()
            val msg = when {
                e is NoCredentialException -> "No Google account found on this device. Add one in Settings or continue as Guest."
                raw.contains("28444", ignoreCase = true) ||
                    raw.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    raw.contains("10:", ignoreCase = true) ->
                    "Google Sign-In setup incomplete (check SHA-1 & Google Auth provider). Continue as Guest."
                raw.isNotBlank() -> "$raw — You can also continue as Guest."
                else -> "Google Sign-In failed. Continue as Guest."
            }
            _authState.value = AuthUiState.Error(msg)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            _authState.value = AuthUiState.Error(e.localizedMessage ?: "Google Sign-In failed")
            Result.failure(e)
        }
    }

    /**
     * Checks Firestore /admins/{uid} in addition to verified email match.
     * Strictly denies anonymous/guest accounts from ever gaining admin access.
     */
    suspend fun checkAdminPrivilege(): Boolean {
        val user = auth?.currentUser ?: return false
        if (user.isAnonymous) return false
        if (user.isEmailVerified && user.email.equals(ADMIN_EMAIL_ALLOWLIST, ignoreCase = true)) {
            return true
        }
        val db = FirestoreProvider.dbOrNull(appContext) ?: return false
        return try {
            val doc = db
                .collection("admins")
                .document(user.uid)
                .get()
                .await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Safe sign-out wrapped in NonCancellable so active listeners tear down cleanly before auth clears.
     */
    suspend fun signOut(beforeSignOut: suspend () -> Unit = {}) {
        withContext(NonCancellable) {
            try {
                beforeSignOut()
            } catch (e: Exception) {
                Log.w(TAG, "Cleanup before sign-out failed", e)
            }
            identityManager.setGuestSessionSaved(false)
            try {
                auth?.signOut()
            } catch (e: Exception) {
                Log.w(TAG, "Sign-out error", e)
            }
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "ClearCredentialState error", e)
            }
            _authState.value = AuthUiState.SignedOut
        }
    }
}
