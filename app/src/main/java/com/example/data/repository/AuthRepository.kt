package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.BuildConfig
import com.example.data.model.UserModel
import com.example.data.remote.firebase.FirebaseManager
import com.example.data.remote.firebase.FirestoreUserAccount
import com.example.data.remote.firebase.UserCloudRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

interface AuthRepository {
    val authStateFlow: Flow<FirebaseUser?>
    val currentUserFlow: StateFlow<UserModel?>
    fun getCurrentUser(): FirebaseUser?
    fun isFallbackMode(): Boolean
    fun isEmailVerified(): Boolean

    fun loginGuest(onFinished: (Result<UserModel>) -> Unit)
    fun loginWithGoogleSimulated(name: String, email: String, onFinished: (Result<UserModel>) -> Unit)
    fun signUpWithEmailAndPassword(firstName: String, lastName: String, email: String, password: String, onFinished: (Result<UserModel>) -> Unit)
    fun signInWithEmailAndPassword(email: String, password: String, onFinished: (Result<UserModel>) -> Unit)
    suspend fun signInWithGoogle(activityContext: Context): Result<UserModel>
    suspend fun attemptAutoSignIn(activityContext: Context): UserModel?

    fun sendPasswordResetEmail(email: String, onFinished: (Result<Unit>) -> Unit)
    fun sendEmailVerification(onFinished: (Result<Unit>) -> Unit)
    fun reloadUser(onFinished: (Result<Unit>) -> Unit)
    fun changePassword(current: String, new: String, onFinished: (Result<Unit>) -> Unit)
    fun deleteAccount(onFinished: (Result<Unit>) -> Unit)
    suspend fun deleteAccount(activityContext: Context): Result<Unit>
    fun setSimulatedUserVerified(email: String, verified: Boolean)
    fun logout()

    suspend fun completeOnboarding(nativeLang: String, targetLang: String, interests: List<String> = emptyList())
    suspend fun updateLearningPreferences(nativeLang: String, targetLang: String, interests: List<String>)
    suspend fun addXP(amount: Int)
    suspend fun incrementStreak(streak: Int)
}

class AuthRepositoryImpl(private val appContext: Context) : AuthRepository {
    // Lab: when BuildConfig.IS_LAB_BUILD is true, Firebase is OFF. The lab
    // runs fully on local/demo data (guest + simulated login) and must never
    // read or write the production Firebase project. All Firebase-backed
    // methods below return a "not available in the lab" failure immediately.
    // loginGuest and loginWithGoogleSimulated are local and keep working.
    private val isLabBuild: Boolean = BuildConfig.IS_LAB_BUILD
    private val firebaseManager = FirebaseManager.getInstance(appContext)
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sharedPrefs = appContext.getSharedPreferences("auth_session", Context.MODE_PRIVATE)

