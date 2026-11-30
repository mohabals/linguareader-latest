package com.example.domain.usecases

import com.example.data.remote.firebase.UserCloudRepository

class UpdateStreakUseCase(private val cloudRepository: UserCloudRepository) {
    suspend operator fun invoke(streakVal: Int, longestStreak: Int = streakVal): Result<Unit> {
        if (streakVal < 0) return Result.success(Unit)
        return cloudRepository.updateUserFields(
            mapOf(
                "currentStreak" to streakVal.coerceIn(0, 10_000),
                "longestStreak" to maxOf(streakVal, longestStreak).coerceIn(0, 10_000)
            )
        )
    }
}
