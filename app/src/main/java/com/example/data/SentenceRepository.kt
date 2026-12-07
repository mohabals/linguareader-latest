package com.example.data

import com.example.model.*
import kotlinx.coroutines.flow.Flow

class SentenceRepository(private val sentenceDao: SentenceDao) {
    val allGroups: Flow<List<StoryGroup>> = sentenceDao.getAllGroups()
    val allStories: Flow<List<Story>> = sentenceDao.getAllStories()
    val allSentences: Flow<List<SentenceCard>> = sentenceDao.getAllSentences()
    val savedSentences: Flow<List<SentenceCard>> = sentenceDao.getSavedSentences()

    // --- Progress Tracking ---
    val allActivityLogs: Flow<List<ActivityLog>> = sentenceDao.getAllActivityLogs()
    val userProgress: Flow<UserProgress?> = sentenceDao.getUserProgressFlow()
    val allAchievements: Flow<List<Achievement>> = sentenceDao.getAllAchievements()

    fun getMonthlyChallenge(monthStr: String): Flow<MonthlyChallenge?> =
        sentenceDao.getMonthlyChallenge(monthStr)

    suspend fun getMonthlyChallengeNow(monthStr: String): MonthlyChallenge? =
        sentenceDao.getMonthlyChallengeNow(monthStr)

    suspend fun insertMonthlyChallenge(challenge: MonthlyChallenge) =
        sentenceDao.insertMonthlyChallenge(challenge)

    suspend fun getAllChallengesSnapshot(): List<MonthlyChallenge> =
        sentenceDao.getAllChallengesSnapshot()

    suspend fun restoreAll(
        groups: List<StoryGroup>,
        stories: List<Story>,
        sentences: List<SentenceCard>,
        logs: List<ActivityLog>,
        progress: UserProgress?,
        achievements: List<Achievement>,
        challenges: List<MonthlyChallenge>
    ) = sentenceDao.restoreAll(groups, stories, sentences, logs, progress, achievements, challenges)

    suspend fun getActivityLog(date: String): ActivityLog? =
        sentenceDao.getActivityLog(date)

    suspend fun insertActivityLog(log: ActivityLog) =
        sentenceDao.insertActivityLog(log)

    suspend fun getUserProgress(): UserProgress? =
        sentenceDao.getUserProgress()

    suspend fun insertUserProgress(progress: UserProgress) =
        sentenceDao.insertUserProgress(progress)

    suspend fun getAllAchievementsSnapshot(): List<Achievement> =
        sentenceDao.getAllAchievementsSnapshot()

    suspend fun insertAchievements(achievements: List<Achievement>) =
        sentenceDao.insertAchievements(achievements)

    suspend fun updateAchievementStatus(id: String, unlocked: Boolean, unlockDate: String?) =
        sentenceDao.updateAchievementStatus(id, unlocked, unlockDate)

    // --- Story Groups ---
    suspend fun getAllGroupsSnapshot(): List<StoryGroup> =
        sentenceDao.getAllGroupsSnapshot()

    suspend fun getGroupByCloudId(cloudId: String): StoryGroup? =
        sentenceDao.getGroupByCloudId(cloudId)

    suspend fun insertGroup(group: StoryGroup): Long =
        sentenceDao.insertGroup(group)

    suspend fun deleteGroup(group: StoryGroup) =
        sentenceDao.deleteGroup(group)

    suspend fun updateGroup(group: StoryGroup) =
        sentenceDao.updateGroup(group)

    // --- Stories ---
    fun getStoriesByGroup(groupId: Int): Flow<List<Story>> =
        sentenceDao.getStoriesByGroup(groupId)

    suspend fun getAllStoriesSnapshot(): List<Story> =
        sentenceDao.getAllStoriesSnapshot()

    suspend fun getStoryByCloudId(cloudId: String): Story? =
        sentenceDao.getStoryByCloudId(cloudId)

    suspend fun getStoryById(id: Int): Story? =
        sentenceDao.getStoryById(id)

    suspend fun insertStory(story: Story): Long =
        sentenceDao.insertStory(story)

    suspend fun deleteStory(story: Story) =
        sentenceDao.deleteStory(story)

    suspend fun updateStory(story: Story) =
        sentenceDao.updateStory(story)

    // --- Sentences ---
    fun getSentencesForStory(storyId: Int): Flow<List<SentenceCard>> =
        sentenceDao.getSentencesForStory(storyId)

    suspend fun getSentencesForStorySnapshot(storyId: Int): List<SentenceCard> =
        sentenceDao.getSentencesForStorySnapshot(storyId)

    suspend fun getAllSentencesSnapshot(): List<SentenceCard> =
        sentenceDao.getAllSentencesSnapshot()

    suspend fun getSentenceByCloudId(cloudId: String): SentenceCard? =
        sentenceDao.getSentenceByCloudId(cloudId)

    suspend fun insert(sentence: SentenceCard): Long =
        sentenceDao.insertSentence(sentence)

    suspend fun insertAll(sentences: List<SentenceCard>) =
        sentenceDao.insertSentences(sentences)

    suspend fun update(sentence: SentenceCard) =
        sentenceDao.updateSentence(sentence)

    suspend fun delete(sentence: SentenceCard) =
        sentenceDao.deleteSentence(sentence)

    suspend fun deleteSentencesForStory(storyId: Int) =
        sentenceDao.deleteSentencesForStory(storyId)

    suspend fun deleteAll() =
        sentenceDao.deleteAllSentences()

    suspend fun deleteAllGroups() =
        sentenceDao.deleteAllGroups()

    suspend fun deleteAllStories() =
        sentenceDao.deleteAllStories()

    suspend fun clearAllUserTables() =
        sentenceDao.clearAllUserTables()

    suspend fun setSaved(id: Int, isSaved: Boolean) =
        sentenceDao.updateSavedState(id, isSaved)
}
