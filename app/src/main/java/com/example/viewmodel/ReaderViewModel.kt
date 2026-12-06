package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalDatabase
import com.example.data.SentenceRepository
import com.example.model.*
import com.example.util.StreakCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModel(application: Application) : AndroidViewModel(application) {
    private val database = LocalDatabase.getDatabase(application)
    private val repository = SentenceRepository(database.sentenceDao())

    // --- Discover (Story Content Platform) State Flows ---
    private val firestoreRepository = com.example.data.repository.FirestoreStoryRepository(application)

    private val _featuredStories = MutableStateFlow<List<FirestoreStory>>(emptyList())
    val featuredStories: StateFlow<List<FirestoreStory>> = _featuredStories.asStateFlow()

    private val _trendingStories = MutableStateFlow<List<FirestoreStory>>(emptyList())
    val trendingStories: StateFlow<List<FirestoreStory>> = _trendingStories.asStateFlow()

    private val _latestStories = MutableStateFlow<List<FirestoreStory>>(emptyList())
    val latestStories: StateFlow<List<FirestoreStory>> = _latestStories.asStateFlow()

    val discoverSearchQuery = MutableStateFlow("")
    val selectedDiscoverCategory = MutableStateFlow("")
    val selectedDiscoverLanguage = MutableStateFlow("")
    val selectedDiscoverDifficulty = MutableStateFlow("")

    val isDiscoverLoading = MutableStateFlow(false)
    val isDiscoverRefreshing = MutableStateFlow(false)
    val discoverError = MutableStateFlow<String?>(null)

    val hasMoreLatestStories = MutableStateFlow(true)

    // All available groups
    val groups: StateFlow<List<StoryGroup>> = repository.allGroups
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // All stories in the database
    val allStories: StateFlow<List<Story>> = repository.allStories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- Progress Tracking Flows ---
    val allActivityLogs: StateFlow<List<ActivityLog>> = repository.allActivityLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val userProgress: StateFlow<UserProgress?> = repository.userProgress
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val allAchievements: StateFlow<List<Achievement>> = repository.allAchievements
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _celebrationMessage = MutableSharedFlow<String>()
    val celebrationMessage: SharedFlow<String> = _celebrationMessage.asSharedFlow()

    private val _shieldActivatedMessage = MutableSharedFlow<String>()
    val shieldActivatedMessage: SharedFlow<String> = _shieldActivatedMessage.asSharedFlow()

    private val readSentencesToday = mutableStateOf(setOf<Int>())

    // Active reading selections
    val activeStoryId = MutableStateFlow<Int?>(null)
    val activeStory = MutableStateFlow<Story?>(null)

    // Global Settings State Flows (User-controlled attributes)
    val fontSizeScale = MutableStateFlow(1f)
    val isDarkMode = MutableStateFlow<Boolean?>(null) // null = system, true = dark, false = light
    val showTranslationAlways = MutableStateFlow(true)
    val speechPitch = MutableStateFlow(1.0f)
    val speechRate = MutableStateFlow(1.0f)

    private val sharedPrefs = application.getSharedPreferences("reader_settings", android.content.Context.MODE_PRIVATE)

    val isOnboardingCompleted = MutableStateFlow(sharedPrefs.getBoolean("key_onboarding_completed", false))
    val isRememberMeEnabled = MutableStateFlow(sharedPrefs.getBoolean("key_remember_me_enabled", true))

    fun setRememberMeEnabled(enabled: Boolean) {
        isRememberMeEnabled.value = enabled
        sharedPrefs.edit().putBoolean("key_remember_me_enabled", enabled).apply()
    }

    // --- Firebase Authentication & Cloud Sync Integration ---
    val authRepository: com.example.data.repository.AuthRepository = com.example.data.repository.AuthRepositoryImpl(application)
    val isFirebaseFallback: StateFlow<Boolean> = MutableStateFlow(authRepository.isFallbackMode())
    val currentUserFlow: StateFlow<com.example.data.model.UserModel?> = authRepository.currentUserFlow

    val isLoggedIn: StateFlow<Boolean> = authRepository.currentUserFlow
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), authRepository.currentUserFlow.value != null)

    val isEmailVerifiedFlow: StateFlow<Boolean> = authRepository.currentUserFlow
        .map { it == null || it.isVerified || it.email == "guest@example.com" || it.uid == "guest_user_uid" || authRepository.isEmailVerified() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), authRepository.currentUserFlow.value == null || authRepository.currentUserFlow.value?.isVerified == true || authRepository.currentUserFlow.value?.email == "guest@example.com" || authRepository.isEmailVerified())

    val interests: StateFlow<List<String>> = authRepository.currentUserFlow
        .map { it?.interests ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun loginAsGuest(onFinished: (Result<com.example.data.model.UserModel>) -> Unit) {
        authRepository.loginGuest { result ->
            if (result.isSuccess) {
                isOnboardingCompleted.value = true
                sharedPrefs.edit().putBoolean("key_onboarding_completed", true).apply()
            }
            onFinished(result)
        }
    }

    fun loginSimulated(name: String, email: String, onFinished: () -> Unit) {
        authRepository.loginWithGoogleSimulated(name, email) { result ->
            if (result.isSuccess) {
                val user = result.getOrNull()
                if (user != null && !user.nativeLanguage.isNullOrEmpty() && !user.targetLanguage.isNullOrEmpty()) {
                    isOnboardingCompleted.value = true
                }
            }
            onFinished()
        }
    }

    fun signUpCustom(firstName: String, lastName: String, email: String, password: String, onFinished: (Result<com.example.data.model.UserModel>) -> Unit) {
        authRepository.signUpWithEmailAndPassword(firstName, lastName, email, password) { result ->
            if (result.isSuccess) {
                val user = result.getOrNull()
                if (user != null && !user.nativeLanguage.isNullOrEmpty() && !user.targetLanguage.isNullOrEmpty()) {
                    isOnboardingCompleted.value = true
                }
            }
            onFinished(result)
        }
    }

    fun signInCustom(email: String, password: String, onFinished: (Result<com.example.data.model.UserModel>) -> Unit) {
        authRepository.signInWithEmailAndPassword(email, password) { result ->
            if (result.isSuccess) {
                val user = result.getOrNull()
                if (user != null && !user.nativeLanguage.isNullOrEmpty() && !user.targetLanguage.isNullOrEmpty()) {
                    isOnboardingCompleted.value = true
                }
            }
            onFinished(result)
        }
    }

    fun sendPasswordResetEmail(email: String, onFinished: (Result<Unit>) -> Unit) {
        authRepository.sendPasswordResetEmail(email, onFinished)
    }

    fun sendEmailVerification(onFinished: (Result<Unit>) -> Unit) {
        authRepository.sendEmailVerification(onFinished)
    }

    fun reloadUser(onFinished: (Result<Unit>) -> Unit) {
        authRepository.reloadUser(onFinished)
    }

    fun changePassword(current: String, new: String, onFinished: (Result<Unit>) -> Unit) {
        authRepository.changePassword(current, new, onFinished)
    }

    fun deleteAccount(onFinished: (Result<Unit>) -> Unit) {
        authRepository.deleteAccount(onFinished)
    }

    fun setSimulatedUserVerified(email: String, verified: Boolean) {
        authRepository.setSimulatedUserVerified(email, verified)
    }

    fun simulateSignOut() {
        authRepository.logout()
        isOnboardingCompleted.value = false
        sharedPrefs.edit().putBoolean("key_onboarding_completed", false).apply()
        // Reset local database progress structure too
        viewModelScope.launch {
            val existing = repository.getUserProgress() ?: UserProgress()
            repository.insertUserProgress(existing.copy(userName = "", nativeLanguage = "", targetLanguage = ""))
        }
    }

    fun resetDatabase() {
        viewModelScope.launch {
            // Clear every local table — sentences, stories, groups, activity
            // logs, progress, achievements and monthly challenges — so the
            // "factory defaults" message is actually true.
            repository.clearAllUserTables()
            loadInitialFablesData()
            simulateSignOut()
            _importResult.emit(ImportResult.Success(0, "App completely reset to factory defaults!"))
        }
    }

    fun completeOnboarding(
        name: String,
        nativeLang: String,
        targetLang: String,
        goalMultiplier: Int,
        difficulty: String,
        interests: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            // Write languages and profile parameters to Cloud repository
            authRepository.completeOnboarding(nativeLang, targetLang, interests)

            val existingProgress = repository.getUserProgress() ?: UserProgress()
            val newProgress = existingProgress.copy(
                userName = name,
                nativeLanguage = nativeLang,
                targetLanguage = targetLang,
                currentGoalSentences = goalMultiplier,
                difficulty = difficulty
            )
            repository.insertUserProgress(newProgress)
            
            // Mark onboarding completed in preferences
            sharedPrefs.edit().putBoolean("key_onboarding_completed", true).apply()
            isOnboardingCompleted.value = true
        }
    }

    fun updateLearningPreferences(nativeLang: String, targetLang: String, interests: List<String>) {
        viewModelScope.launch {
            authRepository.updateLearningPreferences(nativeLang, targetLang, interests)

            // Keep the local Room progress in sync, mirroring completeOnboarding
            val existingProgress = repository.getUserProgress() ?: UserProgress()
            val newProgress = existingProgress.copy(
                nativeLanguage = nativeLang,
                targetLanguage = targetLang
            )
            repository.insertUserProgress(newProgress)
        }
    }

    fun resetOnboarding() {
        viewModelScope.launch {
            sharedPrefs.edit().putBoolean("key_onboarding_completed", false).apply()
            isOnboardingCompleted.value = false
        }
    }

    // Reactive list of sentences for current active story
    val sentences: StateFlow<List<SentenceCard>> = activeStoryId
        .flatMapLatest { storyId ->
            if (storyId == null) {
                flowOf(emptyList())
            } else {
                repository.getSentencesForStory(storyId)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Globally starred/saved reviews across all stories
    val savedSentences: StateFlow<List<SentenceCard>> = repository.savedSentences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun getStorySentencesFlow(storyId: Int): Flow<List<SentenceCard>> {
        return repository.getSentencesForStory(storyId)
    }

    // Parsing Status Events
    private val _importResult = MutableSharedFlow<ImportResult>()
    val importResult: SharedFlow<ImportResult> = _importResult.asSharedFlow()

    // Temp binding state
    val inputText = MutableStateFlow("")

    // Wikipedia and Google Translate Automatic Sync States
    val wikiSearchQuery = MutableStateFlow("")
    val wikiSelectedLanguage = MutableStateFlow("es") // default Spanish
    val wikiTargetLanguage = MutableStateFlow("en") // default English
    val wikiArticles = MutableStateFlow<List<com.example.api.WikipediaArticle>>(emptyList())
    val isWikiLoading = MutableStateFlow(false)
    val wikiMessage = MutableStateFlow<String?>(null)

    // Advanced Live Reader and Caching States
    val activeWikipediaArticle = MutableStateFlow<com.example.model.WikipediaArticle?>(null)
    val wikiTranslationProgress = MutableStateFlow(0f)
    // Background Read Live state (fix-back): the article being translated
    // lives in wikiArticleInProgress, while activeWikipediaArticle is only
    // the VISIBLE article. wikiViewerOpen gates the overlay, so a
    // translation that keeps running after back never re-opens the reader.
    val wikiViewerOpen = MutableStateFlow(false)
    val wikiArticleInProgress = MutableStateFlow<com.example.model.WikipediaArticle?>(null)
    val wikiTranslatedCount = MutableStateFlow(0)
    val wikiTotalSentences = MutableStateFlow(0)
    private var wikiArticleJob: Job? = null
    private var wikiArticleKey: String? = null
    private var wikiImportJob: Job? = null
    val offlineArticles = MutableStateFlow<List<com.example.api.WikipediaCacheManager.CachedArticleInfo>>(emptyList())
    val recentSearchHistory = MutableStateFlow<List<String>>(emptyList())
    val wikiReaderTextSizeMultiplier = MutableStateFlow(1.0f)
    val wikiReaderLayoutMode = MutableStateFlow("bilingual") // bilingual, original, translation
    val wikiSearchSuggestions = MutableStateFlow<List<com.example.model.WikipediaSearchSuggestion>>(emptyList())

    // --- "For you" feed (DS PR 13) ---
    val feedArticles = MutableStateFlow<List<com.example.model.FeedArticle>>(emptyList())
    val feedSelectedTopic = MutableStateFlow("All")
    val feedIsLoading = MutableStateFlow(false)
    val feedIsRefreshing = MutableStateFlow(false)
    val feedIsLoadingMore = MutableStateFlow(false)
    val feedError = MutableStateFlow<String?>(null)
    val feedHasMore = MutableStateFlow(true)
    val feedLanguage = MutableStateFlow("es")

    private val feedSeenIds = mutableSetOf<String>()
    // Base titles already shown, so a page and its subpage (same base
    // title) are never served as two cards. Cleared with feedSeenIds.
    private val feedSeenBaseTitles = mutableSetOf<String>()
    private var feedSourceIndex = 0
    private var feedSources: List<String> = emptyList()
    private var feedLoadedTopic: String? = null
    private var feedLoadedLang: String? = null
    // The in-flight initial feed load. The two LaunchedEffects in ForYouFeed
    // (Unit + profileTargetName) both call loadFeed(); without this guard
    // they race, and the second one's seen-filtered empty batch overwrites
    // the first one's good list. A new load cancels a stale one so the
    // latest requested topic/language always wins.
    private var feedLoadJob: Job? = null

    /** Article (source) language from the profile: the language the user is learning. */
    fun profileTargetIso(): String =
        com.example.util.LanguageUtils.toIsoCode(currentUserFlow.value?.targetLanguage).ifBlank { "es" }

    /** Translation target from the profile: the native language. */
    fun profileNativeIso(): String =
        com.example.util.LanguageUtils.toIsoCode(currentUserFlow.value?.nativeLanguage).ifBlank { "en" }

    private fun resolveFeedLanguage(): String = profileTargetIso()

    /** Pure disambiguation pages ("página de desambiguación" / "disambiguation")
     * are not real articles — skip them in the feed. */
    private fun isDisambiguationPage(a: com.example.model.FeedArticle): Boolean {
        val desc = a.description ?: return false
        return desc.contains("desambiguación", ignoreCase = true) ||
            desc.contains("disambiguation", ignoreCase = true)
    }

    /** Base title: everything before the first "/". A subpage such as
     *  "Historia general de la medicina en Chile/Dedicatoria" shares the
     *  base title of its parent "Historia general de la medicina en Chile". */
    private fun baseTitleOf(a: com.example.model.FeedArticle): String =
        a.title.substringBefore("/").trim()

    /** Dedupe a candidate list by base title, keeping the parent article
     *  when both a parent and one of its subpages are present (the parent
     *  replaces a subpage seen earlier in the list). Order is preserved. */
    private fun dedupeByBaseTitle(articles: List<com.example.model.FeedArticle>): List<com.example.model.FeedArticle> {
        val byBase = linkedMapOf<String, com.example.model.FeedArticle>()
        for (article in articles) {
            val base = baseTitleOf(article)
            val existing = byBase[base]
            if (existing == null) {
                byBase[base] = article
            } else if (existing.title.contains("/") && !article.title.contains("/")) {
                byBase[base] = article
            }
        }
        return byBase.values.toList()
    }

    private fun rebuildFeedSources(topic: String, shuffle: Boolean = false) {
        val sources = if (topic == "All") {
            interests.value + "__trending__"
        } else {
            listOf("__trending__", topic)
        }
        feedSources = if (shuffle) sources.shuffled() else sources
        feedSourceIndex = 0
    }

    private fun toFeedArticle(s: com.example.model.WikipediaSearchSuggestion, lang: String): com.example.model.FeedArticle =
        com.example.model.FeedArticle(
            id = "wiki:${s.pageId}",
            title = s.title,
            excerpt = s.snippet.ifBlank { s.description.orEmpty() },
            source = com.example.model.FeedSource.WIKIPEDIA,
            sourceLabel = "Wikipedia",
            language = lang,
            imageUrl = s.imageUrl,
            pageId = s.pageId,
            description = s.description
        )

    // Result of an initial feed fetch: the articles to show, plus the names
    // of the sources that failed (so a failed request can say what failed
    // instead of rendering as blank space).
    private data class FeedBatchResult(
        val articles: List<com.example.model.FeedArticle>,
        val failedSources: List<String>
    )

    private suspend fun fetchFeedInitialBatch(lang: String, topic: String): FeedBatchResult {
        // LABFEED (temporary diagnostic, remove once the blank Explore is
        // understood): trace the feed request end to end.
        Log.d("LABFEED", "fetchFeedInitialBatch lang=$lang topic=$topic")
        val wiki: List<com.example.model.FeedArticle>
        val gv: List<com.example.model.FeedArticle>
        val ws: List<com.example.model.FeedArticle>
        val failedSources = mutableListOf<String>()
        if (topic == "All") {
            val wikiResults = mutableListOf<com.example.model.WikipediaSearchSuggestion>()
            try {
                wikiResults += com.example.api.WikipediaReaderService.getTrendingWikipediaArticles(lang)
            } catch (e: Exception) {
                // One failing source must not break the feed.
                Log.d("LABFEED", "fetchFeedInitialBatch Wikipedia trending failed: ${e::class.simpleName}: ${e.message}")
                failedSources.add("Wikipedia")
            }
            val interestsList = interests.value
            if (interestsList.isEmpty()) {
                try {
                    wikiResults += com.example.api.WikipediaReaderService.getTrendingWikipediaArticles(lang)
                } catch (e: Exception) {
                    // One failing source must not break the feed.
                    Log.d("LABFEED", "fetchFeedInitialBatch Wikipedia trending (no interests) failed: ${e::class.simpleName}: ${e.message}")
                    if ("Wikipedia" !in failedSources) failedSources.add("Wikipedia")
                }
            } else {
                try {
                    wikiResults += com.example.api.WikipediaReaderService.searchWikipedia(lang, interestsList[0])
                } catch (e: Exception) {
                    // One failing source must not break the feed.
                    Log.d("LABFEED", "fetchFeedInitialBatch Wikipedia search interests[0] failed: ${e::class.simpleName}: ${e.message}")
                    if ("Wikipedia" !in failedSources) failedSources.add("Wikipedia")
                }
                if (interestsList.size > 1) {
                    try {
                        wikiResults += com.example.api.WikipediaReaderService.searchWikipedia(lang, interestsList[1])
                    } catch (e: Exception) {
                        // One failing source must not break the feed.
                        Log.d("LABFEED", "fetchFeedInitialBatch Wikipedia search interests[1] failed: ${e::class.simpleName}: ${e.message}")
                        if ("Wikipedia" !in failedSources) failedSources.add("Wikipedia")
                    }
                }
            }
            wiki = wikiResults.map { toFeedArticle(it, lang) }
            gv = try {
                com.example.api.FeedSourcesService.fetchGlobalVoicesArticles(lang, null)
            } catch (e: Exception) {
                Log.d("LABFEED", "fetchFeedInitialBatch Global Voices (All) failed: ${e::class.simpleName}: ${e.message}")
                failedSources.add("Global Voices")
                emptyList()
            }
            ws = try {
                com.example.api.FeedSourcesService.fetchWikisourceArticles(lang, interests.value.firstOrNull() ?: "Historia")
            } catch (e: Exception) {
                Log.d("LABFEED", "fetchFeedInitialBatch Wikisource (All) failed: ${e::class.simpleName}: ${e.message}")
                failedSources.add("Wikisource")
                emptyList()
            }
        } else {
            wiki = try {
                com.example.api.WikipediaReaderService.searchWikipedia(lang, topic).take(12).map { toFeedArticle(it, lang) }
            } catch (e: Exception) {
                Log.d("LABFEED", "fetchFeedInitialBatch Wikipedia search topic=$topic failed: ${e::class.simpleName}: ${e.message}")
                failedSources.add("Wikipedia")
                emptyList()
            }
            gv = try {
                com.example.api.FeedSourcesService.fetchGlobalVoicesArticles(lang, topic)
            } catch (e: Exception) {
                Log.d("LABFEED", "fetchFeedInitialBatch Global Voices topic=$topic failed: ${e::class.simpleName}: ${e.message}")
                failedSources.add("Global Voices")
                emptyList()
            }
            ws = try {
                com.example.api.FeedSourcesService.fetchWikisourceArticles(lang, topic)
            } catch (e: Exception) {
                Log.d("LABFEED", "fetchFeedInitialBatch Wikisource topic=$topic failed: ${e::class.simpleName}: ${e.message}")
                failedSources.add("Wikisource")
                emptyList()
            }
        }
        // LABFEED: raw per-source counts before dedupe, and which sources
        // failed, so one run shows whether the request fails, returns empty,
        // or returns items that get filtered out.
        Log.d("LABFEED", "fetchFeedInitialBatch lang=$lang topic=$topic wiki=${wiki.size} gv=${gv.size} ws=${ws.size} failedSources=$failedSources")
        // Interleave round-robin across the three sources: one from each
        // list in turn until all lists are exhausted or 12 items collected.
        // Each source list is first deduped by base title (parent kept over
        // its subpages), and the loop also skips any base title already
        // shown, so a page and its subpage never become two cards.
        val sources = listOf(
            dedupeByBaseTitle(wiki).shuffled(),
            dedupeByBaseTitle(gv).shuffled(),
            dedupeByBaseTitle(ws).shuffled()
        )
        val maxSize = sources.maxOfOrNull { it.size } ?: 0
        val batch = mutableListOf<com.example.model.FeedArticle>()
        val batchIds = mutableSetOf<String>()
        val batchBaseTitles = mutableSetOf<String>()
        var index = 0
        while (index < maxSize && batch.size < 12) {
            for (list in sources) {
                if (batch.size >= 12) break
                if (index >= list.size) continue
                val article = list[index]
                if (article.id in feedSeenIds || article.id in batchIds) continue
                val base = baseTitleOf(article)
                if (base in feedSeenBaseTitles || base in batchBaseTitles) continue
                if (isDisambiguationPage(article)) continue
                batch.add(article)
                batchIds.add(article.id)
                batchBaseTitles.add(base)
            }
            index++
        }
        // Only mark the articles actually shown as seen, so the rest stay
        // available for a later load-more pass over the same source.
        batch.forEach { feedSeenIds.add(it.id); feedSeenBaseTitles.add(baseTitleOf(it)) }
        Log.d("LABFEED", "fetchFeedInitialBatch lang=$lang topic=$topic finalBatch=${batch.size} failedSources=$failedSources")
        return FeedBatchResult(batch, failedSources)
    }

    // Error text for an empty feed whose sources failed: names the sources
    // so the failure is explained instead of rendering as blank space.
    private fun feedFailureMessage(failedSources: List<String>): String {
        val names = when (failedSources.size) {
            1 -> failedSources[0]
            2 -> "${failedSources[0]} and ${failedSources[1]}"
            else -> failedSources.dropLast(1).joinToString(", ") + " and " + failedSources.last()
        }
        return "Couldn't load articles from $names. Check your connection and try again."
    }

    fun loadFeed() {
        val lang = resolveFeedLanguage()
        feedLanguage.value = lang
        val topic = feedSelectedTopic.value
        if (topic == feedLoadedTopic && lang == feedLoadedLang && feedArticles.value.isNotEmpty()) return
        // Guard against concurrent loads: if one is already in flight, skip
        // the duplicate call so the two LaunchedEffects in ForYouFeed cannot
        // race. The in-flight load populates the feed.
        if (feedLoadJob?.isActive == true) return
        // The seen sets exist for pagination (loadMore), not for the initial
        // batch: a second initial load in one session must not filter out
        // the articles the first load already showed. Clear them here, the
        // way refreshFeed() already does; the fetch below re-marks what it
        // actually shows.
        feedSeenIds.clear()
        feedSeenBaseTitles.clear()
        feedIsLoading.value = true
        feedError.value = null
        feedLoadJob = viewModelScope.launch {
            // LABFEED (temporary diagnostic): trace the load end to end.
            Log.d("LABFEED", "loadFeed START lang=$lang topic=$topic")
            try {
                val result = fetchFeedInitialBatch(lang, topic)
                // Never let an empty initial result replace a non-empty
                // list: a load whose candidates were all seen returns
                // empty, and that empty batch must not blank a good screen.
                if (result.articles.isNotEmpty() || feedArticles.value.isEmpty()) {
                    feedArticles.value = result.articles
                }
                Log.d("LABFEED", "loadFeed lang=$lang topic=$topic batch=${result.articles.size} failedSources=${result.failedSources} feedArticles.size=${feedArticles.value.size}")
                // An empty batch with failed sources is a failed request, not
                // an empty feed: name the sources so the error state explains
                // it instead of rendering blank space.
                if (result.articles.isEmpty() && result.failedSources.isNotEmpty()) {
                    feedError.value = feedFailureMessage(result.failedSources)
                }
                feedHasMore.value = true
                feedLoadedTopic = topic
                feedLoadedLang = lang
            } catch (e: Exception) {
                Log.d("LABFEED", "loadFeed lang=$lang topic=$topic FAILED: ${e::class.simpleName}: ${e.message}")
                feedError.value = "Failed to load feed. Pull to refresh or try again."
            } finally {
                feedIsLoading.value = false
            }
        }
    }

    fun selectFeedTopic(topic: String) {
        if (topic == feedSelectedTopic.value && feedArticles.value.isNotEmpty()) return
        feedSelectedTopic.value = topic
        feedArticles.value = emptyList()
        feedSeenIds.clear()
        feedSeenBaseTitles.clear()
        feedLoadedTopic = null
        feedLoadedLang = null
        rebuildFeedSources(topic)
        loadFeed()
    }

    fun loadMoreFeed() {
        if (feedIsLoading.value || feedIsRefreshing.value || !feedHasMore.value || feedIsLoadingMore.value) return
        feedIsLoadingMore.value = true
        viewModelScope.launch {
            try {
                if (feedSources.isEmpty()) {
                    rebuildFeedSources(feedSelectedTopic.value)
                }
                val lang = feedLanguage.value
                val topic = feedSelectedTopic.value
                // Wikipedia: a source already searched (e.g. an interest from
                // the initial batch) returns the same articles, all already
                // seen. Walk the rotation until a source yields fresh
                // articles, or a full cycle yields nothing — only then is
                // the Wikipedia side exhausted. Trending picks a random topic
                // per call, so it almost always yields fresh articles and
                // keeps infinite scroll going.
                var wikiFresh: List<com.example.model.FeedArticle> = emptyList()
                var tried = 0
                while (tried < feedSources.size) {
                    val source = feedSources[feedSourceIndex % feedSources.size]
                    feedSourceIndex++
                    tried++
                    val results = try {
                        if (source == "__trending__") {
                            com.example.api.WikipediaReaderService.getTrendingWikipediaArticles(lang)
                        } else {
                            com.example.api.WikipediaReaderService.searchWikipedia(lang, source)
                        }
                    } catch (e: Exception) {
                        emptyList()
                    }
                    val fresh = results.map { toFeedArticle(it, lang) }
                        .filter { it.id !in feedSeenIds && baseTitleOf(it) !in feedSeenBaseTitles && !isDisambiguationPage(it) }
                    if (fresh.isNotEmpty()) {
                        wikiFresh = fresh
                        break
                    }
                }
                // Global Voices and Wikisource, in addition to the Wikipedia
                // rotation above — each wrapped so one failing source never
                // breaks the feed.
                val gv = try {
                    com.example.api.FeedSourcesService.fetchGlobalVoicesArticles(lang, if (topic == "All") null else topic)
                } catch (e: Exception) {
                    emptyList()
                }
                val ws = try {
                    com.example.api.FeedSourcesService.fetchWikisourceArticles(lang, if (topic == "All") interests.value.firstOrNull() ?: "Historia" else topic)
                } catch (e: Exception) {
                    emptyList()
                }
                val gvFresh = gv.filter { it.id !in feedSeenIds && baseTitleOf(it) !in feedSeenBaseTitles && !isDisambiguationPage(it) }
                val wsFresh = ws.filter { it.id !in feedSeenIds && baseTitleOf(it) !in feedSeenBaseTitles && !isDisambiguationPage(it) }
                // Interleave round-robin across the three sources. Each list
                // is deduped by base title first (parent kept over subpages).
                val sources = listOf(
                    dedupeByBaseTitle(wikiFresh).shuffled(),
                    dedupeByBaseTitle(gvFresh).shuffled(),
                    dedupeByBaseTitle(wsFresh).shuffled()
                )
                val maxSize = sources.maxOfOrNull { it.size } ?: 0
                val batch = mutableListOf<com.example.model.FeedArticle>()
                val batchIds = mutableSetOf<String>()
                val batchBaseTitles = mutableSetOf<String>()
                var index = 0
                while (index < maxSize) {
                    for (list in sources) {
                        if (index >= list.size) continue
                        val article = list[index]
                        if (article.id in feedSeenIds || article.id in batchIds) continue
                        val base = baseTitleOf(article)
                        if (base in feedSeenBaseTitles || base in batchBaseTitles) continue
                        if (isDisambiguationPage(article)) continue
                        batch.add(article)
                        batchIds.add(article.id)
                        batchBaseTitles.add(base)
                    }
                    index++
                }
                if (batch.isEmpty()) {
                    feedHasMore.value = false
                } else {
                    batch.forEach { feedSeenIds.add(it.id); feedSeenBaseTitles.add(baseTitleOf(it)) }
                    feedArticles.value = feedArticles.value + batch
                }
            } catch (e: Exception) {
                // Pagination failure keeps the existing feed; no error surfaced.
            } finally {
                feedIsLoadingMore.value = false
            }
        }
    }

    fun refreshFeed() {
        val lang = resolveFeedLanguage()
        feedLanguage.value = lang
        val topic = feedSelectedTopic.value
        feedIsRefreshing.value = true
        feedError.value = null
        feedArticles.value = emptyList()
        feedSeenIds.clear()
        feedSeenBaseTitles.clear()
        feedLoadedTopic = null
        feedLoadedLang = null
        rebuildFeedSources(topic, shuffle = true)
        viewModelScope.launch {
            try {
                val result = fetchFeedInitialBatch(lang, topic)
                feedArticles.value = result.articles
                // An empty batch with failed sources is a failed request, not
                // an empty feed: name the sources so the error state explains
                // it instead of rendering blank space.
                if (result.articles.isEmpty() && result.failedSources.isNotEmpty()) {
                    feedError.value = feedFailureMessage(result.failedSources)
                }
                feedHasMore.value = true
                feedLoadedTopic = topic
                feedLoadedLang = lang
            } catch (e: Exception) {
                feedError.value = "Failed to load feed. Pull to refresh or try again."
            } finally {
                feedIsRefreshing.value = false
            }
        }
    }

    // --- Automatic/Trending Wikipedia Articles (Home Screen) ---
    val automaticWikipediaArticles = MutableStateFlow<List<com.example.model.WikipediaSearchSuggestion>>(emptyList())
    val isAutomaticWikiLoading = MutableStateFlow(false)

    fun searchWikipedia() {
        viewModelScope.launch {
            val q = wikiSearchQuery.value.trim()
            if (q.isEmpty()) {
                wikiArticles.value = emptyList()
                wikiSearchSuggestions.value = emptyList()
                return@launch
            }
            isWikiLoading.value = true
            wikiMessage.value = null
            try {
                // Fetch Suggestions containing Rich images and summaries
                val richSuggestions = com.example.api.WikipediaReaderService.searchWikipedia(
                    lang = profileTargetIso(),
                    query = q
                )
                wikiSearchSuggestions.value = richSuggestions
                addRecentSearch(q)

                // Populate older simple articles list format for compatibility
                wikiArticles.value = richSuggestions.map {
                    com.example.api.WikipediaArticle(
                        title = it.title,
                        snippet = it.snippet,
                        pageId = it.pageId
                    )
                }
                
                if (richSuggestions.isEmpty()) {
                    wikiMessage.value = "No Wikipedia results found."
                }
            } catch (e: Exception) {
                wikiMessage.value = "Failed to search Wikipedia: ${e.message}"
            } finally {
                isWikiLoading.value = false
            }
        }
    }

    fun selectAndTranslateWikipediaArticle(
        lang: String = profileTargetIso(),
        targetLang: String = profileNativeIso(),
        title: String
    ) {
        val isoSource = com.example.util.LanguageUtils.toIsoCode(lang)
        val isoTarget = com.example.util.LanguageUtils.toIsoCode(targetLang)
        if (isoSource == isoTarget) {
            val displayName = com.example.util.LanguageUtils.toDisplayName(isoTarget)
            wikiMessage.value = "Source and translation languages are both $displayName. Choose a different translation language."
            return
        }

        val key = "$isoSource:$isoTarget:$title"

        // Re-opening the same article while it is still translating: do not
        // start a second job. Just show the viewer again with the live
        // in-progress article; the loop keeps feeding it.
        if (wikiArticleJob?.isActive == true && wikiArticleKey == key) {
            activeWikipediaArticle.value = wikiArticleInProgress.value
            wikiViewerOpen.value = true
            return
        }

        // A different article is already translating: cancel that one job
        // only, so two jobs never write into the same visible state. The
        // cancelled job's finally block leaves isWikiLoading alone (its key
        // no longer matches), so the new job owns the loading state.
        if (wikiArticleJob?.isActive == true) {
            wikiArticleJob?.cancel()
        }

        isWikiLoading.value = true
        wikiTranslationProgress.value = 0f
        wikiTranslatedCount.value = 0
        wikiTotalSentences.value = 0
        wikiMessage.value = "Loading Wikipedia..."
        wikiViewerOpen.value = true
        wikiArticleKey = key

        wikiArticleJob = viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                // First check if cached and matches revision id
                val cached = com.example.api.WikipediaCacheManager.getCachedArticle(context, isoSource, isoTarget, title)
                val latestRev = if (cached != null) com.example.api.WikipediaCacheManager.fetchLatestRevisionId(isoSource, title) else -1L
                
                if (cached != null && cached.elements.isNotEmpty() && (latestRev == -1L || latestRev == cached.revId)) {
                    wikiArticleInProgress.value = cached
                    activeWikipediaArticle.value = cached
                    wikiTranslationProgress.value = 1f
                    wikiTranslatedCount.value = cached.elements.size
                    wikiTotalSentences.value = cached.elements.size
                    wikiMessage.value = null
                    return@launch
                }
                
                // Fetch live prose sentences
                val article = com.example.api.WikipediaReaderService.fetchAndParseArticle(isoSource, isoTarget, title)
                wikiArticleInProgress.value = article
                wikiTotalSentences.value = article.elements.size
                if (wikiViewerOpen.value && wikiArticleKey == key) {
                    activeWikipediaArticle.value = article
                }
                if (article.elements.isEmpty()) {
                    wikiTranslationProgress.value = 1f
                    wikiMessage.value = null
                    return@launch
                }
                wikiMessage.value = null
                
                // Periodically trigger background sync condition checks
                com.example.api.WikipediaBackgroundSync.triggerBackgroundSyncIfNeeded(context, viewModelScope)
                
                // Translate sentences incrementally via Google Translate
                val elements = article.elements.toMutableList()
                var processedCount = 0
                
                for (i in elements.indices) {
                    val elem = elements[i]
                    if (elem.originalText.isNotEmpty() && elem.translatedText.isEmpty()) {
                        val translation = com.example.api.WikipediaReaderService.translateElement(context, isoSource, isoTarget, elem)
                        elements[i] = if (translation.isNotBlank()) {
                            elem.copy(translatedText = translation, metaValue = "")
                        } else {
                            elem.copy(translatedText = "", metaValue = "translation_unavailable")
                        }
                        processedCount++
                        
                        // Emit progressive update so UI updates immediately.
                        // Always write the in-progress article; only mirror
                        // it to the visible article while the viewer is open
                        // for this article, so closing the reader never
                        // re-opens it mid-translation.
                        wikiArticleInProgress.value = article.copy(elements = elements.toList())
                        wikiTranslatedCount.value = processedCount
                        wikiTranslationProgress.value = (processedCount.toFloat() / elements.size)
                        if (wikiViewerOpen.value && wikiArticleKey == key) {
                            activeWikipediaArticle.value = wikiArticleInProgress.value
                        }
                    }
                }
                wikiTranslationProgress.value = 1f
                
                // Cache only when sentences translated cleanly without failures
                val hasRealTranslation = elements.any {
                    it.originalText.isNotBlank() &&
                        it.translatedText.isNotBlank() &&
                        it.translatedText != it.originalText
                }
                val hasUnavailable = elements.any { it.metaValue == "translation_unavailable" }
                if (hasRealTranslation && !hasUnavailable) {
                    val fullyTranslated = article.copy(elements = elements.toList())
                    com.example.api.WikipediaCacheManager.saveArticleToCache(context, fullyTranslated)
                    loadOfflineArticlesIndex()
                }
            } catch (e: Exception) {
                // Cancellation (a different article was selected) is not a
                // failure: let it propagate without touching the UI, the new
                // job owns the loading state now.
                if (e is CancellationException) throw e
                Log.e("ReaderVM", "Wikipedia article translation failed", e)
                val anyCached = com.example.api.WikipediaCacheManager.getCachedArticle(context, isoSource, isoTarget, title)
                if (anyCached != null && anyCached.elements.isNotEmpty()) {
                    wikiArticleInProgress.value = anyCached
                    if (wikiViewerOpen.value && wikiArticleKey == key) {
                        activeWikipediaArticle.value = anyCached
                    }
                    wikiTranslationProgress.value = 1f
                    wikiMessage.value = null
                } else {
                    wikiMessage.value = "Unable to load Wikipedia article. Check connection."
                }
            } finally {
                // Only this job may clear the loading state, and only while
                // it is still the current article. A newer job (different
                // article) has already taken over by the time a cancelled
                // job reaches here, so it must not switch loading off.
                // Also clear the in-progress article so the MainActivity
                // background banner does not keep showing this (finished)
                // job's count during a later Import (feature-progress:
                // the banner takes the Read Live branch while
                // wikiArticleInProgress is non-null, which would mask
                // the Import stage message).
                if (wikiArticleKey == key) {
                    isWikiLoading.value = false
                    wikiArticleInProgress.value = null
                }
            }
        }
    }

    fun selectFeedArticle(article: com.example.model.FeedArticle) {
        if (article.source == com.example.model.FeedSource.WIKIPEDIA) {
            selectAndTranslateWikipediaArticle(lang = article.language, targetLang = profileNativeIso(), title = article.title)
        } else {
            selectAndTranslateFeedArticle(article)
        }
    }

    fun selectAndTranslateFeedArticle(article: com.example.model.FeedArticle) {
        val isoSource = com.example.util.LanguageUtils.toIsoCode(article.language)
        val isoTarget = com.example.util.LanguageUtils.toIsoCode(profileNativeIso())
        if (isoSource == isoTarget) {
            val displayName = com.example.util.LanguageUtils.toDisplayName(isoTarget)
            wikiMessage.value = "Source and translation languages are both $displayName. Choose a different translation language."
            return
        }

        val key = "${article.source}:${isoSource}:${isoTarget}:${article.id}"

        // Re-opening the same article while it is still translating: do not
        // start a second job. Just show the viewer again with the live
        // in-progress article; the loop keeps feeding it.
        if (wikiArticleJob?.isActive == true && wikiArticleKey == key) {
            activeWikipediaArticle.value = wikiArticleInProgress.value
            wikiViewerOpen.value = true
            return
        }

        // A different article is already translating: cancel that one job
        // only, so two jobs never write into the same visible state. The
        // cancelled job's finally block leaves isWikiLoading alone (its key
        // no longer matches), so the new job owns the loading state.
        if (wikiArticleJob?.isActive == true) {
            wikiArticleJob?.cancel()
        }

        isWikiLoading.value = true
        wikiTranslationProgress.value = 0f
        wikiTranslatedCount.value = 0
        wikiTotalSentences.value = 0
        wikiMessage.value = "Loading article..."
        wikiViewerOpen.value = true
        wikiArticleKey = key

        wikiArticleJob = viewModelScope.launch {
            val context = getApplication<Application>()
            try {
                // Fetch full text via the feed sources service. No cache:
                // the Wikipedia cache is keyed by lang+title and would
                // collide with a same-titled Wikipedia article.
                val fetched = com.example.api.FeedSourcesService.fetchFeedArticleContent(article, isoTarget)
                wikiArticleInProgress.value = fetched
                wikiTotalSentences.value = fetched.elements.size
                if (wikiViewerOpen.value && wikiArticleKey == key) {
                    activeWikipediaArticle.value = fetched
                }
                if (fetched.elements.isEmpty()) {
                    wikiTranslationProgress.value = 1f
                    wikiMessage.value = null
                    return@launch
                }
                wikiMessage.value = null

                // Periodically trigger background sync condition checks
                com.example.api.WikipediaBackgroundSync.triggerBackgroundSyncIfNeeded(context, viewModelScope)

                // Translate sentences incrementally via Google Translate
                val elements = fetched.elements.toMutableList()
                var processedCount = 0

                for (i in elements.indices) {
                    val elem = elements[i]
                    if (elem.originalText.isNotEmpty() && elem.translatedText.isEmpty()) {
                        val translation = com.example.api.WikipediaReaderService.translateElement(context, isoSource, isoTarget, elem)
                        elements[i] = if (translation.isNotBlank()) {
                            elem.copy(translatedText = translation, metaValue = "")
                        } else {
                            elem.copy(translatedText = "", metaValue = "translation_unavailable")
                        }
                        processedCount++

                        // Emit progressive update so UI updates immediately.
                        // Always write the in-progress article; only mirror
                        // it to the visible article while the viewer is open
                        // for this article, so closing the reader never
                        // re-opens it mid-translation.
                        wikiArticleInProgress.value = fetched.copy(elements = elements.toList())
                        wikiTranslatedCount.value = processedCount
                        wikiTranslationProgress.value = (processedCount.toFloat() / elements.size)
                        if (wikiViewerOpen.value && wikiArticleKey == key) {
                            activeWikipediaArticle.value = wikiArticleInProgress.value
                        }
                    }
                }
                wikiTranslationProgress.value = 1f
            } catch (e: Exception) {
                // Cancellation (a different article was selected) is not a
                // failure: let it propagate without touching the UI, the new
                // job owns the loading state now.
                if (e is CancellationException) throw e
                Log.e("ReaderVM", "Feed article translation failed", e)
                wikiMessage.value = "Unable to load article. Check connection."
            } finally {
                // Only this job may clear the loading state, and only while
                // it is still the current article. A newer job (different
                // article) has already taken over by the time a cancelled
                // job reaches here, so it must not switch loading off.
                // Also clear the in-progress article so the MainActivity
                // background banner does not keep showing this (finished)
                // job's count during a later Import.
                if (wikiArticleKey == key) {
                    isWikiLoading.value = false
                    wikiArticleInProgress.value = null
                }
            }
        }
    }

    fun loadOfflineArticlesIndex() {
        offlineArticles.value = com.example.api.WikipediaCacheManager.getCachedArticlesIndex(getApplication())
    }

    fun addRecentSearch(query: String) {
        if (query.isBlank()) return
        val current = recentSearchHistory.value.toMutableList()
        current.remove(query)
        current.add(0, query)
        if (current.size > 8) current.removeAt(current.size - 1)
        recentSearchHistory.value = current
        saveRecentSearches(current)
    }

    private fun saveRecentSearches(list: List<String>) {
        val prefs = sharedPrefs
        val jsonArray = org.json.JSONArray()
        list.forEach { jsonArray.put(it) }
        prefs.edit().putString("wiki_recent_searches_list", jsonArray.toString()).apply()
    }

    fun loadRecentSearches() {
        val prefs = sharedPrefs
        val jsonStr = prefs.getString("wiki_recent_searches_list", "[]") ?: "[]"
        try {
            val arr = org.json.JSONArray(jsonStr)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                list.add(arr.getString(i))
            }
            recentSearchHistory.value = list
        } catch (e: Exception) {
            Log.e("ReaderVM", "Failed to load recent searches", e)
        }
    }

    fun clearRecentSearches() {
        recentSearchHistory.value = emptyList()
        sharedPrefs.edit().remove("wiki_recent_searches_list").apply()
    }

    fun closeWikipediaArticle() {
        // Close the viewer only. The translation keeps running in the
        // background (fix-back): its loop writes to wikiArticleInProgress,
        // never re-opens the visible article, and clears isWikiLoading when
        // it finishes, so the background banner disappears on its own.
        // Deliberately no cancel here, and no reset of isWikiLoading or
        // wikiTranslationProgress (the background banner uses them).
        wikiViewerOpen.value = false
        activeWikipediaArticle.value = null
    }

    fun importWikipediaArticle(title: String, targetLang: String = profileNativeIso()) {
        // A new import replaces a running one (two imports must not write
        // the same story tables concurrently). Back / tab switch never
        // cancels an import: it keeps running and navigates to the feed on
        // success via MainActivity's importResult collector.
        if (wikiImportJob?.isActive == true) {
            wikiImportJob?.cancel()
        }
        wikiImportJob = viewModelScope.launch {
            val isoSource = com.example.util.LanguageUtils.toIsoCode(profileTargetIso())
            val isoTarget = com.example.util.LanguageUtils.toIsoCode(targetLang)
            if (isoSource == isoTarget) {
                val displayName = com.example.util.LanguageUtils.toDisplayName(isoTarget)
                val msg = "Source and translation languages are both $displayName. Choose a different translation language."
                wikiMessage.value = msg
                _importResult.emit(ImportResult.Error(msg))
                return@launch
            }

            isWikiLoading.value = true
            wikiMessage.value = "Fetching Wikipedia body content..."
            try {
                val extract = com.example.api.WikipediaAndTranslationService.fetchArticleExtract(isoSource, title)
                if (extract.trim().isEmpty()) {
                    wikiMessage.value = "The selected Wikipedia article has no text content."
                    return@launch
                }

                val sourceDisplay = com.example.util.LanguageUtils.toDisplayName(isoSource)
                val targetDisplay = com.example.util.LanguageUtils.toDisplayName(isoTarget)
                wikiMessage.value = "Translating sentence blocks into $targetDisplay..."
                val pairs = com.example.api.WikipediaAndTranslationService.translateText(isoSource, extract, isoTarget)
                if (pairs.isEmpty()) {
                    wikiMessage.value = "Failed to translate article content into $targetDisplay."
                    return@launch
                }

                wikiMessage.value = "Localizing sentences in database..."
                // Find or insert "Wikipedia Imports" group
                val currentGroups = repository.allGroups.first()
                var group = currentGroups.find { it.name.trim().lowercase() == "wikipedia imports" }
                val groupId = if (group != null) {
                    group.id
                } else {
                    repository.insertGroup(StoryGroup(name = "Wikipedia Imports")).toInt()
                }

                // Insert dynamic story
                val cleanTitle = "[WP:${isoSource.uppercase()}→${isoTarget.uppercase()}] $title"
                val storyToInsert = Story(
                    groupId = groupId,
                    title = cleanTitle,
                    language = sourceDisplay,
                    translationLanguage = targetDisplay
                )
                val storyId = repository.insertStory(storyToInsert).toInt()

                // Insert all sentence pairs
                val cards = pairs.mapIndexed { idx, pair ->
                    SentenceCard(
                        storyId = storyId,
                        originalText = pair.original,
                        translatedText = pair.translated,
                        isSaved = false,
                        orderIndex = idx
                    )
                }
                repository.insertAll(cards)

                // Select the new story
                val freshStory = storyToInsert.copy(id = storyId)
                selectStory(freshStory)

                val truncatedNote = if (cards.size >= com.example.api.WikipediaAndTranslationService.MAX_TRANSLATE_SENTENCES) {
                    " (article truncated at ${com.example.api.WikipediaAndTranslationService.MAX_TRANSLATE_SENTENCES} sentences)"
                } else ""
                wikiMessage.value = "Successfully imported & translated ${cards.size} sentences ($sourceDisplay → $targetDisplay)!$truncatedNote"
                _importResult.emit(ImportResult.Success(cards.size, "Wikipedia article '$title' imported successfully!"))
            } catch (e: Exception) {
                // Cancellation (a newer import replaced this one) is not a
                // failure: propagate without emitting an error, the new
                // import owns the loading state now.
                if (e is CancellationException) throw e
                wikiMessage.value = "Failed to import Wikipedia article: ${e.message}"
                _importResult.emit(ImportResult.Error("Failed to import Wikipedia: ${e.message}"))
            } finally {
                // Only the current import may clear loading; a newer import
                // has taken over if this job was cancelled for it.
                if (wikiImportJob == coroutineContext[Job]) {
                    isWikiLoading.value = false
                }
            }
        }
    }

    init {
        // Initialize Wikipedia caches and search history
        com.example.api.WikipediaReaderService.initTranslationMemory(application)
        loadOfflineArticlesIndex()
        loadRecentSearches()

        // Check Remember Me persistence
        val remember = sharedPrefs.getBoolean("key_remember_me_enabled", true)
        if (!remember) {
            authRepository.logout()
        }

        // Load initial settings
        fontSizeScale.value = sharedPrefs.getFloat("key_font_size", 1.0f)
        val modeStr = sharedPrefs.getString("key_dark_mode", "system")
        isDarkMode.value = when (modeStr) {
            "dark" -> true
            "light" -> false
            else -> null
        }
        showTranslationAlways.value = sharedPrefs.getBoolean("key_show_translation", true)
        speechPitch.value = sharedPrefs.getFloat("key_speech_pitch", 1.0f)
        speechRate.value = sharedPrefs.getFloat("key_speech_rate", 1.0f)

        // Save settings automatically when changed
        viewModelScope.launch {
            fontSizeScale.collect { sharedPrefs.edit().putFloat("key_font_size", it).apply() }
        }
        viewModelScope.launch {
            isDarkMode.collect { mode ->
                val strValue = when (mode) {
                    true -> "dark"
                    false -> "light"
                    else -> "system"
                }
                sharedPrefs.edit().putString("key_dark_mode", strValue).apply()
            }
        }
        viewModelScope.launch {
            showTranslationAlways.collect { sharedPrefs.edit().putBoolean("key_show_translation", it).apply() }
        }
        viewModelScope.launch {
            speechPitch.collect { sharedPrefs.edit().putFloat("key_speech_pitch", it).apply() }
        }
        viewModelScope.launch {
            speechRate.collect { sharedPrefs.edit().putFloat("key_speech_rate", it).apply() }
        }

        // Automatically prefill sample data with structured groups and stories if blank on start
        viewModelScope.launch {
            val list = repository.allGroups.first()
            if (list.isEmpty()) {
                loadInitialFablesData()
            } else if (activeStoryId.value == null) {
                // Pull the first story to display as default
                val stories = repository.allStories.first()
                if (stories.isNotEmpty() && activeStoryId.value == null) {
                    selectStory(stories.first())
                }
            }
        }
        
        // Auto-synchronize Firestore / Firebase auth profile changes into Room local progress database
        viewModelScope.launch {
            authRepository.currentUserFlow.collect { firebaseUser ->
                if (firebaseUser != null) {
                    val completed = !firebaseUser.nativeLanguage.isNullOrEmpty() && !firebaseUser.targetLanguage.isNullOrEmpty()
                    isOnboardingCompleted.value = completed
                    if (completed) {
                        sharedPrefs.edit().putBoolean("key_onboarding_completed", true).apply()
                        val existing = repository.getUserProgress() ?: UserProgress()
                        repository.insertUserProgress(
                            existing.copy(
                                userName = firebaseUser.name,
                                nativeLanguage = firebaseUser.nativeLanguage ?: "",
                                targetLanguage = firebaseUser.targetLanguage ?: "",
                                levelXP = firebaseUser.xp,
                                currentStreak = firebaseUser.streak,
                                levelTitle = getLevelTitleForXP(firebaseUser.xp)
                            )
                        )
                    }
                    if (!firebaseUser.uid.startsWith("simulated_") && firebaseUser.uid != "guest_user_uid") {
                        syncCloudUserData(firebaseUser.uid)
                    }
                } else {
                    isOnboardingCompleted.value = false
                }
            }
        }

        // Automatically upload local Room progress to Firestore cloud once modified locally
        viewModelScope.launch {
            repository.userProgress.collect { localProgress ->
                if (localProgress != null) {
                    val firebaseUser = authRepository.currentUserFlow.value
                    if (firebaseUser != null) {
                        val xpDelta = localProgress.levelXP - firebaseUser.xp
                        if (xpDelta > 0) {
                            authRepository.addXP(xpDelta)
                        }
                        if (localProgress.currentStreak != firebaseUser.streak) {
                            authRepository.incrementStreak(localProgress.currentStreak)
                        }
                    }
                }
            }
        }

        initializeProgressData()
        fetchDiscoverData()

        // Reactive automatic/recommended articles loader for Wikipedia spotlight on home screen
        viewModelScope.launch {
            wikiSelectedLanguage.collect { lang ->
                loadAutomaticWikipediaArticles(lang)
            }
        }
    }

    fun syncCloudUserData(uid: String) {
        if (uid.isEmpty() || uid.startsWith("simulated_") || uid == "guest_user_uid") return
        viewModelScope.launch {
            try {
                val firebaseManager = com.example.data.remote.firebase.FirebaseManager.getInstance(getApplication())
                val cloudRepo = com.example.data.remote.firebase.UserCloudRepository(uid, firebaseManager.firestore)

                // 1. Sync User Progress & Settings
                val localProgress = repository.getUserProgress()
                if (localProgress != null) {
                    cloudRepo.syncUserProgress(localProgress)
                }

                // 2. Sync local story groups and stories to cloud
                val localGroups = repository.allGroups.first()
                for (group in localGroups) {
                    cloudRepo.upsertStoryGroup(group)
                    val groupStories = repository.allStories.first().filter { it.groupId == group.id }
                    for (story in groupStories) {
                        cloudRepo.upsertStory(story, group.cloudId)
                    }
                }
            } catch (e: Exception) {
                Log.w("ReaderVM", "Cloud sync notice: ${e.message}")
            }
        }
    }

    fun loadAutomaticWikipediaArticles(lang: String) {
        viewModelScope.launch {
            isAutomaticWikiLoading.value = true
            try {
                val articles = com.example.api.WikipediaReaderService.getTrendingWikipediaArticles(lang)
                automaticWikipediaArticles.value = articles
            } catch (e: Exception) {
                Log.e("ReaderViewModel", "Failed to load automatic Wiki spotlights", e)
            } finally {
                isAutomaticWikiLoading.value = false
            }
        }
    }

    private suspend fun loadInitialFablesData() {
        // Create initial Group
        val groupId = repository.insertGroup(StoryGroup(name = "Classic Tales"))
        
        // Create initial Story 1
        val story1Id = repository.insertStory(
            Story(
                groupId = groupId.toInt(),
                title = "The Tortoise & The Hare",
                language = "Spanish",
                translationLanguage = "English"
            )
        )
        
        // Fables Story content
        val fableString = """
            Había una vez una tortuga y una liebre. | Once upon a time there was a tortoise and a hare.
            La liebre corría muy rápido y se burlaba de la tortuga. | The hare ran very fast and made fun of the tortoise.
            Un día, la tortuga desafió a la liebre a una carrera. | One day, the tortoise challenged the hare to a race.
            La liebre aceptó, muy segura de sí misma. | The hare accepted, very confident in herself.
            Al comenzar la carrera, la liebre salió corriendo velozmente. | As the race began, the hare shot ahead swiftly.
            Viendo que llevaba mucha ventaja, la liebre decidió tomar una siesta. | Seeing that she had a huge lead, the hare decided to take a nap.
            Mientras la liebre dormía, la tortuga siguió caminando lentamente pero sin detenerse. | While the hare was sleeping, the tortoise kept walking slowly but without stopping.
            Poco a poco, la tortuga se acercó a la línea de meta. | Little by little, the tortoise approached the finish line.
            Cuando la liebre despertó, vio que la tortuga estaba a punto de ganar. | When the hare woke up, she saw that the tortoise was about to win.
            La liebre corrió con todas sus fuerzas, pero ya era tarde. | The hare ran with all her might, but it was too late.
            La tortuga cruzó la meta primero y ganó la carrera. | The tortoise crossed the finish line first and won the race.
            La constancia vence a la rapidez. | Consistency beats speed.
        """.trimIndent()
        
        val parsed1 = parseBilingualLines(fableString, story1Id.toInt())
        repository.insertAll(parsed1)

        // Create initial Story 2 for demo purposes
        val story2Id = repository.insertStory(
            Story(
                groupId = groupId.toInt(),
                title = "Evening in Berlin",
                language = "German",
                translationLanguage = "English"
            )
        )
        val berlinString = """
            Der Wind weht sanft durch die Straßen Berlins. | The wind blows softly through the streets of Berlin.
            Die Lichter de Stadt begannen herrlich zu leuchten. | The city lights began to glow magnificently.
            Es war ein magischer Moment an einem Sommerabend. | It was a magical moment on a summer evening.
            Überall saßen Menschen in gemütlichen Straßencafés. | People were sitting everywhere in cozy street cafes.
            Sie tranken Kaffee, plauderten und lachten gemeinsam. | They drank coffee, chatted and laughed together.
            Ein Straßenmusiker spielte eine sanfte Melodie auf seiner Gitarre. | A street musician played a gentle melody on his guitar.
            Das Leben fühlte sich friedlich und vollkommen an. | Life felt peaceful and complete.
        """.trimIndent()

        val parsed2 = parseBilingualLines(berlinString, story2Id.toInt())
        repository.insertAll(parsed2)

        // Select the first story
        val firstStory = Story(
            id = story1Id.toInt(),
            groupId = groupId.toInt(),
            title = "The Tortoise & The Hare",
            language = "Spanish",
            translationLanguage = "English"
        )
        selectStory(firstStory)
    }

    fun selectStory(story: Story) {
        activeStory.value = story
        activeStoryId.value = story.id
    }

    // --- Story Groups & Stories Management Functions ---
    fun addGroup(name: String) {
        viewModelScope.launch {
            if (name.trim().isNotEmpty()) {
                repository.insertGroup(StoryGroup(name = name.trim()))
                _importResult.emit(ImportResult.Success(0, "Group '$name' created!"))
            } else {
                _importResult.emit(ImportResult.Error("Group name cannot be empty."))
            }
        }
    }

    fun deleteGroup(group: StoryGroup) {
        viewModelScope.launch {
            repository.deleteGroup(group)
            // If the deleted group contained our active story, reset selected story
            val active = activeStory.value
            if (active != null && active.groupId == group.id) {
                resetActiveStorySelection()
            }
            _importResult.emit(ImportResult.Success(0, "Category and all its stories deleted."))
        }
    }

    fun addStoryToGroup(groupId: Int, title: String, content: String? = null, onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch {
            val trimmedTitle = title.trim()
            if (trimmedTitle.isEmpty()) {
                _importResult.emit(ImportResult.Error("Story title cannot be empty."))
                return@launch
            }

            val storyId = repository.insertStory(Story(groupId = groupId, title = trimmedTitle))
            var sentenceCount = 0

            content?.let { rawText ->
                if (rawText.trim().isNotEmpty()) {
                    val parsed = parseBilingualLines(rawText, storyId.toInt())
                    if (parsed.isNotEmpty()) {
                        repository.insertAll(parsed)
                        sentenceCount = parsed.size
                    }
                }
            }

            // Automatically select the freshly added story!
            val newStory = Story(id = storyId.toInt(), groupId = groupId, title = trimmedTitle)
            selectStory(newStory)

            _importResult.emit(
                ImportResult.Success(
                    sentenceCount,
                    "Story '$trimmedTitle' created successfully!"
                )
            )
            onSuccess?.invoke()
        }
    }

    fun deleteStory(story: Story) {
        viewModelScope.launch {
            repository.deleteStory(story)
            if (activeStoryId.value == story.id) {
                resetActiveStorySelection()
            }
            val uid = currentUserFlow.value?.uid
            if (uid != null && !uid.startsWith("simulated_") && uid != "guest_user_uid") {
                val firebaseManager = com.example.data.remote.firebase.FirebaseManager.getInstance(getApplication())
                val cloudRepo = com.example.data.remote.firebase.UserCloudRepository(uid, firebaseManager.firestore)
                cloudRepo.deleteStory(story.cloudId)
            }
            _importResult.emit(ImportResult.Success(0, "Story '${story.title}' deleted."))
        }
    }

    fun updateStoryProgress(storyId: Int, lastReadIndex: Int) {
        viewModelScope.launch {
            allStories.value.find { it.id == storyId }?.let { story ->
                val updated = story.copy(lastReadIndex = lastReadIndex)
                repository.updateStory(updated)
                if (activeStory.value?.id == storyId) {
                    activeStory.value = updated
                }
                val uid = currentUserFlow.value?.uid
                if (uid != null && !uid.startsWith("simulated_") && uid != "guest_user_uid") {
                    val firebaseManager = com.example.data.remote.firebase.FirebaseManager.getInstance(getApplication())
                    val cloudRepo = com.example.data.remote.firebase.UserCloudRepository(uid, firebaseManager.firestore)
                    cloudRepo.updateStoryProgress(story.cloudId, lastReadIndex)
                }
            }
        }
    }

    private fun resetActiveStorySelection() {
        viewModelScope.launch {
            // Find any surviving story to switch to
            val stories = repository.allStories.first()
            if (stories.isNotEmpty()) {
                selectStory(stories.first())
            } else {
                activeStory.value = null
                activeStoryId.value = null
            }
        }
    }

    // --- Sentences Operations ---
    // Note: the old toggleSaved(id, isSaved) was removed: it had no callers
    // (all call sites use toggleSavedDirect) and it synced the wrong cloud
    // document ("sent_$id" instead of the sentence's real cloudId).
    fun toggleSavedDirect(sentence: SentenceCard) {
        viewModelScope.launch {
            val newSaved = !sentence.isSaved
            repository.update(sentence.copy(isSaved = newSaved))
            // Saving a sentence can unlock the "starred_10" achievement.
            val prog = repository.getUserProgress() ?: UserProgress()
            val todayCount = repository.getActivityLog(getCurrentDateStr())?.sentencesRead ?: 0
            checkAndUnlockAchievements(prog, todayCount)
            val uid = currentUserFlow.value?.uid
            if (uid != null && !uid.startsWith("simulated_") && uid != "guest_user_uid") {
                val firebaseManager = com.example.data.remote.firebase.FirebaseManager.getInstance(getApplication())
                val cloudRepo = com.example.data.remote.firebase.UserCloudRepository(uid, firebaseManager.firestore)
                cloudRepo.updateSentenceSaved(sentence.cloudId.ifEmpty { "sent_${sentence.id}" }, newSaved)
            }
        }
    }

    fun importText(text: String, append: Boolean = false) {
        val currentStory = activeStory.value
        if (currentStory == null) {
            viewModelScope.launch {
                _importResult.emit(ImportResult.Error("Please select or create a Story in the Library first."))
            }
            return
        }

        viewModelScope.launch {
            if (text.trim().isEmpty()) {
                _importResult.emit(ImportResult.Error("Input text is empty."))
                return@launch
            }

            val parsedList = parseBilingualLines(text, currentStory.id)
            if (parsedList.isEmpty()) {
                _importResult.emit(ImportResult.Error("No valid bilingual sentences found. Format lines as 'Original | Translation'"))
                return@launch
            }

            if (!append) {
                // Clear existing sentences for THIS specific story
                val list = repository.getSentencesForStory(currentStory.id).first()
                for (s in list) {
                    repository.delete(s)
                }
            }

            repository.insertAll(parsedList)
            _importResult.emit(
                ImportResult.Success(
                    parsedList.size,
                    "Successfully imported ${parsedList.size} sentences to '${currentStory.title}'!"
                )
            )
        }
    }

    fun clearActiveStorySentences() {
        val currentStory = activeStory.value ?: return
        viewModelScope.launch {
            val list = repository.getSentencesForStory(currentStory.id).first()
            for (s in list) {
                repository.delete(s)
            }
            _importResult.emit(ImportResult.Success(0, "Cleared all sentences for story: ${currentStory.title}"))
        }
    }

    private fun parseBilingualLines(text: String, targetStoryId: Int): List<SentenceCard> {
        val lines = text.split("\n")
        val parsed = mutableListOf<SentenceCard>()

        for (line in lines) {
            val trimmedLine = line.trim()
            if (trimmedLine.isEmpty()) continue

            val parts = trimmedLine.split("|")
            if (parts.size >= 2) {
                val original = parts[0].trim()
                val translation = parts.subList(1, parts.size).joinToString("|").trim()
                
                if (original.isNotEmpty() && translation.isNotEmpty()) {
                    parsed.add(
                        SentenceCard(
                            storyId = targetStoryId,
                            originalText = original,
                            translatedText = translation,
                            isSaved = false,
                            orderIndex = parsed.size
                        )
                    )
                }
            }
        }
        return parsed
    }

    // --- Core High-Fidelity Progress System Logic ---

    fun getMonthlyChallenge(monthStr: String): Flow<MonthlyChallenge?> {
        return repository.getMonthlyChallenge(monthStr)
    }

    fun getCurrentDateStr(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    fun getCurrentMonthStr(): String {
        return SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    }

    fun getLevelTitleForXP(xp: Int): String {
        return when {
            xp < 100 -> "Reader"
            xp < 300 -> "Explorer"
            xp < 800 -> "Scholar"
            xp < 1500 -> "Linguist"
            xp < 3000 -> "Polyglot"
            else -> "Master Reader"
        }
    }

    fun initializeProgressData() {
        viewModelScope.launch {
            // Check if UserProgress row is present; if not, create default
            val prog = repository.getUserProgress()
            if (prog == null) {
                repository.insertUserProgress(
                    UserProgress(
                        id = 1,
                        currentStreak = 0,
                        longestStreak = 0,
                        lastReadDate = "",
                        shieldsCount = 0, // Real empty start: no starter shields or XP.
                        levelTitle = "Reader",
                        levelXP = 0,
                        currentGoalSentences = 10,
                        difficulty = "Intermediate"
                    )
                )
            }

            // Check if monthly challenge for current month is initialized
            val curMonth = getCurrentMonthStr()
            val mChallenge = repository.getMonthlyChallengeNow(curMonth)
            if (mChallenge == null) {
                repository.insertMonthlyChallenge(
                    MonthlyChallenge(
                        monthStr = curMonth,
                        targetSentences = 300,
                        completed = false
                    )
                )
            }

            // Check if achievements exist; if not, insert initial achievements catalog
            val achs = repository.allAchievements.first()
            if (achs.isEmpty()) {
                val catalog = listOf(
                    Achievement("first_card", "First Step", "Read your first bilingual sentence card.", "reading", 1),
                    Achievement("story_done", "Story Starter", "Unlock progress by reading at least 5 cards in a story.", "stories", 5),
                    Achievement("streak_3", "Consistency Spark", "Maintain a 3-day reading streak.", "streak", 3),
                    Achievement("streak_7", "Habit Builder", "Maintain a 7-day reading streak.", "streak", 7),
                    Achievement("scholar_100", "Linguistic Scholar", "Read 100 sentences in total.", "reading", 100),
                    Achievement("bilingual_500", "Bilingual Polyglot", "Read 500 sentences in total.", "reading", 500),
                    Achievement("starred_10", "Word Hoarder", "Star/save 10 sentences for review.", "reviewing", 10),
                    Achievement("shield_unlocked", "Shield Bearer", "Earn 3 shields of streak protection.", "streak", 3)
                )
                repository.insertAchievements(catalog)
            }

        }
    }

    fun toggleDayCompletion(dateStr: String) {
        viewModelScope.launch {
            val existingLog = repository.getActivityLog(dateStr)
            if (existingLog != null && existingLog.sentencesRead > 0) {
                repository.insertActivityLog(existingLog.copy(sentencesRead = 0))
            } else {
                if (existingLog != null) {
                    repository.insertActivityLog(existingLog.copy(sentencesRead = 10))
                } else {
                    repository.insertActivityLog(ActivityLog(date = dateStr, sentencesRead = 10, cardsReviewed = 2, minutesSpent = 10))
                }
            }
        }
    }

    fun logSentenceRead(sentenceId: Int) {
        if (readSentencesToday.value.contains(sentenceId)) return
        readSentencesToday.value = readSentencesToday.value + sentenceId

        viewModelScope.launch {
            val todayStr = getCurrentDateStr()
            val currentLog = repository.getActivityLog(todayStr) ?: ActivityLog(date = todayStr)
            val updatedLog = currentLog.copy(sentencesRead = currentLog.sentencesRead + 1)
            repository.insertActivityLog(updatedLog)

            // Streak and XP are computed from real activity only: consecutive
            // reading days ending today, and +10 XP per sentence read.
            val allLogs = repository.allActivityLogs.first()
            val activeDates = allLogs.filter { it.sentencesRead > 0 }.map { it.date }.toSet()
            val currentProg = repository.getUserProgress() ?: UserProgress()
            val currentStreak = StreakCalculator.currentStreak(activeDates, todayStr)
            val longestStreak = maxOf(
                currentProg.longestStreak,
                StreakCalculator.longestStreak(activeDates)
            )
            val newXp = (currentProg.levelXP + 10).coerceIn(0, 10_000_000)
            val updatedProg = currentProg.copy(
                currentStreak = currentStreak,
                longestStreak = longestStreak,
                lastReadDate = todayStr,
                levelXP = newXp,
                levelTitle = getLevelTitleForXP(newXp)
            )
            repository.insertUserProgress(updatedProg)

            // Achievements are checked after every read so they can unlock.
            checkAndUnlockAchievements(updatedProg, updatedLog.sentencesRead)
        }
    }

    fun logCardReviewed() {
        viewModelScope.launch {
            val todayStr = getCurrentDateStr()
            val currentLog = repository.getActivityLog(todayStr) ?: ActivityLog(date = todayStr)
            val updatedLog = currentLog.copy(cardsReviewed = currentLog.cardsReviewed + 1)
            repository.insertActivityLog(updatedLog)
        }
    }

    fun logActiveMinutes(minutes: Int = 1) {
        viewModelScope.launch {
            val todayStr = getCurrentDateStr()
            val currentLog = repository.getActivityLog(todayStr) ?: ActivityLog(date = todayStr)
            val updatedLog = currentLog.copy(minutesSpent = currentLog.minutesSpent + minutes)
            repository.insertActivityLog(updatedLog)
        }
    }

    private suspend fun checkAndUnlockAchievements(prog: UserProgress, sentencesReadToday: Int) {
        val achievements = repository.allAchievements.first()
        val todayStr = getCurrentDateStr()

        val allLogs = repository.allActivityLogs.first()
        val totalSentencesRead = allLogs.sumOf { it.sentencesRead }
        val totalStarredCount = savedSentences.value.size

        for (ach in achievements) {
            if (ach.unlocked) continue

            var shouldUnlock = false
            when (ach.id) {
                "first_card" -> {
                    if (totalSentencesRead >= 1) shouldUnlock = true
                }
                "story_done" -> {
                    if (sentencesReadToday >= 5) shouldUnlock = true
                }
                "streak_3" -> {
                    if (prog.currentStreak >= 3) shouldUnlock = true
                }
                "streak_7" -> {
                    if (prog.currentStreak >= 7) shouldUnlock = true
                }
                "scholar_100" -> {
                    if (totalSentencesRead >= 100) shouldUnlock = true
                }
                "bilingual_500" -> {
                    if (totalSentencesRead >= 500) shouldUnlock = true
                }
                "starred_10" -> {
                    if (totalStarredCount >= 10) shouldUnlock = true
                }
                "shield_unlocked" -> {
                    if (prog.shieldsCount >= 3) shouldUnlock = true
                }
            }

            if (shouldUnlock) {
                repository.updateAchievementStatus(ach.id, true, todayStr)
                _celebrationMessage.emit("Achievement Unlocked! 🏆 ${ach.title}\n${ach.description}")
            }
        }
    }

    fun setGoalDifficulty(difficulty: String) {
        viewModelScope.launch {
            val goal = when (difficulty) {
                "Beginner" -> 5
                "Intermediate" -> 10
                "Advanced" -> 20
                else -> 10
            }
            val currentProg = repository.getUserProgress() ?: UserProgress()
            repository.insertUserProgress(
                currentProg.copy(
                    difficulty = difficulty,
                    currentGoalSentences = goal
                )
            )
            _importResult.emit(ImportResult.Success(0, "Daily goal set to $goal sentences ($difficulty)"))
        }
    }

    // --- Discover (Cloud Story Platform) Support Methods ---
    fun fetchDiscoverData(isRefresh: Boolean = false) {
        viewModelScope.launch {
            if (isRefresh) {
                isDiscoverRefreshing.value = true
                firestoreRepository.clearPaginationCache()
            } else {
                isDiscoverLoading.value = true
            }
            discoverError.value = null
            try {
                // Fetch featured Pick of the Day
                val featuredResult = firestoreRepository.getFeaturedStories(limit = 3)
                _featuredStories.value = featuredResult

                // Fetch trending stories
                val trendingResult = firestoreRepository.getTrendingStories(limit = 5)
                _trendingStories.value = trendingResult

                // Fetch latest dynamic lists based on filters
                val keyword = discoverSearchQuery.value
                val category = selectedDiscoverCategory.value
                val language = selectedDiscoverLanguage.value

                val latestResult = when {
                    keyword.isNotEmpty() -> firestoreRepository.searchStories(keyword, limit = 10L, resetPage = true)
                    category.isNotEmpty() -> firestoreRepository.getStoriesByCategory(category, limit = 10L, resetPage = true)
                    language.isNotEmpty() -> firestoreRepository.getStoriesByLanguage(language, limit = 10L, resetPage = true)
                    else -> firestoreRepository.getLatestStories(limit = 10L, resetPage = true)
                }

                // Filter by difficulty selection
                val filteredResult = if (selectedDiscoverDifficulty.value.isNotEmpty()) {
                    latestResult.filter { it.difficulty.lowercase() == selectedDiscoverDifficulty.value.lowercase() }
                } else {
                    latestResult
                }

                _latestStories.value = filteredResult
                hasMoreLatestStories.value = latestResult.size >= 10
            } catch (e: Exception) {
                discoverError.value = e.localizedMessage ?: "Unknown discovery error"
            } finally {
                isDiscoverLoading.value = false
                isDiscoverRefreshing.value = false
            }
        }
    }

    fun loadMoreLatestStories() {
        if (!hasMoreLatestStories.value || isDiscoverLoading.value || isDiscoverRefreshing.value) return
        viewModelScope.launch {
            try {
                val keyword = discoverSearchQuery.value
                val category = selectedDiscoverCategory.value
                val language = selectedDiscoverLanguage.value

                val nextPageResult = when {
                    keyword.isNotEmpty() -> firestoreRepository.searchStories(keyword, limit = 10L, resetPage = false)
                    category.isNotEmpty() -> firestoreRepository.getStoriesByCategory(category, limit = 10L, resetPage = false)
                    language.isNotEmpty() -> firestoreRepository.getStoriesByLanguage(language, limit = 10L, resetPage = false)
                    else -> firestoreRepository.getLatestStories(limit = 10L, resetPage = false)
                }

                val filtered = if (selectedDiscoverDifficulty.value.isNotEmpty()) {
                    nextPageResult.filter { it.difficulty.lowercase() == selectedDiscoverDifficulty.value.lowercase() }
                } else {
                    nextPageResult
                }

                if (filtered.isNotEmpty()) {
                    _latestStories.value = _latestStories.value + filtered
                }
                hasMoreLatestStories.value = nextPageResult.size >= 10
            } catch (e: Exception) {
                // Silent paging exception handle
            }
        }
    }

    fun selectStoryCategory(category: String) {
        val current = selectedDiscoverCategory.value
        selectedDiscoverCategory.value = if (current == category) "" else category
        selectedDiscoverLanguage.value = "" // Mutual exclusive filters
        fetchDiscoverData()
    }

    fun selectStoryLanguage(language: String) {
        val current = selectedDiscoverLanguage.value
        selectedDiscoverLanguage.value = if (current == language) "" else language
        selectedDiscoverCategory.value = "" // Mutual exclusive filters
        fetchDiscoverData()
    }

    fun selectStoryDifficulty(difficulty: String) {
        val current = selectedDiscoverDifficulty.value
        selectedDiscoverDifficulty.value = if (current == difficulty) "" else difficulty
        fetchDiscoverData()
    }

    fun clearDiscoverFilters() {
        selectedDiscoverCategory.value = ""
        selectedDiscoverLanguage.value = ""
        selectedDiscoverDifficulty.value = ""
        discoverSearchQuery.value = ""
        fetchDiscoverData()
    }

    fun loadStoryFromFirestoreIntoReader(firestoreStory: FirestoreStory, onNavigateToReader: () -> Unit) {
        viewModelScope.launch {
            // 1. Locate or create a local category named "Cloud Downloads"
            val localGroups = repository.allGroups.first()
            var cloudGroup = localGroups.find { it.name == "Cloud Explorer" }
            val groupId = if (cloudGroup == null) {
                val newGroupId = repository.insertGroup(StoryGroup(name = "Cloud Explorer"))
                newGroupId.toInt()
            } else {
                cloudGroup.id
            }

            // 2. Check if a Story with this title already exists in this group to avoid absolute duplicates
            val groupStories = repository.allStories.first().filter { it.groupId == groupId }
            val existingStory = groupStories.find { it.title == firestoreStory.title }
            
            val sourceLang = firestoreStory.language.ifEmpty { existingStory?.language ?: "Spanish" }
            val transLang = if (sourceLang.equals("English", ignoreCase = true)) "Spanish" else "English"
            val selectedStory = if (existingStory == null) {
                // Insert a new local Story
                val newStory = Story(
                    groupId = groupId,
                    title = firestoreStory.title,
                    language = sourceLang,
                    translationLanguage = transLang
                )
                val newId = repository.insertStory(newStory).toInt()

                // Parse and insert aligned bilingual sentences
                val parsedSentences = parseBilingualLines(firestoreStory.content, newId)
                if (parsedSentences.isNotEmpty()) {
                    repository.insertAll(parsedSentences)
                }
                newStory.copy(id = newId)
            } else {
                val updatedStory = existingStory.copy(
                    language = sourceLang,
                    translationLanguage = transLang
                )
                if (updatedStory != existingStory) {
                    repository.updateStory(updatedStory)
                }
                // Refresh existing story sentences with current firestoreStory content
                repository.deleteSentencesForStory(existingStory.id)
                val parsedSentences = parseBilingualLines(firestoreStory.content, existingStory.id)
                if (parsedSentences.isNotEmpty()) {
                    repository.insertAll(parsedSentences)
                }
                updatedStory
            }

            // 3. Select this story so the Reader screen opens it immediately
            selectStory(selectedStory)

            // 4. Trigger navigation callback to reader screen!
            onNavigateToReader()
        }
    }

    sealed class ImportResult {
        data class Success(val count: Int, val message: String) : ImportResult()
        data class Error(val message: String) : ImportResult()
    }

    private var textToSpeechInstance: android.speech.tts.TextToSpeech? = null
    private var isTtsReady = false

    fun speakText(text: String) {
        if (textToSpeechInstance == null) {
            textToSpeechInstance = android.speech.tts.TextToSpeech(getApplication()) { status ->
                if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                    isTtsReady = true
                    performSpeak(text)
                }
            }
        } else {
            performSpeak(text)
        }
    }

    private fun performSpeak(text: String) {
        val tts = textToSpeechInstance ?: return
        if (!isTtsReady) return
        try {
            // Target Language detection based on character analysis
            val selectedLocale = when {
                text.any { it in '\u0600'..'\u06FF' } -> java.util.Locale("ar") // Arabic
                text.any { it in '\u0400'..'\u04FF' } -> java.util.Locale("ru") // Cyrillic
                text.any { it in '\u3040'..'\u30FF' || it in '\u4E00'..'\u9FFF' } -> java.util.Locale.JAPANESE
                text.any { it in '\u00C0'..'\u00FF' && (text.contains("ñ") || text.contains("¿") || text.contains("í") || text.contains("á") || text.contains("é") || text.contains("ó") || text.contains("ú")) } -> java.util.Locale("es") // Spanish
                else -> {
                    // Try targeting user preferences
                    val p = userProgress.value
                    if (p != null) {
                        when (p.targetLanguage.lowercase(java.util.Locale.getDefault())) {
                            "spanish", "es" -> java.util.Locale("es")
                            "russian", "ru" -> java.util.Locale("ru")
                            "german", "de" -> java.util.Locale("de")
                            "french", "fr" -> java.util.Locale("fr")
                            "italian", "it" -> java.util.Locale("it")
                            "japanese", "ja" -> java.util.Locale("ja")
                            "chinese", "zh" -> java.util.Locale("zh")
                            else -> java.util.Locale("es")
                        }
                    } else {
                        java.util.Locale("es")
                    }
                }
            }
            tts.language = selectedLocale
            tts.setPitch(speechPitch.value)
            tts.setSpeechRate(speechRate.value)
            tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "sentence_id_active")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onCleared() {
        super.onCleared()
        textToSpeechInstance?.stop()
        textToSpeechInstance?.shutdown()
    }
}
