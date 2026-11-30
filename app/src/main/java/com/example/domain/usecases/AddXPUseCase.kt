package com.example.domain.usecases

import com.example.data.remote.firebase.UserCloudRepository

class AddXPUseCase(private val cloudRepository: UserCloudRepository) {
    suspend operator fun invoke(currentXp: Int, xpGained: Int): Result<Unit> {
        if (xpGained <= 0) return Result.success(Unit)
        val newXp = (currentXp + xpGained).coerceIn(0, 10_000_000)
        return cloudRepository.updateUserFields(mapOf("totalXp" to newXp))
    }
}
