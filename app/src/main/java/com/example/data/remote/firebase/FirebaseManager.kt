package com.example.data.remote.firebase

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirebaseManager private constructor(private val appContext: Context) {

    companion object {
        private const val TAG = "FirebaseManager"

        @Volatile
        private var instance: FirebaseManager? = null

        fun getInstance(context: Context): FirebaseManager {
            return instance ?: synchronized(this) {
                instance ?: FirebaseManager(context.applicationContext).also { instance = it }
            }
        }
    }

    // Lab: when BuildConfig.IS_LAB_BUILD is true, Firebase is OFF. The lab
    // runs fully on local/demo data and must never read or write the
    // production Firebase project (Auth, Firestore, Storage). No
    // google-services.json is in the lab build and FirebaseInitProvider is
    // removed (see app/src/debug/AndroidManifest.xml), so FirebaseApp is
    // never initialized. Every method below returns early in the lab
    // without touching Firebase. `auth` is lazy so constructing this
    // manager never crashes in the lab; it must not be accessed when
    // IS_LAB_BUILD is true (callers check first).
    private val isLabBuild: Boolean = BuildConfig.IS_LAB_BUILD

    val auth: FirebaseAuth by lazy { Firebase.auth }

    val firestore: FirebaseFirestore by lazy {
        val dbId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private val credentialManager: CredentialManager by lazy {
        CredentialManager.create(appContext)
    }

    fun authStateFlow(): Flow<FirebaseUser?> {
        if (isLabBuild) return kotlinx.coroutines.flow.flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                trySend(firebaseAuth.currentUser)
            }
            auth.addAuthStateListener(listener)
            trySend(auth.currentUser)
            awaitClose { auth.removeAuthStateListener(listener) }
        }
    }

    fun getCurrentUser(): FirebaseUser? = if (isLabBuild) null else auth.currentUser

    fun getCurrentUserUid(): String? = if (isLabBuild) null else auth.currentUser?.uid

    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        if (isLabBuild) return Result.failure(Exception("Google sign-in is not available in the lab."))
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            handleGoogleCredentialResponse(result)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Interactive Google Sign-In was cancelled by user or Play Services configuration", e)
            Result.failure(Exception("Sign-in was cancelled. Please select a Google account to continue."))
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials available on device", e)
            Result.failure(Exception("No Google account found on this device. Please add one in Android Settings."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed: ${e.message}", e)
            Result.failure(Exception(e.localizedMessage ?: "Google Sign-In failed. Please try again."))
        }
    }

    suspend fun attemptAutoSignIn(activityContext: Context): Result<FirebaseUser?> {
        if (isLabBuild) return Result.success(null)
        if (auth.currentUser != null) {
            return Result.success(auth.currentUser)
        }
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val authRes = handleGoogleCredentialResponse(result)
            Result.success(authRes.getOrNull())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in unavailable: ${e.javaClass.simpleName}")
            Result.success(null)
        }
    }

    private suspend fun handleGoogleCredentialResponse(
        response: GetCredentialResponse
    ): Result<FirebaseUser> {
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult: AuthResult = auth.signInWithCredential(firebaseCredential).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(Exception("Authentication succeeded, but no user profile was returned."))
            return Result.success(firebaseUser)
        }
        return Result.failure(Exception("Unsupported credential type received."))
    }

    suspend fun reauthenticateWithGoogle(activityContext: Context): Result<Unit> {
        if (isLabBuild) return Result.failure(Exception("Not available in the lab."))
        val user = auth.currentUser ?: return Result.failure(Exception("Not signed in."))
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()
            val response = credentialManager.getCredential(request = request, context = activityContext)
            val cred = response.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                user.reauthenticate(firebaseCred).await()
                Result.success(Unit)
            } else {
                Result.failure(Exception("Could not verify Google account."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut() = withContext(NonCancellable) {
        if (isLabBuild) return@withContext
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(TAG, "Credential state clear failed: ${e.message}")
        }
        auth.signOut()
    }
}
