package com.example.data.remote.firebase

import android.content.Context
import com.example.model.Achievement
import com.example.model.ActivityLog
import com.example.model.SentenceCard
import com.example.model.Story
import com.example.model.StoryGroup
import com.example.model.UserProgress
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class UserCloudRepository(
    private val uid: String,
    private val db: FirebaseFirestore
) {
    private val userDoc get() = db.collection("users").document(uid)
    private val groupsCol get() = userDoc.collection("storyGroups")
    private val storiesCol get() = userDoc.collection("stories")
    private val sentencesCol get() = userDoc.collection("sentences")
    private val logsCol get() = userDoc.collection("activityLogs")
    private val achievementsCol get() = userDoc.collection("achievements")

    private val knownExistingPaths = ConcurrentHashMap.newKeySet<String>()

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    suspend fun ensureUserAccount(user: FirebaseUser): Result<FirestoreUserAccount> {
        val path = "users/$uid"
        return try {
            val cached = runCatching { userDoc.get(Source.CACHE).await() }.getOrNull()
            val snap = if (cached != null && cached.exists()) cached else userDoc.get().await()

            val safeName = (user.displayName ?: user.email?.substringBefore("@") ?: "Reader")
                .trim()
                .ifEmpty { "Reader" }
                .take(100)
            val safeEmail = (user.email ?: "").take(200)
            val safePhoto = user.photoUrl?.toString()?.take(600)

            if (snap.exists()) {
                knownExistingPaths.add(userDoc.path)
                val existing = snap.toObject(
                    FirestoreUserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: FirestoreUserAccount(id = uid, email = safeEmail, displayName = safeName)

                val updates = mutableMapOf<String, Any?>(
                    "email" to safeEmail,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userDoc.update(updates).await()
                Result.success(existing.copy(email = safeEmail, displayName = safeName, photoUrl = safePhoto))
            } else {
                val createMap = mutableMapOf<String, Any?>(
                    "email" to safeEmail,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "onboardingCompleted" to false,
                    "nativeLanguage" to "English",
                    "targetLanguage" to "Spanish",
                    "dailyGoalMinutes" to 15,
                    "dailySentencesTarget" to 10,
                    "difficultyLevel" to "Intermediate",
                    "totalXp" to 0,
                    "currentStreak" to 0,
                    "longestStreak" to 0,
                    "shields" to 0,
                    "themeMode" to "System",
                    "appThemeStyle" to "natural",
                    "fontSizeScale" to 1.0,
                    "showTranslationAlways" to false,
                    "preferredWikiSourceLang" to "es",
                    "preferredWikiTargetLang" to "en",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                userDoc.set(createMap).await()
                knownExistingPaths.add(userDoc.path)
                Result.success(
                    FirestoreUserAccount(
                        id = uid,
                        email = safeEmail,
                        displayName = safeName,
                        photoUrl = safePhoto
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserAccount(): Flow<FirestoreUserAccount?> = callbackFlow {
        val reg = userDoc.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                knownExistingPaths.add(snapshot.reference.path)
                val obj = snapshot.toObject(
                    FirestoreUserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                trySend(obj)
            } else {
                trySend(null)
            }
        }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException && unwrapFirestoreException(error) == null) throw error
        handleFirestoreError(error, OperationType.GET, "users/$uid")
    }

    suspend fun updateUserFields(fields: Map<String, Any?>): Result<Unit> {
        val path = "users/$uid"
        return try {
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            userDoc.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeStoryGroups(): Flow<List<FirestoreStoryGroup>> = callbackFlow {
        val reg = groupsCol.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc ->
                knownExistingPaths.add(doc.reference.path)
                doc.toObject(
                    FirestoreStoryGroup::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException && unwrapFirestoreException(error) == null) throw error
        handleFirestoreError(error, OperationType.LIST, "users/$uid/storyGroups")
    }

    suspend fun upsertStoryGroup(group: StoryGroup): Result<Unit> {
        val safeName = group.name.trim().ifEmpty { "Collection" }.take(100)
        val docRef = groupsCol.document(group.cloudId)
        val path = "users/$uid/storyGroups/${group.cloudId}"
        return try {
            if (knownExistingPaths.contains(docRef.path)) {
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val createMap = mapOf(
                    "name" to safeName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
                knownExistingPaths.add(docRef.path)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStoryGroup(cloudId: String): Result<Unit> {
        val path = "users/$uid/storyGroups/$cloudId"
        return try {
            groupsCol.document(cloudId).delete().await()
            knownExistingPaths.remove("users/$uid/storyGroups/$cloudId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeStories(): Flow<List<FirestoreUserStory>> = callbackFlow {
        val reg = storiesCol.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc ->
                knownExistingPaths.add(doc.reference.path)
                doc.toObject(
                    FirestoreUserStory::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException && unwrapFirestoreException(error) == null) throw error
        handleFirestoreError(error, OperationType.LIST, "users/$uid/stories")
    }

    suspend fun upsertStory(story: Story, groupCloudId: String): Result<Unit> {
        val safeTitle = story.title.trim().ifEmpty { "Untitled Story" }.take(180)
        val safeLang = story.language.trim().take(60)
        val clampedIndex = story.lastReadIndex.coerceIn(0, 100000)
        val docRef = storiesCol.document(story.cloudId)
        val path = "users/$uid/stories/${story.cloudId}"
        return try {
            if (knownExistingPaths.contains(docRef.path)) {
                docRef.update(
                    mapOf(
                        "groupCloudId" to groupCloudId,
                        "title" to safeTitle,
                        "language" to safeLang,
                        "lastReadIndex" to clampedIndex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val createMap = mapOf(
                    "groupCloudId" to groupCloudId,
                    "title" to safeTitle,
                    "language" to safeLang,
                    "lastReadIndex" to clampedIndex,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
                knownExistingPaths.add(docRef.path)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStoryProgress(storyCloudId: String, lastReadIndex: Int): Result<Unit> {
        val path = "users/$uid/stories/$storyCloudId"
        return try {
            storiesCol.document(storyCloudId).update(
                mapOf(
                    "lastReadIndex" to lastReadIndex.coerceIn(0, 100000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyCloudId: String): Result<Unit> {
        val path = "users/$uid/stories/$storyCloudId"
        return try {
            deleteSentencesForStory(storyCloudId)
            storiesCol.document(storyCloudId).delete().await()
            knownExistingPaths.remove(path)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSentences(): Flow<List<FirestoreUserSentence>> = callbackFlow {
        val reg = sentencesCol.orderBy("orderIndex", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    knownExistingPaths.add(doc.reference.path)
                    doc.toObject(
                        FirestoreUserSentence::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException && unwrapFirestoreException(error) == null) throw error
        handleFirestoreError(error, OperationType.LIST, "users/$uid/sentences")
    }

    suspend fun upsertSentencesBatch(sentences: List<SentenceCard>, storyCloudId: String): Result<Unit> {
        val path = "users/$uid/sentences"
        return try {
            val chunks = sentences.chunked(400)
            for (chunk in chunks) {
                val batch = db.batch()
                for (sentence in chunk) {
                    val safeOriginal = sentence.originalText.trim().ifEmpty { continue }.take(4000)
                    val safeTranslated = sentence.translatedText.trim().take(4000)
                    val docRef = sentencesCol.document(sentence.cloudId)
                    if (knownExistingPaths.contains(docRef.path)) {
                        batch.update(
                            docRef,
                            mapOf(
                                "storyCloudId" to storyCloudId,
                                "originalText" to safeOriginal,
                                "translatedText" to safeTranslated,
                                "saved" to sentence.isSaved,
                                "orderIndex" to sentence.orderIndex.coerceIn(0, 100000),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            docRef,
                            mapOf(
                                "storyCloudId" to storyCloudId,
                                "originalText" to safeOriginal,
                                "translatedText" to safeTranslated,
                                "saved" to sentence.isSaved,
                                "orderIndex" to sentence.orderIndex.coerceIn(0, 100000),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        knownExistingPaths.add(docRef.path)
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSentenceSaved(sentenceCloudId: String, saved: Boolean): Result<Unit> {
        val path = "users/$uid/sentences/$sentenceCloudId"
        return try {
            sentencesCol.document(sentenceCloudId).update(
                mapOf(
                    "saved" to saved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSentencesForStory(storyCloudId: String): Result<Unit> {
        val path = "users/$uid/sentences"
        return try {
            val snap = sentencesCol.whereEqualTo("storyCloudId", storyCloudId).get().await()
            for (chunk in snap.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.delete(doc.reference)
                    knownExistingPaths.remove(doc.reference.path)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeActivityLogs(): Flow<List<FirestoreActivityLog>> = callbackFlow {
        val reg = logsCol.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc ->
                knownExistingPaths.add(doc.reference.path)
                doc.toObject(
                    FirestoreActivityLog::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException && unwrapFirestoreException(error) == null) throw error
        handleFirestoreError(error, OperationType.LIST, "users/$uid/activityLogs")
    }

    suspend fun upsertActivityLog(log: ActivityLog): Result<Unit> {
        val docRef = logsCol.document(log.date)
        val path = "users/$uid/activityLogs/${log.date}"
        return try {
            val exists = knownExistingPaths.contains(docRef.path) ||
                runCatching { docRef.get(Source.CACHE).await().exists() }.getOrDefault(false)
            if (exists) {
                docRef.update(
                    mapOf(
                        "sentencesRead" to log.sentencesRead.coerceIn(0, 10000),
                        "cardsReviewed" to log.cardsReviewed.coerceIn(0, 10000),
                        "minutesSpent" to log.minutesSpent.coerceIn(0, 1440),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "date" to log.date,
                        "sentencesRead" to log.sentencesRead.coerceIn(0, 10000),
                        "cardsReviewed" to log.cardsReviewed.coerceIn(0, 10000),
                        "minutesSpent" to log.minutesSpent.coerceIn(0, 1440),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                knownExistingPaths.add(docRef.path)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAchievements(): Flow<List<FirestoreAchievement>> = callbackFlow {
        val reg = achievementsCol.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc ->
                knownExistingPaths.add(doc.reference.path)
                doc.toObject(
                    FirestoreAchievement::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }.catch { error ->
        if (error is CancellationException && unwrapFirestoreException(error) == null) throw error
        handleFirestoreError(error, OperationType.LIST, "users/$uid/achievements")
    }

    suspend fun upsertAchievement(achievement: Achievement): Result<Unit> {
        val docRef = achievementsCol.document(achievement.id)
        val path = "users/$uid/achievements/${achievement.id}"
        return try {
            val exists = knownExistingPaths.contains(docRef.path) ||
                runCatching { docRef.get(Source.CACHE).await().exists() }.getOrDefault(false)
            if (exists) {
                val updates = mutableMapOf<String, Any?>(
                    "title" to achievement.title.take(100),
                    "description" to achievement.description.take(300),
                    "iconName" to achievement.category.ifEmpty { "EmojiEvents" }.take(60),
                    "unlocked" to achievement.unlocked,
                    "unlockDate" to achievement.unlockDate?.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            } else {
                val createMap = mutableMapOf<String, Any?>(
                    "title" to achievement.title.take(100),
                    "description" to achievement.description.take(300),
                    "iconName" to achievement.category.ifEmpty { "EmojiEvents" }.take(60),
                    "unlocked" to achievement.unlocked,
                    "unlockDate" to achievement.unlockDate?.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
                knownExistingPaths.add(docRef.path)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncUserProgress(progress: UserProgress): Result<Unit> {
        val allowedDiff = listOf("Beginner", "Elementary", "Intermediate", "Advanced")
            .firstOrNull { it.equals(progress.difficulty, ignoreCase = true) } ?: "Intermediate"
        return updateUserFields(
            mapOf(
                "displayName" to progress.userName.trim().ifEmpty { "Reader" }.take(100),
                "nativeLanguage" to progress.nativeLanguage.ifEmpty { "English" }.take(60),
                "targetLanguage" to progress.targetLanguage.ifEmpty { "Spanish" }.take(60),
                "dailySentencesTarget" to progress.currentGoalSentences.coerceIn(1, 500),
                "difficultyLevel" to allowedDiff,
                "totalXp" to progress.levelXP.coerceIn(0, 10000000),
                "currentStreak" to progress.currentStreak.coerceIn(0, 10000),
                "longestStreak" to progress.longestStreak.coerceIn(0, 10000),
                "shields" to progress.shieldsCount.coerceIn(0, 100)
            )
        )
    }

    suspend fun deleteAllUserData(deleteUserDocument: Boolean): Result<Unit> = withContext(NonCancellable) {
        try {
            val collections = listOf(sentencesCol, storiesCol, groupsCol, logsCol, achievementsCol)
            for (col in collections) {
                val snap = col.get().await()
                for (chunk in snap.documents.chunked(400)) {
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            if (deleteUserDocument) {
                userDoc.delete().await()
            }
            knownExistingPaths.clear()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
