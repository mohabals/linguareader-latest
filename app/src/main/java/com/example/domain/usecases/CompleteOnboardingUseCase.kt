package com.example.domain.usecases

import com.example.data.remote.firebase.UserCloudRepository

class CompleteOnboardingUseCase(private val cloudRepository: UserCloudRepository) {
    suspend operator fun invoke(
        displayName: String,
        nativeLanguage: String,
        targetLanguage: String,
        dailyGoalSentences: Int,
        difficulty: String,
        interests: List<String> = emptyList()
    ): Result<Unit> {
        return cloudRepository.updateUserFields(
            mapOf(
                "displayName" to displayName.trim().ifEmpty { "Reader" }.take(100),
                "nativeLanguage" to nativeLanguage.ifEmpty { "English" }.take(60),
                "targetLanguage" to targetLanguage.ifEmpty { "Spanish" }.take(60),
                "interests" to interests,
                "dailySentencesTarget" to dailyGoalSentences.coerceIn(1, 500),
                "difficultyLevel" to difficulty,
                "onboardingCompleted" to true
            )
        )
    }
}