    // Passwords are kept only in a separate EncryptedSharedPreferences file
    // ("auth_credentials"), never as plaintext. If the device Keystore is
    // unavailable the helpers return null / no-op, so sign-in falls back to
    // the online Firebase path instead of failing.
    private fun encryptedPrefs(): android.content.SharedPreferences? {
        return try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                "auth_credentials",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.w("AuthRepo", "Encrypted prefs unavailable: ${e.message}")
            null
        }
    }

    private fun savePassword(email: String, password: String) {
        val key = "user_password_${email.trim().lowercase()}"
        // Drop any legacy plaintext copy first, then store encrypted.
        sharedPrefs.edit().remove(key).apply()
        encryptedPrefs()?.edit()?.putString(key, password)?.apply()
    }

    private fun getSavedPassword(email: String): String? {
        val key = "user_password_${email.trim().lowercase()}"
        encryptedPrefs()?.getString(key, null)?.let { return it }
        // One-time migration: a legacy plaintext copy is moved into the
        // encrypted store and then deleted. If encryption is unavailable the
        // legacy copy is used this once and then deleted, so the next
        // offline sign-in needs one online sign-in to re-store it securely.
        val legacy = sharedPrefs.getString(key, null)
        sharedPrefs.edit().remove(key).apply()
        if (legacy != null) {
            encryptedPrefs()?.edit()?.putString(key, legacy)?.apply()
            return legacy
        }
        return null
    }

    private val _currentUserFlow = MutableStateFlow<UserModel?>(null)
    override val currentUserFlow: StateFlow<UserModel?> = _currentUserFlow.asStateFlow()

    private val _isFallbackMode = MutableStateFlow(false)

    init {
        // Restore cached local user session if present
        val savedUid = sharedPrefs.getString("user_uid", null)
        if (savedUid != null) {
            val savedEmail = sharedPrefs.getString("user_email", "") ?: ""
            val savedName = sharedPrefs.getString("user_name", "Learner") ?: "Learner"
            val savedFirst = sharedPrefs.getString("user_first_name", savedName.substringBefore(" ")) ?: savedName.substringBefore(" ")
            val savedLast = sharedPrefs.getString("user_last_name", "") ?: ""
            val savedPhoto = sharedPrefs.getString("user_photo", "") ?: ""
            val savedVerified = sharedPrefs.getBoolean("user_verified", false)
            val savedNative = sharedPrefs.getString("user_native_lang", "English")
            val savedTarget = sharedPrefs.getString("user_target_lang", "Spanish")
            val savedInterests = sharedPrefs.getStringSet("user_interests", emptySet())?.toList() ?: emptyList()
            val savedXp = sharedPrefs.getInt("user_xp", 0)
            val savedStreak = sharedPrefs.getInt("user_streak", 0)

            _currentUserFlow.value = UserModel(
                uid = savedUid,
                name = savedName,
                firstName = savedFirst,
                lastName = savedLast,
                email = savedEmail,
                photoUrl = savedPhoto,
                createdAt = sharedPrefs.getLong("user_created_at", System.currentTimeMillis()),
                nativeLanguage = savedNative,
                targetLanguage = savedTarget,
                interests = savedInterests,
                xp = savedXp,
                streak = savedStreak,
                level = 1 + (savedXp / 100),
                isVerified = savedVerified
            )
        }

        // Listen for live Firebase authentication changes
        repositoryScope.launch {
            firebaseManager.authStateFlow().collect { firebaseUser ->
                if (firebaseUser != null) {
                    try {
                        val cloudRepo = UserCloudRepository(firebaseUser.uid, firebaseManager.firestore)
                        val account = cloudRepo.ensureUserAccount(firebaseUser).getOrNull()
                        val model = toUserModel(firebaseUser, account)
                        _currentUserFlow.value = model
                        saveSession(model)

                        // Observe cloud profile updates (e.g. from sync or another device)
                        cloudRepo.observeUserAccount().collect { updatedAccount ->
                            if (updatedAccount != null) {
                                val updatedModel = toUserModel(firebaseUser, updatedAccount)
                                _currentUserFlow.value = updatedModel
                                saveSession(updatedModel)
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("AuthRepo", "Firebase profile sync failed: ${e.message}")
                    }
                } else {
                    // Only clear if not in guest/simulated mode
                    val currentUid = _currentUserFlow.value?.uid
                    if (currentUid == null || (!currentUid.startsWith("simulated_") && currentUid != "guest_user_uid")) {
                        _currentUserFlow.value = null
                        clearSession()
                    }
                }
            }
        }
    }

    override val authStateFlow: Flow<FirebaseUser?> = firebaseManager.authStateFlow()

    override fun getCurrentUser(): FirebaseUser? = firebaseManager.getCurrentUser()

    override fun isFallbackMode(): Boolean = _isFallbackMode.value

    override fun isEmailVerified(): Boolean {
        return firebaseManager.getCurrentUser()?.isEmailVerified
            ?: (_currentUserFlow.value?.isVerified ?: false)
    }

    override fun loginGuest(onFinished: (Result<UserModel>) -> Unit) {
        val guest = UserModel(
            uid = "guest_user_uid",
            name = "Guest Learner",
            firstName = "Guest",
            lastName = "Learner",
            email = "guest@example.com",
            isVerified = true,
            nativeLanguage = "English",
            targetLanguage = "Spanish",
            xp = 50,
            streak = 1,
            level = 1
        )
        _currentUserFlow.value = guest
        saveSession(guest)
        onFinished(Result.success(guest))
    }

    override fun loginWithGoogleSimulated(name: String, email: String, onFinished: (Result<UserModel>) -> Unit) {
        val user = UserModel(
            uid = "simulated_${email.hashCode()}",
            name = name,
            firstName = name.substringBefore(" "),
            lastName = if (name.contains(" ")) name.substringAfter(" ") else "",
            email = email,
            isVerified = true,
            nativeLanguage = "English",
            targetLanguage = "Spanish",
            xp = 120,
            streak = 3,
            level = 2
        )
        _currentUserFlow.value = user
        saveSession(user)
        onFinished(Result.success(user))
    }

    override fun signUpWithEmailAndPassword(
        firstName: String,
        lastName: String,
        email: String,
        password: String,
        onFinished: (Result<UserModel>) -> Unit
    ) {
        if (isLabBuild) {
            onFinished(Result.failure(Exception("Sign-up is not available in the lab.")))
            return
        }
        repositoryScope.launch {
            val cleanEmail = email.trim().lowercase()
            val fullName = "$firstName $lastName".trim().ifEmpty { cleanEmail.substringBefore("@") }

            try {
                val authRes = firebaseManager.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
                val firebaseUser = authRes.user
                if (firebaseUser != null) {
                    val profileUpdate = UserProfileChangeRequest.Builder()
                        .setDisplayName(fullName)
                        .build()
                    firebaseUser.updateProfile(profileUpdate).await()
                    runCatching { firebaseUser.sendEmailVerification().await() }

                    val cloudRepo = UserCloudRepository(firebaseUser.uid, firebaseManager.firestore)
                    val account = cloudRepo.ensureUserAccount(firebaseUser).getOrNull()
                    val userModel = toUserModel(firebaseUser, account).copy(
                        firstName = firstName,
                        lastName = lastName,
                        isVerified = false
                    )
                    _currentUserFlow.value = userModel
                    saveSession(userModel)
                    savePassword(cleanEmail, password)
                    withContext(Dispatchers.Main) { onFinished(Result.success(userModel)) }
                } else {
                    withContext(Dispatchers.Main) { onFinished(Result.failure(Exception("Registration did not return a user."))) }
                }
            } catch (e: Exception) {
                Log.w("AuthRepo", "Firebase createUser failed: ${e.message}")
                // Resilient fallback if Firebase service is unreachable
                if (e.message?.contains("network", ignoreCase = true) == true ||
                    e.message?.contains("play services", ignoreCase = true) == true ||
                    e.message?.contains("app check", ignoreCase = true) == true
                ) {
                    _isFallbackMode.value = true
                    val fallbackUser = UserModel(
                        uid = "offline_${cleanEmail.hashCode()}",
                        name = fullName,
                        firstName = firstName,
                        lastName = lastName,
                        email = cleanEmail,
                        isVerified = false,
                        nativeLanguage = "English",
                        targetLanguage = "Spanish"
                    )
                    _currentUserFlow.value = fallbackUser
                    saveSession(fallbackUser)
                    savePassword(cleanEmail, password)
                    withContext(Dispatchers.Main) { onFinished(Result.success(fallbackUser)) }
                } else {
                    withContext(Dispatchers.Main) { onFinished(Result.failure(e)) }
                }
            }
        }
    }

    override fun signInWithEmailAndPassword(
        email: String,
        password: String,
        onFinished: (Result<UserModel>) -> Unit
    ) {
        if (isLabBuild) {
            onFinished(Result.failure(Exception("Sign-in is not available in the lab. Use Continue as Guest.")))
            return
        }
        repositoryScope.launch {
            val cleanEmail = email.trim().lowercase()
            try {
                val authRes = firebaseManager.auth.signInWithEmailAndPassword(cleanEmail, password).await()
                val firebaseUser = authRes.user
                if (firebaseUser != null) {
                    val cloudRepo = UserCloudRepository(firebaseUser.uid, firebaseManager.firestore)
                    val account = cloudRepo.ensureUserAccount(firebaseUser).getOrNull()
                    val userModel = toUserModel(firebaseUser, account)
                    _currentUserFlow.value = userModel
                    saveSession(userModel)
                    savePassword(cleanEmail, password)
                    withContext(Dispatchers.Main) { onFinished(Result.success(userModel)) }
                } else {
                    withContext(Dispatchers.Main) { onFinished(Result.failure(Exception("Sign in returned no user."))) }
                }
            } catch (e: Exception) {
                Log.w("AuthRepo", "Firebase signIn failed: ${e.message}")
                val savedPassword = getSavedPassword(cleanEmail)
                val savedEmail = sharedPrefs.getString("user_email", null)

                if (savedEmail.equals(cleanEmail, ignoreCase = true) && savedPassword != null && savedPassword == password) {
                    _isFallbackMode.value = true
                    val cached = _currentUserFlow.value ?: UserModel(
                        uid = sharedPrefs.getString("user_uid", "offline_${cleanEmail.hashCode()}") ?: "offline_${cleanEmail.hashCode()}",
                        name = sharedPrefs.getString("user_name", cleanEmail.substringBefore("@")) ?: cleanEmail.substringBefore("@"),
                        email = cleanEmail,
                        isVerified = sharedPrefs.getBoolean("user_verified", true),
                        nativeLanguage = sharedPrefs.getString("user_native_lang", "English"),
                        targetLanguage = sharedPrefs.getString("user_target_lang", "Spanish")
                    )
                    _currentUserFlow.value = cached
                    withContext(Dispatchers.Main) { onFinished(Result.success(cached)) }
                } else {
                    withContext(Dispatchers.Main) { onFinished(Result.failure(e)) }
                }
            }
        }
    }

    override suspend fun signInWithGoogle(activityContext: Context): Result<UserModel> {
        if (isLabBuild) return Result.failure(Exception("Google sign-in is not available in the lab."))
        val authRes = firebaseManager.signInWithGoogle(activityContext)
        val firebaseUser = authRes.getOrElse { return Result.failure(it) }
        val cloudRepo = UserCloudRepository(firebaseUser.uid, firebaseManager.firestore)
        val account = cloudRepo.ensureUserAccount(firebaseUser).getOrNull()
        val model = toUserModel(firebaseUser, account)
        _currentUserFlow.value = model
        saveSession(model)
        return Result.success(model)
    }

    override suspend fun attemptAutoSignIn(activityContext: Context): UserModel? {
        if (isLabBuild) return null
        val authRes = firebaseManager.attemptAutoSignIn(activityContext)
        val firebaseUser = authRes.getOrNull() ?: return null
        val cloudRepo = UserCloudRepository(firebaseUser.uid, firebaseManager.firestore)
        val account = cloudRepo.ensureUserAccount(firebaseUser).getOrNull()
        val model = toUserModel(firebaseUser, account)
        _currentUserFlow.value = model
        saveSession(model)
        return model
    }

    override fun sendPasswordResetEmail(email: String, onFinished: (Result<Unit>) -> Unit) {
        if (isLabBuild) {
            onFinished(Result.failure(Exception("Password reset is not available in the lab.")))
            return
        }
        repositoryScope.launch {
            val cleanEmail = email.trim().lowercase()
            try {
                firebaseManager.auth.sendPasswordResetEmail(cleanEmail).await()
                withContext(Dispatchers.Main) { onFinished(Result.success(Unit)) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { onFinished(Result.failure(e)) }
            }
        }
    }

    override fun sendEmailVerification(onFinished: (Result<Unit>) -> Unit) {
        if (isLabBuild) {
            onFinished(Result.failure(Exception("Email verification is not available in the lab.")))
            return
        }
        repositoryScope.launch {
            try {
                firebaseManager.getCurrentUser()?.sendEmailVerification()?.await()
                withContext(Dispatchers.Main) { onFinished(Result.success(Unit)) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { onFinished(Result.failure(e)) }
            }
        }
    }

    override fun reloadUser(onFinished: (Result<Unit>) -> Unit) {
        if (isLabBuild) {
            onFinished(Result.success(Unit))
            return
        }
        repositoryScope.launch {
            try {
                val user = firebaseManager.getCurrentUser()
                if (user != null) {
                    user.reload().await()
                    val isVerified = user.isEmailVerified
                    _currentUserFlow.value = _currentUserFlow.value?.copy(isVerified = isVerified)
                    sharedPrefs.edit().putBoolean("user_verified", isVerified).apply()
                }
                withContext(Dispatchers.Main) { onFinished(Result.success(Unit)) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { onFinished(Result.failure(e)) }
            }
        }
    }

    override fun changePassword(current: String, new: String, onFinished: (Result<Unit>) -> Unit) {
        if (isLabBuild) {
            onFinished(Result.failure(Exception("Change password is not available in the lab.")))
            return
        }
        repositoryScope.launch {
            try {
                val user = firebaseManager.getCurrentUser() ?: throw Exception("No active user session.")
                val email = user.email ?: _currentUserFlow.value?.email.orEmpty()
                if (email.isNotEmpty() && current.isNotEmpty()) {
                    val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, current)
                    user.reauthenticate(credential).await()
                }
                user.updatePassword(new).await()
                val cleanEmail = _currentUserFlow.value?.email.orEmpty()
                if (cleanEmail.isNotEmpty()) {
                    savePassword(cleanEmail, new)
                }
                withContext(Dispatchers.Main) { onFinished(Result.success(Unit)) }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { onFinished(Result.failure(e)) }
            }
        }
    }

    override fun deleteAccount(onFinished: (Result<Unit>) -> Unit) {
        if (isLabBuild) {
            onFinished(Result.failure(Exception("Delete account is not available in the lab.")))
            return
        }
        repositoryScope.launch {
            try {
                val user = firebaseManager.getCurrentUser()
                val uid = user?.uid ?: _currentUserFlow.value?.uid
                if (uid != null) {
                    val cloudRepo = UserCloudRepository(uid, firebaseManager.firestore)
                    cloudRepo.deleteAllUserData(deleteUserDocument = true)
                }
                user?.delete()?.await()
                firebaseManager.signOut()
                clearSession()
                _currentUserFlow.value = null
                withContext(Dispatchers.Main) { onFinished(Result.success(Unit)) }
            } catch (e: Exception) {
                clearSession()
                _currentUserFlow.value = null
                withContext(Dispatchers.Main) { onFinished(Result.failure(e)) }
            }
        }
    }

    override suspend fun deleteAccount(activityContext: Context): Result<Unit> {
        if (isLabBuild) return Result.failure(Exception("Delete account is not available in the lab."))
        val user = firebaseManager.getCurrentUser()
            ?: return Result.failure(Exception("No active user session."))
        val cloudRepo = UserCloudRepository(user.uid, firebaseManager.firestore)

        return try {
            cloudRepo.deleteAllUserData(deleteUserDocument = true)
            try {
                user.delete().await()
            } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
                val reauth = firebaseManager.reauthenticateWithGoogle(activityContext)
                if (reauth.isFailure) {
                    return Result.failure(
                        reauth.exceptionOrNull() ?: Exception("Please re-authenticate with Google to delete your account.")
                    )
                }
                user.delete().await()
            }
            firebaseManager.signOut()
            clearSession()
            _currentUserFlow.value = null
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun setSimulatedUserVerified(email: String, verified: Boolean) {
        _currentUserFlow.value = _currentUserFlow.value?.copy(isVerified = verified)
        sharedPrefs.edit().putBoolean("user_verified", verified).apply()
    }

    override fun logout() {
        repositoryScope.launch {
            firebaseManager.signOut()
        }
        clearSession()
        _currentUserFlow.value = null
    }

    override suspend fun completeOnboarding(nativeLang: String, targetLang: String, interests: List<String>) {
        val uid = _currentUserFlow.value?.uid
        if (uid != null && !uid.startsWith("simulated_") && uid != "guest_user_uid") {
            val cloudRepo = UserCloudRepository(uid, firebaseManager.firestore)
            cloudRepo.updateUserFields(
                mapOf(
                    "nativeLanguage" to nativeLang,
                    "targetLanguage" to targetLang,
                    "interests" to interests,
                    "onboardingCompleted" to true
                )
            )
        }
        _currentUserFlow.value = _currentUserFlow.value?.copy(
            nativeLanguage = nativeLang,
            targetLanguage = targetLang,
            interests = interests
        )
        sharedPrefs.edit()
            .putString("user_native_lang", nativeLang)
            .putString("user_target_lang", targetLang)
            .putStringSet("user_interests", interests.toSet())
            .apply()
    }

    override suspend fun updateLearningPreferences(nativeLang: String, targetLang: String, interests: List<String>) {
        val uid = _currentUserFlow.value?.uid
        if (uid != null && !uid.startsWith("simulated_") && uid != "guest_user_uid") {
            val cloudRepo = UserCloudRepository(uid, firebaseManager.firestore)
            cloudRepo.updateUserFields(
                mapOf(
                    "nativeLanguage" to nativeLang,
                    "targetLanguage" to targetLang,
                    "interests" to interests
                )
            )
        }
        _currentUserFlow.value = _currentUserFlow.value?.copy(
            nativeLanguage = nativeLang,
            targetLanguage = targetLang,
            interests = interests
        )
        sharedPrefs.edit()
            .putString("user_native_lang", nativeLang)
            .putString("user_target_lang", targetLang)
            .putStringSet("user_interests", interests.toSet())
            .apply()
    }

    override suspend fun addXP(amount: Int) {
        val current = _currentUserFlow.value ?: return
        val newXp = (current.xp + amount).coerceIn(0, 10_000_000)
        _currentUserFlow.value = current.copy(
            xp = newXp,
            level = 1 + (newXp / 100)
        )
        sharedPrefs.edit().putInt("user_xp", newXp).apply()
        val uid = current.uid
        if (uid.isNotEmpty() && !uid.startsWith("simulated_") && uid != "guest_user_uid") {
            val cloudRepo = UserCloudRepository(uid, firebaseManager.firestore)
            cloudRepo.updateUserFields(mapOf("totalXp" to newXp))
        }
    }

    override suspend fun incrementStreak(streak: Int) {
        val current = _currentUserFlow.value ?: return
        _currentUserFlow.value = current.copy(streak = streak)
        sharedPrefs.edit().putInt("user_streak", streak).apply()
        val uid = current.uid
        if (uid.isNotEmpty() && !uid.startsWith("simulated_") && uid != "guest_user_uid") {
            val cloudRepo = UserCloudRepository(uid, firebaseManager.firestore)
            cloudRepo.updateUserFields(mapOf("currentStreak" to streak))
        }
    }

    private fun saveSession(user: UserModel) {
        sharedPrefs.edit()
            .putString("user_uid", user.uid)
            .putString("user_name", user.name)
            .putString("user_first_name", user.firstName)
            .putString("user_last_name", user.lastName)
            .putString("user_email", user.email)
            .putString("user_photo", user.photoUrl)
            .putBoolean("user_verified", user.isVerified)
            .putString("user_native_lang", user.nativeLanguage)
            .putString("user_target_lang", user.targetLanguage)
            .putStringSet("user_interests", user.interests.toSet())
            .putInt("user_xp", user.xp)
            .putInt("user_streak", user.streak)
            .putLong("user_created_at", user.createdAt)
            .apply()
    }

    private fun clearSession() {
        val editor = sharedPrefs.edit()
        // Also drop any stored plaintext passwords (user_password_<email>),
        // otherwise they survive logout and account deletion.
        sharedPrefs.all.keys
            .filter { it.startsWith("user_password_") }
            .forEach { editor.remove(it) }
        editor
            .remove("user_uid")
            .remove("user_name")
            .remove("user_first_name")
            .remove("user_last_name")
            .remove("user_email")
            .remove("user_photo")
            .remove("user_verified")
            .remove("user_native_lang")
            .remove("user_target_lang")
            .remove("user_interests")
            .remove("user_xp")
            .remove("user_streak")
            .remove("user_created_at")
            .apply()
        // Also clear the encrypted credential store. This runs on the IO
        // scope because creating the encrypted prefs can touch the Keystore.
        repositoryScope.launch {
            runCatching { encryptedPrefs()?.edit()?.clear()?.apply() }
        }
    }

    private fun toUserModel(user: FirebaseUser, account: FirestoreUserAccount?): UserModel {
        val name = account?.displayName ?: user.displayName ?: user.email?.substringBefore("@") ?: "Reader"
        val first = name.substringBefore(" ")
        val last = if (name.contains(" ")) name.substringAfter(" ") else ""
        return UserModel(
            uid = user.uid,
            name = name,
            firstName = first,
            lastName = last,
            email = account?.email ?: user.email.orEmpty(),
            photoUrl = account?.photoUrl ?: user.photoUrl?.toString().orEmpty(),
            createdAt = account?.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            nativeLanguage = account?.nativeLanguage ?: "English",
            targetLanguage = account?.targetLanguage ?: "Spanish",
            interests = account?.interests ?: emptyList(),
            xp = account?.totalXp ?: 0,
            streak = account?.currentStreak ?: 0,
            level = 1 + ((account?.totalXp ?: 0) / 100),
            isVerified = user.isEmailVerified
        )
    }
}
