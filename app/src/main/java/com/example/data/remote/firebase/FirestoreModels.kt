package com.example.data.remote.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreUserAccount(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "Reader",
    val photoUrl: String? = null,
    val onboardingCompleted: Boolean = false,
    val nativeLanguage: String = "English",
    val targetLanguage: String = "Spanish",
    val interests: List<String> = emptyList(),
    val dailyGoalMinutes: Int = 15,
    val dailySentencesTarget: Int = 10,
    val difficultyLevel: String = "Intermediate",
    val totalXp: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val shields: Int = 0,
    val themeMode: String = "System",
    val fontSizeScale: Double = 1.0,
    val showTranslationAlways: Boolean = false,
    val activeStoryCloudId: String? = null,
    val preferredWikiSourceLang: String = "es",
    val preferredWikiTargetLang: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreStoryGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreUserStory(
    @DocumentId val id: String = "",
    val groupCloudId: String = "",
    val title: String = "",
    val language: String = "Spanish",
    val lastReadIndex: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreUserSentence(
    @DocumentId val id: String = "",
    val storyCloudId: String = "",
    val originalText: String = "",
    val translatedText: String = "",
    val saved: Boolean = false,
    val orderIndex: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreActivityLog(
    @DocumentId val id: String = "",
    val date: String = "",
    val sentencesRead: Int = 0,
    val cardsReviewed: Int = 0,
    val minutesSpent: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreAchievement(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val iconName: String = "EmojiEvents",
    val unlocked: Boolean = false,
    val unlockDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
