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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    // --- Explore feed preferences (X-style single column) ---
    // Photos are off by default: nothing is requested from the network, which
    // matters on mobile data. Flipping the default is this one line.
    val feedImagesEnabled = MutableStateFlow(sharedPrefs.getBoolean("key_feed_images_enabled", false))
    val translateArticleTitles = MutableStateFlow(sharedPrefs.getBoolean("key_translate_titles", false))
    val likedArticleIds = MutableStateFlow(
        sharedPrefs.getStringSet("key_liked_articles", emptySet())?.toSet() ?: emptySet()
    )
    val savedArticleIds = MutableStateFlow(
        sharedPrefs.getStringSet("key_saved_articles", emptySet())?.toSet() ?: emptySet()
    )
    val feedTitleTranslations = MutableStateFlow<Map<String, String>>(emptyMap())

    fun setFeedImagesEnabled(enabled: Boolean) {
        feedImagesEnabled.value = enabled
        sharedPrefs.edit().putBoolean("key_feed_images_enabled", enabled).apply()
    }

    fun setTranslateArticleTitles(enabled: Boolean) {
        translateArticleTitles.value = enabled
        sharedPrefs.edit().putBoolean("key_translate_titles", enabled).apply()
        if (enabled) translateFeedTitles()
    }

    /** Like is a ranking signal only: it keeps the id, it does not store the article. */
    fun toggleArticleLike(articleId: String) {
        val current = likedArticleIds.value
        val next = if (current.contains(articleId)) current - articleId else current + articleId
        likedArticleIds.value = next
        sharedPrefs.edit().putStringSet("key_liked_articles", next).apply()
    }

    /** Save keeps a pointer to the article (its id), not its text. */
    fun toggleArticleSaved(articleId: String) {
        val current = savedArticleIds.value
        val next = if (current.contains(articleId)) current - articleId else current + articleId
        savedArticleIds.value = next
        sharedPrefs.edit().putStringSet("key_saved_articles", next).apply()
    }

    private var titleTranslationJob: Job? = null

    /** Translates feed titles once each, into the user's native language. */
    fun translateFeedTitles() {
        if (titleTranslationJob?.isActive == true) return
        titleTranslationJob = viewModelScope.launch {
            val isoSource = profileTargetIso()
            val isoTarget = profileNativeIso()
            if (isoSource == isoTarget) return@launch
            val pending = feedArticles.value.filter {
                it.title.isNotBlank() && !feedTitleTranslations.value.containsKey(it.id)
            }
            for (article in pending) {
                if (!translateArticleTitles.value) break
                try {
                    val pairs = com.example.api.WikipediaAndTranslationService
                        .translateText(isoSource, article.title, isoTarget)
                    val translated = pairs.firstOrNull()?.translated
                    if (!translated.isNullOrBlank()) {
                        feedTitleTranslations.value =
                            feedTitleTranslations.value + (article.id to translated)
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    // Keep the original title when a title cannot be translated.
                }
            }
        }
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

    /**
     * Real Google sign-in via Credential Manager (AuthRepository ->
     * FirebaseManager.signInWithGoogle). Never a simulated account: on a
     * device with no Google account the flow fails with
     * "No Google account found on this device."
     */
    fun signInWithGoogle(activityContext: android.content.Context, onFinished: (Result<com.example.data.model.UserModel>) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.signInWithGoogle(activityContext)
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
            android.util.Log.d(
                "FeedDebug",
                "updateLearningPreferences saved target=$targetLang -> profile=" +
                    "${currentUserFlow.value?.targetLanguage} native=${currentUserFlow.value?.nativeLanguage}"
            )

            // Keep the local Room progress in sync, mirroring completeOnboarding
            val existingProgress = repository.getUserProgress() ?: UserProgress()
            val newProgress = existingProgress.copy(
                nativeLanguage = nativeLang,
                targetLanguage = targetLang
            )
            repository.insertUserProgress(newProgress)
        }
    }

    /** Save interests from the feed's "Pick your interests" prompt, then
     * reload the feed once the profile has the new interests. Sequential
     * in one coroutine, so the refresh cannot read the stale (empty)
     * interests before the repository update lands. */
    fun saveInterestsAndRefreshFeed(nativeLang: String, targetLang: String, newInterests: List<String>) {
        viewModelScope.launch {
            authRepository.updateLearningPreferences(nativeLang, targetLang, newInterests)

            // Keep the local Room progress in sync, mirroring completeOnboarding
            val existingProgress = repository.getUserProgress() ?: UserProgress()
            val newProgress = existingProgress.copy(
                nativeLanguage = nativeLang,
                targetLanguage = targetLang
            )
            repository.insertUserProgress(newProgress)
            // Pass the list that was just saved: the interests StateFlow is
            // filled by a collector, so reading it here can still see the old
            // (usually empty) value and build the feed from trending instead.
            refreshFeed(newInterests)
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
    // True while wikiMessage is about a search ("Searching Wikipedia...",
    // "No Wikipedia results found."). Import and reader messages are not
    // search messages, so they keep showing when the search box is empty.
    val wikiMessageFromSearch = MutableStateFlow(false)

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
    private var feedSourceIndex = 0
    private var feedSources: List<String> = emptyList()
    private var feedLoadedTopic: String? = null
    private var feedLoadedLang: String? = null

    /** API offset per feed source, so load-more pages forward instead of
     * re-fetching the same first page. Keyed by the source string
     * (interest label, "__trending__", "gv:<topic>", "ws:<topic>").
     * Wikipedia search = gsroffset, Wikisource = sroffset, Global Voices
     * = WordPress page number. Cleared on topic change and refresh. */
    private val feedOffsets = mutableMapOf<String, Int>()

    private fun feedOffset(key: String): Int = feedOffsets[key] ?: 0
    private fun advanceFeedOffset(key: String, by: Int) {
        feedOffsets[key] = feedOffset(key) + by
    }

    // --- Offline deck (Stage 1) ---
    // Cached articles are shown the moment Explore opens, so the feed never
    // starts on skeletons and a running download is never mistaken for an
    // empty feed. The network batch lands behind the deck and is appended.
    val deckReadyCount = MutableStateFlow(0)

    private val deckSeenPrefs by lazy {
        getApplication<Application>()
            .getSharedPreferences("deck_seen_v1", android.content.Context.MODE_PRIVATE)
    }

    private fun deckSeen(): Set<String> =
        deckSeenPrefs.getStringSet("seen", emptySet())?.toSet() ?: emptySet()

    private fun markDeckSeen(keys: Collection<String>) {
        if (keys.isEmpty()) return
        val next = deckSeen().toMutableSet()
        next.addAll(keys)
        // Bounded, so the set cannot grow without limit on a long-lived install.
        val trimmed = if (next.size > 2000) next.toList().takeLast(2000).toSet() else next
        deckSeenPrefs.edit().putStringSet("seen", trimmed).apply()
    }

    /** Identity of a cached article: the same title under two target
     *  languages is two different decks, so the target language is part of it.
     *  It is both the card id and the dedupe/seen key. */
    private fun deckKey(targetLang: String, lang: String, title: String): String =
        targetLang.lowercase() + ":" + lang.lowercase() + ":" + title.lowercase()

    /** Cached articles for [lang] as feed cards: unread ones first, shuffled,
     *  so Explore opens on a different order each time. Room's
     *  offline_deck_state is the one table that says what is still unread, the
     *  same table the refill worker counts, so a card the reader has opened
     *  leaves the deck and the stock the worker sees drops with it. The index
     *  read, the file checks and the state read happen on the IO dispatcher,
     *  never on the main thread. */
    private suspend fun localDeck(lang: String, targetLang: String): List<com.example.model.FeedArticle> =
        withContext(Dispatchers.IO) {
            val context = getApplication<Application>()
            val cached = try {
                com.example.api.WikipediaCacheManager.getCachedArticlesIndex(context)
            } catch (e: Exception) {
                Log.e("ReaderViewModel", "offline deck index failed", e)
                return@withContext emptyList()
            }
            // Only rows whose article file is really there can be read
            // offline; anything else would be an empty card.
            val readable = cached.filter {
                com.example.api.WikipediaCacheManager
                    .articleFile(context, it.lang, it.targetLang, it.title).exists()
            }
            // A guest profile carries no language pair, so both ends resolve to
            // the same code and the filter below would drop every card. The
            // cache itself says which pair this device actually holds, so the
            // deck uses that instead of coming back empty.
            val pairLang: String
            val pairTarget: String
            if (lang.equals(targetLang, ignoreCase = true)) {
                val dominant = readable
                    .groupingBy {
                        com.example.util.LanguageUtils.toIsoCode(it.lang) to
                            com.example.util.LanguageUtils.toIsoCode(it.targetLang)
                    }
                    .eachCount()
                    .maxByOrNull { it.value }?.key
                pairLang = dominant?.first ?: lang
                pairTarget = dominant?.second ?: targetLang
            } else {
                pairLang = lang
                pairTarget = targetLang
            }
            val forLang = readable.filter {
                com.example.util.LanguageUtils.toIsoCode(it.lang).equals(pairLang, ignoreCase = true) &&
                    com.example.util.LanguageUtils.toIsoCode(it.targetLang)
                        .equals(pairTarget, ignoreCase = true)
            }
            if (forLang.isEmpty()) {
                deckReadyCount.value = 0
                Log.d(
                    "DeckDebug",
                    "deck lang=$lang target=$targetLang pair=$pairLang->$pairTarget " +
                        "cached=${cached.size} readable=${readable.size} matched=0"
                )
                return@withContext emptyList()
            }
            // The shared unread table. Rows are written by the refill worker as
            // it caches and by the reader as it opens an article. A cached
            // article with no row yet is stock that predates the table, so it
            // is seeded here rather than hidden from the deck.
            val state = try {
                val dao = LocalDatabase.getDatabase(context).sentenceDao()
                val rows = dao.getOfflineDeckState().associateBy { it.key }
                forLang.forEach { info ->
                    val key = com.example.offline.OfflinePrefetchWorker.keyOf(
                        com.example.util.LanguageUtils.toIsoCode(info.lang),
                        com.example.util.LanguageUtils.toIsoCode(info.targetLang),
                        info.title
                    )
                    if (key !in rows) {
                        dao.upsertOfflineDeckState(
                            com.example.model.OfflineDeckState(
                                key = key,
                                unread = true,
                                lastUsedAt = 0L
                            )
                        )
                    }
                }
                rows
            } catch (e: Exception) {
                Log.w("ReaderViewModel", "offline deck state read failed", e)
                emptyMap()
            }
            val unread = forLang.filter { info ->
                val key = com.example.offline.OfflinePrefetchWorker.keyOf(
                    com.example.util.LanguageUtils.toIsoCode(info.lang),
                    com.example.util.LanguageUtils.toIsoCode(info.targetLang),
                    info.title
                )
                state[key]?.unread ?: true
            }
            // The badge counts unread stock, not the cards this batch shows.
            deckReadyCount.value = unread.size
            Log.d(
                "DeckDebug",
                "deck lang=$lang target=$targetLang pair=$pairLang->$pairTarget " +
                    "cached=${cached.size} matched=${forLang.size} " +
                    "unread=${unread.size} rows=${state.size}"
            )
            // Unread first, never-seen cards shuffled ahead of the ones already
            // shown, so opening Explore twice does not give the same order.
            // With everything read the deck falls back to the least recently
            // used articles, so Explore is never empty offline.
            val pool = if (unread.isNotEmpty()) {
                val (fresh, rest) = unread.partition {
                    deckKey(targetLang, it.lang, it.title) !in deckSeen()
                }
                fresh.shuffled() + rest.shuffled()
            } else {
                forLang.sortedBy { info ->
                    state[com.example.offline.OfflinePrefetchWorker.keyOf(
                        com.example.util.LanguageUtils.toIsoCode(info.lang),
                        com.example.util.LanguageUtils.toIsoCode(info.targetLang),
                        info.title
                    )]?.lastUsedAt ?: 0L
                }
            }
            pool.take(20).map { info ->
                com.example.model.FeedArticle(
                    id = "cache:" + deckKey(targetLang, info.lang, info.title),
                    title = info.title,
                    excerpt = info.excerpt,
                    source = com.example.model.FeedSource.WIKIPEDIA,
                    sourceLabel = "Offline",
                    language = pairLang,
                    imageUrl = info.imageUrl
                )
            }
        }

    /**
     * Records that an article has been opened in the reader.
     *
     * offline_deck_state is the one place that says what is still unread, so
     * the refill worker and the Explore deck cannot disagree: the card leaves
     * the deck, the unread stock drops by one, and a refill starts once the
     * stock is below the trigger.
     */
    fun markArticleUsed(lang: String, targetLang: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val isoSource = com.example.util.LanguageUtils.toIsoCode(lang)
                    val isoTarget = com.example.util.LanguageUtils.toIsoCode(targetLang)
                    val key = com.example.offline.OfflinePrefetchWorker
                        .keyOf(isoSource, isoTarget, title)
                    LocalDatabase.getDatabase(getApplication()).sentenceDao()
                        .upsertOfflineDeckState(
                            com.example.model.OfflineDeckState(
                                key = key,
                                unread = false,
                                lastUsedAt = System.currentTimeMillis()
                            )
                        )
                    Log.d("DeckDebug", "used $key")
                }
                // The card leaves the Explore list with it, so what is on
                // screen and what the table says cannot drift apart.
                val cardId = "cache:" + deckKey(targetLang, lang, title)
                feedArticles.value = feedArticles.value.filterNot { it.id == cardId }
                markDeckSeen(listOf(deckKey(targetLang, lang, title)))
                refreshDeckStock()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w("ReaderViewModel", "could not mark the article used", e)
            }
        }
    }

    /** Recomputes the unread stock after the reader consumed a card. */
    fun refreshDeckStock() {
        viewModelScope.launch {
            localDeck(resolveFeedLanguage(), profileNativeIso())
        }
    }

    /**
     * Rebuilds only the cached cards in place.
     *
     * Explore is re-opened often, and a deck that came back in the same order
     * every time is a list, not a deck. The network cards already on screen
     * stay where they are; only the "cache:" cards are replaced.
     */
    fun reshuffleDeck() {
        viewModelScope.launch {
            val lang = resolveFeedLanguage()
            val targetLang = profileNativeIso()
            val deck = localDeck(lang, targetLang)
            if (deck.isEmpty()) return@launch
            val network = feedArticles.value.filterNot { it.id.startsWith("cache:") }
            feedArticles.value = deck + network
            markDeckSeen(deck.map { deckKey(targetLang, it.language, it.title) })
        }
    }

    /** Deck first, network behind it: what is on screen stays, and only
     *  articles not already shown are added. A cached card and its network
     *  twin carry different ids, so the same title in the same language
     *  counts as a duplicate too. */
    private fun mergeFeed(
        batch: List<com.example.model.FeedArticle>,
        targetLang: String
    ): List<com.example.model.FeedArticle> {
        val current = feedArticles.value
        if (current.isEmpty()) return batch
        val ids = current.mapTo(mutableSetOf()) { it.id }
        val titles = current.mapTo(mutableSetOf()) { deckKey(targetLang, it.language, it.title) }
        val added = batch.filter {
            it.id !in ids && deckKey(targetLang, it.language, it.title) !in titles
        }
        return current + added
    }

    /** Article (source) language from the profile: the language the user is learning. */
    fun profileTargetIso(): String =
        com.example.util.LanguageUtils.toIsoCode(currentUserFlow.value?.targetLanguage).ifBlank { "es" }

    /** Translation target from the profile: the native language. */
    fun profileNativeIso(): String =
        com.example.util.LanguageUtils.toIsoCode(currentUserFlow.value?.nativeLanguage).ifBlank { "en" }

    private fun resolveFeedLanguage(): String = profileTargetIso()

    /** A feed card must have an excerpt. Wikipedia excerpts are enforced
     * in the service (extracts); Global Voices / Wikisource excerpts come
     * from their own APIs and are checked here. Disambiguation is filtered
     * by the pageprops flag in the service, not by word. */
    private fun hasExcerpt(a: com.example.model.FeedArticle): Boolean =
        a.excerpt.isNotBlank()

    /** Search query for an interest label (or topic) in the feed language:
     * the English label translated (InterestQueries), e.g. "Science" ->
     * "Наука" for a Russian profile. Falls back to the label itself. */
    private fun queryFor(label: String, lang: String): String =
        com.example.util.InterestQueries.queryFor(label, lang)

    private fun rebuildFeedSources(
        topic: String,
        shuffle: Boolean = false,
        interestsOverride: List<String>? = null
    ) {
        val sources = if (topic == "All") {
            (interestsOverride ?: interests.value) + "__trending__"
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

    private suspend fun fetchFeedInitialBatch(
        lang: String,
        topic: String,
        interestsOverride: List<String>? = null
    ): List<com.example.model.FeedArticle> {
        val wiki: List<com.example.model.FeedArticle>
        val gv: List<com.example.model.FeedArticle>
        val ws: List<com.example.model.FeedArticle>
        if (topic == "All") {
            val wikiResults = mutableListOf<com.example.model.WikipediaSearchSuggestion>()
            try {
                val trending = com.example.api.WikipediaReaderService.getTrendingWikipediaArticles(lang)
                wikiResults += trending
                feedOffsets["__trending__"] = trending.size
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // One failing source must not break the feed.
            }
            val interestsList = interestsOverride ?: interests.value
            if (interestsList.isEmpty()) {
                try {
                    // No interests: a second trending page (offset forward,
                    // so it returns different articles, not the same first 8).
                    val trending = com.example.api.WikipediaReaderService.getTrendingWikipediaArticles(lang, offset = feedOffset("__trending__"))
                    wikiResults += trending
                    feedOffsets["__trending__"] = feedOffset("__trending__") + trending.size
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    // One failing source must not break the feed.
                }
            } else {
                try {
                    val first = com.example.api.WikipediaReaderService.searchWikipedia(lang, queryFor(interestsList[0], lang))
                    wikiResults += first
                    feedOffsets[interestsList[0]] = first.size
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    // One failing source must not break the feed.
                }
                if (interestsList.size > 1) {
                    try {
                        val second = com.example.api.WikipediaReaderService.searchWikipedia(lang, queryFor(interestsList[1], lang))
                        wikiResults += second
                        feedOffsets[interestsList[1]] = second.size
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        // One failing source must not break the feed.
                    }
                }
            }
            wiki = wikiResults.map { toFeedArticle(it, lang) }
            gv = try {
                com.example.api.FeedSourcesService.fetchGlobalVoicesArticles(lang, null)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
            // Global Voices page 1 was just fetched; the next load-more uses page 2.
            feedOffsets["gv:All"] = 2
            ws = try {
                com.example.api.FeedSourcesService.fetchWikisourceArticles(lang, queryFor(interests.value.firstOrNull() ?: "History", lang))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
            feedOffsets["ws:All"] = ws.size
        } else {
            wiki = try {
                com.example.api.WikipediaReaderService.searchWikipedia(lang, queryFor(topic, lang)).take(12).map { toFeedArticle(it, lang) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
            feedOffsets[topic] = wiki.size
            gv = try {
                com.example.api.FeedSourcesService.fetchGlobalVoicesArticles(lang, queryFor(topic, lang))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
            feedOffsets["gv:$topic"] = 2
            ws = try {
                com.example.api.FeedSourcesService.fetchWikisourceArticles(lang, queryFor(topic, lang))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
            feedOffsets["ws:$topic"] = ws.size
        }
        // Interleave round-robin across the three sources: one from each
        // list in turn until all lists are exhausted or 12 items collected.
        // Only cards with an excerpt are shown.
        val sources = listOf(wiki.shuffled(), gv.shuffled(), ws.shuffled())
        val maxSize = sources.maxOfOrNull { it.size } ?: 0
        val batch = mutableListOf<com.example.model.FeedArticle>()
        val batchIds = mutableSetOf<String>()
        var index = 0
        while (index < maxSize && batch.size < 12) {
            for (list in sources) {
                if (batch.size >= 12) break
                if (index >= list.size) continue
                val article = list[index]
                if (article.id in feedSeenIds || article.id in batchIds) continue
                if (!hasExcerpt(article)) continue
                batch.add(article)
                batchIds.add(article.id)
            }
            index++
        }
        // Only mark the articles actually shown as seen, so the rest stay
        // available for a later load-more pass over the same source.
        batch.forEach { feedSeenIds.add(it.id) }
        // What this batch was built from. Logged so a screenshot run can show
        // the topics a save actually produced, instead of guessing.
        android.util.Log.d(
            "FeedDebug",
            "feed lang=$lang topic=$topic interests=" +
                (interestsOverride ?: interests.value).joinToString(",") +
                " -> " + batch.size + " articles"
        )
        return batch
    }

    fun loadFeed() {
        val lang = resolveFeedLanguage()
        feedLanguage.value = lang
        val topic = feedSelectedTopic.value
        if (topic == feedLoadedTopic && lang == feedLoadedLang && feedArticles.value.isNotEmpty()) {
            // Explore is being re-opened with the feed already loaded: rebuild
            // the cached cards so the order is not the same list the last open
            // showed. The network cards keep their place.
            reshuffleDeck()
            return
        }
        // A language change REPLACES the feed. mergeFeed appends the new batch
        // to whatever is already on screen, so without this the previous
        // language stays on top of the list and the switch only looks like it
        // worked after a relaunch starts from an empty list.
        if (feedLoadedLang != null && lang != feedLoadedLang) {
            feedArticles.value = emptyList()
            feedSeenIds.clear()
            feedOffsets.clear()
            feedLoadedLang = null
            feedLoadedTopic = null
            rebuildFeedSources(topic)
        }
        feedError.value = null
        val targetLang = profileNativeIso()
        // Show what is already on the device first: no skeletons, no waiting.
        // The index read runs on the IO dispatcher; the network batch is
        // appended behind the deck when it lands.
        feedIsLoading.value = feedArticles.value.isEmpty()
        viewModelScope.launch {
            val deck = if (topic == "All") localDeck(lang, targetLang) else emptyList()
            if (deck.isNotEmpty() && feedArticles.value.isEmpty()) {
                feedArticles.value = deck
                feedIsLoading.value = false
                markDeckSeen(deck.map { deckKey(targetLang, it.language, it.title) })
            }
        }
        viewModelScope.launch {
            try {
                val batch = fetchFeedInitialBatch(lang, topic)
                feedArticles.value = mergeFeed(batch, targetLang)
                feedHasMore.value = true
                feedLoadedTopic = topic
                feedLoadedLang = lang
                // Seen tracks the deck only: a card counts as seen when it is
                // shown as a deck card, not when a network refresh lands.
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // A failed refresh keeps the deck on screen; the error only
                // shows when there is nothing at all to read.
                if (feedArticles.value.isEmpty()) {
                    feedError.value = "Failed to load feed. Pull to refresh or try again."
                }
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
        feedOffsets.clear()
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
                // Wikipedia: page forward per source with its offset, so each
                // scroll loads NEW articles instead of re-fetching the first
                // page. Walk the rotation until a source yields fresh
                // articles, or a full cycle yields nothing — only then is
                // the Wikipedia side exhausted.
                var wikiFresh: List<com.example.model.FeedArticle> = emptyList()
                // True when a source failed on this attempt rather than
                // answering with nothing: a failed attempt must not be read as
                // the end of the feed.
                var anySourceFailed = false
                var tried = 0
                while (tried < feedSources.size) {
                    val source = feedSources[feedSourceIndex % feedSources.size]
                    feedSourceIndex++
                    tried++
                    val offset = feedOffset(source)
                    val results = try {
                        if (source == "__trending__") {
                            com.example.api.WikipediaReaderService.getTrendingWikipediaArticles(lang, offset = offset)
                        } else {
                            com.example.api.WikipediaReaderService.searchWikipedia(lang, queryFor(source, lang), offset = offset)
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        anySourceFailed = true
                        emptyList()
                    }
                    advanceFeedOffset(source, results.size)
                    val fresh = results.map { toFeedArticle(it, lang) }
                        .filter { it.id !in feedSeenIds && hasExcerpt(it) }
                    if (fresh.isNotEmpty()) {
                        wikiFresh = fresh
                        break
                    }
                }
                // Global Voices and Wikisource, in addition to the Wikipedia
                // rotation above — each wrapped so one failing source never
                // breaks the feed. Both page forward with their offset.
                val gvKey = "gv:$topic"
                val gvPage = feedOffset(gvKey).let { if (it < 2) 2 else it }
                val gv = try {
                    com.example.api.FeedSourcesService.fetchGlobalVoicesArticles(
                        lang, if (topic == "All") null else queryFor(topic, lang), page = gvPage
                    )
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    anySourceFailed = true
                    emptyList()
                }
                feedOffsets[gvKey] = gvPage + 1
                val wsKey = "ws:$topic"
                val wsOffset = feedOffset(wsKey)
                val wsQuery = if (topic == "All") queryFor(interests.value.firstOrNull() ?: "History", lang) else queryFor(topic, lang)
                val ws = try {
                    com.example.api.FeedSourcesService.fetchWikisourceArticles(lang, wsQuery, offset = wsOffset)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    anySourceFailed = true
                    emptyList()
                }
                advanceFeedOffset(wsKey, ws.size)
                val gvFresh = gv.filter { it.id !in feedSeenIds && hasExcerpt(it) }
                val wsFresh = ws.filter { it.id !in feedSeenIds && hasExcerpt(it) }
                // Interleave round-robin across the three sources.
                val sources = listOf(wikiFresh.shuffled(), gvFresh.shuffled(), wsFresh.shuffled())
                val maxSize = sources.maxOfOrNull { it.size } ?: 0
                val batch = mutableListOf<com.example.model.FeedArticle>()
                val batchIds = mutableSetOf<String>()
                var index = 0
                while (index < maxSize) {
                    for (list in sources) {
                        if (index >= list.size) continue
                        val article = list[index]
                        if (article.id in feedSeenIds || article.id in batchIds) continue
                        if (!hasExcerpt(article)) continue
                        batch.add(article)
                        batchIds.add(article.id)
                    }
                    index++
                }
                if (batch.isEmpty()) {
                    // Empty is either the real end of the feed or every source
                    // failing this attempt. Ending the feed on a transient
                    // failure hides the rest of it for the whole session, so
                    // only stop paging when the sources actually answered.
                    if (!anySourceFailed) feedHasMore.value = false
                } else {
                    batch.forEach { feedSeenIds.add(it.id) }
                    feedArticles.value = feedArticles.value + batch
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Pagination failure keeps the existing feed; no error surfaced.
            } finally {
                feedIsLoadingMore.value = false
            }
        }
    }

    /**
     * Rebuild the feed from scratch. [interestsOverride] lets a caller pass the
     * interests it just saved instead of waiting for the profile flow to catch up.
     *
     * The articles already on screen stay there until the new batch lands: the
     * feed used to be cleared first, so every refresh (and every interests save)
     * flashed "No articles yet" for as long as the network took.
     */
    fun refreshFeed(interestsOverride: List<String>? = null) {
        val lang = resolveFeedLanguage()
        feedLanguage.value = lang
        val topic = feedSelectedTopic.value
        val previous = feedArticles.value
        val targetLang = profileNativeIso()
        feedIsRefreshing.value = true
        feedError.value = null
        if (previous.isEmpty()) feedIsLoading.value = true
        feedSeenIds.clear()
        feedOffsets.clear()
        feedLoadedTopic = null
        feedLoadedLang = null
        rebuildFeedSources(topic, shuffle = true, interestsOverride = interestsOverride)
        viewModelScope.launch {
            try {
                val batch = fetchFeedInitialBatch(lang, topic, interestsOverride)
                // Only replace what is on screen when there is something to
                // replace it with: a topic that returns nothing must not wipe
                // the other topics' articles. What does land is merged with the
                // cached deck so a refresh cannot drop the offline cards.
                if (batch.isNotEmpty()) feedArticles.value = mergeFeed(batch, targetLang)
                feedHasMore.value = true
                feedLoadedTopic = topic
                feedLoadedLang = lang
                // Seen tracks the deck only: a card counts as seen when it is
                // shown as a deck card, not when a network refresh lands.
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // A refresh on a bad connection must not wipe the deck. Fall
                // back to what is cached, and report the error only when there
                // is nothing at all to read.
                if (feedArticles.value.isEmpty()) {
                    val deck = if (topic == "All") localDeck(lang, targetLang) else emptyList()
                    if (deck.isNotEmpty()) {
                        feedArticles.value = deck
                        markDeckSeen(deck.map { deckKey(targetLang, it.language, it.title) })
                    } else {
                        feedError.value = "Failed to load feed. Pull to refresh or try again."
                    }
                }
            } finally {
                feedIsRefreshing.value = false
                feedIsLoading.value = false
            }
        }
    }

    // --- Automatic/Trending Wikipedia Articles (Home Screen) ---
    val automaticWikipediaArticles = MutableStateFlow<List<com.example.model.WikipediaSearchSuggestion>>(emptyList())
    val isAutomaticWikiLoading = MutableStateFlow(false)

    // Each search bumps this. A response that lands after a newer search has
    // started is dropped, so a slow empty answer can no longer leave "No
    // Wikipedia results found." on screen above the results of the search that
    // followed it.
    private var wikiSearchSeq = 0

    fun searchWikipedia() {
        viewModelScope.launch {
            val q = wikiSearchQuery.value.trim()
            if (q.isEmpty()) {
                wikiArticles.value = emptyList()
                wikiSearchSuggestions.value = emptyList()
                // No search is running, so a search message must not stay on
                // screen: it described a search that no longer exists.
                wikiMessageFromSearch.value = true
                wikiMessage.value = null
                return@launch
            }
            val seq = ++wikiSearchSeq
            isWikiLoading.value = true
            wikiMessageFromSearch.value = true
            wikiMessage.value = null
            try {
                // Fetch Suggestions containing Rich images and summaries
                val richSuggestions = com.example.api.WikipediaReaderService.searchWikipedia(
                    lang = profileTargetIso(),
                    query = q
                )
                if (seq != wikiSearchSeq) return@launch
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

                // Results on screen make any earlier "no results" or failure
                // message stale, so clear it rather than leaving a red banner
                // above the very results it says do not exist. An empty result
                // set is not a message: the screen draws its own empty state
                // with the query and a way back, so a failure message and an
                // empty list can never be confused.
                wikiMessage.value = null
            } catch (e: java.io.IOException) {
                if (seq == wikiSearchSeq) {
                    wikiMessage.value = "Wikipedia did not answer in time. Check your connection and try again."
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (seq == wikiSearchSeq) {
                    wikiMessage.value = "Failed to search Wikipedia: ${e.message}"
                }
            } finally {
                if (seq == wikiSearchSeq) isWikiLoading.value = false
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
                    // Opening an article consumes it: the deck card goes away
                    // and the refill worker's unread stock drops by one.
                    markArticleUsed(isoSource, isoTarget, title)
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
                // Same as the cached path: the article is open, so it is no
                // longer unread stock.
                markArticleUsed(isoSource, isoTarget, title)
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
                    // The card that opened this article carries the image, and
                    // the deck shows it from the cache, so it is stored too.
                    val cardImage = feedArticles.value
                        .firstOrNull {
                            it.source == com.example.model.FeedSource.WIKIPEDIA &&
                                it.title.equals(fullyTranslated.title, ignoreCase = true)
                        }
                        ?.imageUrl
                    com.example.api.WikipediaCacheManager
                        .saveArticleToCache(context, fullyTranslated, cardImage)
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
            if (e is CancellationException) throw e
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
        wikiMessageFromSearch.value = false
        // A new import replaces a running one (two imports must not write
        // the same story tables concurrently). Back / tab switch never
        // cancels an import: it keeps running and navigates to the feed on
        // success via MainActivity's importResult collector.
        if (wikiImportJob?.isActive == true) {
            wikiImportJob?.cancel()
        }
        // Clear the flag before the new job owns it. A cancelled import leaves
        // isWikiLoading alone on purpose (the newer job takes over), so if this
        // call returns before starting a job of its own the flag would stay
        // true and Explore would sit on its loading state forever.
        isWikiLoading.value = false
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
                // One parse and one translation pass: the same sentence-split
                // article the reader builds, so the import itself can become the
                // offline copy instead of translating the article twice.
                val parsed = com.example.api.WikipediaReaderService
                    .fetchAndParseArticle(isoSource, isoTarget, title)
                if (parsed.elements.isEmpty()) {
                    wikiMessage.value = "The selected Wikipedia article has no text content."
                    return@launch
                }

                val sourceDisplay = com.example.util.LanguageUtils.toDisplayName(isoSource)
                val targetDisplay = com.example.util.LanguageUtils.toDisplayName(isoTarget)
                wikiMessage.value = "Translating sentence blocks into $targetDisplay..."
                val elements = parsed.elements.map { element ->
                    element.copy(
                        translatedText = com.example.api.WikipediaReaderService.translateElement(
                            context = getApplication<Application>(),
                            lang = isoSource,
                            targetLang = isoTarget,
                            element = element
                        )
                    )
                }
                if (elements.none { it.translatedText.isNotBlank() }) {
                    wikiMessage.value = "Failed to translate article content into $targetDisplay."
                    return@launch
                }

                // Download has to mean offline: write the article into the same
                // cache the reader reads, so it appears under "Saved offline" and
                // reopens with no network. A cache failure must not lose the import.
                try {
                    com.example.api.WikipediaCacheManager
                        .saveArticleToCache(getApplication(), parsed.copy(elements = elements))
                    loadOfflineArticlesIndex()
                } catch (e: Exception) {
                    Log.e("ReaderVM", "Caching the imported Wikipedia article failed", e)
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

                // Insert every translated sentence of the article
                val cards = elements.mapIndexed { idx, element ->
                    SentenceCard(
                        storyId = storyId,
                        originalText = element.originalText,
                        translatedText = element.translatedText,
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
                        // Guest adoption: the local Room progress is NOT
                        // keyed by uid, so a guest's stories, sentences,
                        // saved reviews and achievements already survive
                        // account creation — and syncCloudUserData uploads
                        // them to the new account below. But XP/streak
                        // would be reset here: the new account starts at
                        // 0, wiping what the guest earned locally. Take
                        // the max, so the guest keeps earned progress and
                        // a returning user keeps the higher cloud value;
                        // the XP/streak collector below pushes any local
                        // surplus up to the account.
                        repository.insertUserProgress(
                            existing.copy(
                                userName = firebaseUser.name,
                                nativeLanguage = firebaseUser.nativeLanguage ?: "",
                                targetLanguage = firebaseUser.targetLanguage ?: "",
                                levelXP = maxOf(existing.levelXP, firebaseUser.xp),
                                currentStreak = maxOf(existing.currentStreak, firebaseUser.streak),
                                levelTitle = getLevelTitleForXP(maxOf(existing.levelXP, firebaseUser.xp))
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
                if (e is CancellationException) throw e
                Log.w("ReaderVM", "Cloud sync notice: ${e.message}")
            }
        }
    }

    // --- Local backup: export / import -------------------------------------
    // The cloud mirror only uploads the profile and story titles, and nothing
    // is ever read back from it. So a reinstall (which a signing-key change
    // forces) would lose the library, saved words and history. These two
    // functions write and read one JSON file so the user can carry all of it
    // across. Additive only: nothing here changes how the reader works.

    /** Result of the last export/import, shown under the two buttons in Settings. */
    val backupStatus = MutableStateFlow<String?>(null)

    fun exportBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            backupStatus.value = "Preparing the export..."
            try {
                val payload = com.example.data.BackupCodec.Payload(
                    groups = repository.getAllGroupsSnapshot(),
                    stories = repository.getAllStoriesSnapshot(),
                    sentences = repository.getAllSentencesSnapshot(),
                    activityLogs = repository.allActivityLogs.first(),
                    progress = repository.getUserProgress(),
                    achievements = repository.getAllAchievementsSnapshot(),
                    challenges = repository.getAllChallengesSnapshot(),
                    settings = sharedPrefs.all.entries.associate { it.key to it.value }
                )
                val json = com.example.data.BackupCodec.encode(payload, System.currentTimeMillis())
                val resolver = getApplication<Application>().contentResolver
                val out = resolver.openOutputStream(uri)
                    ?: throw IllegalStateException("could not open the file for writing")
                out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                backupStatus.value = "Exported " + payload.sentences.size + " sentences (" +
                    payload.sentences.count { it.isSaved } + " saved), " +
                    payload.stories.size + " stories, " + payload.activityLogs.size + " days of activity."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w("ReaderVM", "Backup export failed", e)
                backupStatus.value = "Export failed: " + (e.message ?: "unknown error")
            }
        }
    }

    fun importBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            backupStatus.value = "Reading the backup file..."
            try {
                val resolver = getApplication<Application>().contentResolver
                val input = resolver.openInputStream(uri)
                    ?: throw IllegalStateException("could not open the file for reading")
                val text = input.use { it.readBytes().toString(Charsets.UTF_8) }
                val payload = com.example.data.BackupCodec.decode(text)

                restorePayload(payload)

                backupStatus.value = "Imported " + payload.sentences.size + " sentences (" +
                    payload.sentences.count { it.isSaved } + " saved), " +
                    payload.stories.size + " stories, " + payload.activityLogs.size + " days of activity."
            } catch (e: CancellationException) {
                throw e
            } catch (e: com.example.data.BackupCodec.BadBackupException) {
                backupStatus.value = "Import failed: " + (e.message ?: "unknown error")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w("ReaderVM", "Backup import failed", e)
                backupStatus.value = "Import failed: " + (e.message ?: "unknown error")
            }
        }
    }

    /**
     * Replaces everything on the device with [payload] in one Room transaction
     * (see SentenceDao.restoreAll), then reloads the settings that this process
     * already holds in memory.
     */
    private suspend fun restorePayload(payload: com.example.data.BackupCodec.Payload) {
        repository.restoreAll(
            payload.groups,
            payload.stories,
            payload.sentences,
            payload.activityLogs,
            payload.progress,
            payload.achievements,
            payload.challenges
        )
        com.example.data.BackupCodec.applySettings(sharedPrefs, payload.settings)
        reloadSettingsFromPrefs()
    }

    private fun reloadSettingsFromPrefs() {
        fontSizeScale.value = sharedPrefs.getFloat("key_font_size", 1.0f)
        showTranslationAlways.value = sharedPrefs.getBoolean("key_show_translation", true)
        speechPitch.value = sharedPrefs.getFloat("key_speech_pitch", 1.0f)
        speechRate.value = sharedPrefs.getFloat("key_speech_rate", 1.0f)
        isDarkMode.value = when (sharedPrefs.getString("key_dark_mode", "system")) {
            "dark" -> true
            "light" -> false
            else -> null
        }
    }

    /** A short fingerprint of everything a backup is supposed to carry. */
    private suspend fun backupFingerprint(): String {
        val groups = repository.getAllGroupsSnapshot().size
        val stories = repository.getAllStoriesSnapshot().size
        val sentences = repository.getAllSentencesSnapshot()
        val logs = repository.allActivityLogs.first().size
        val achievements = repository.getAllAchievementsSnapshot().size
        val challenges = repository.getAllChallengesSnapshot().size
        return "groups=" + groups + " stories=" + stories + " words=" + sentences.size +
            " saved=" + sentences.count { it.isSaved } + " days=" + logs +
            " achievements=" + achievements + " challenges=" + challenges
    }

    /**
     * Debug-only end-to-end check of the backup path, used by the emulator e2e:
     * export, import what was exported, then feed the importer a truncated file
     * and confirm it is rejected without touching the data.
     */
    /**
     * Debug-only: put one row in every table the backup carries, so the round
     * trip proves something even on a fresh install. Runs only from the
     * debug-only self-test button.
     */
    private suspend fun seedBackupTestData() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val month = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        val groupId = repository.insertGroup(StoryGroup(name = "Backup self-test group")).toInt()
        val storyId = repository.insertStory(
            Story(groupId = groupId, title = "Backup self-test story", lastReadIndex = 3, language = "Spanish")
        ).toInt()
        repository.insertAll(
            listOf(
                SentenceCard(
                    storyId = storyId,
                    originalText = "La copia de seguridad funciona.",
                    translatedText = "The backup works.",
                    isSaved = true,
                    orderIndex = 0
                ),
                SentenceCard(
                    storyId = storyId,
                    originalText = "Segunda frase de prueba.",
                    translatedText = "Second test sentence.",
                    isSaved = false,
                    orderIndex = 1
                )
            )
        )
        repository.insertActivityLog(ActivityLog(date = today, sentencesRead = 5, cardsReviewed = 2, minutesSpent = 7))
        repository.insertAchievements(
            listOf(
                Achievement(
                    id = "backup_selftest",
                    title = "Backup self-test",
                    description = "Seeded by the debug self-test",
                    category = "reading",
                    requirement = 1,
                    unlocked = true,
                    unlockDate = today
                )
            )
        )
        repository.insertMonthlyChallenge(MonthlyChallenge(monthStr = month, targetSentences = 300, completed = false))
        sharedPrefs.edit().putFloat("key_font_size", 1.15f).apply()
        fontSizeScale.value = 1.15f
    }

    fun runBackupSelfTest() {
        viewModelScope.launch {
            backupStatus.value = "Self-test running..."
            try {
                seedBackupTestData()
                val cacheDir = getApplication<Application>().cacheDir
                val fontBefore = sharedPrefs.getFloat("key_font_size", 1.0f)
                val before = backupFingerprint()

                val payload = com.example.data.BackupCodec.Payload(
                    groups = repository.getAllGroupsSnapshot(),
                    stories = repository.getAllStoriesSnapshot(),
                    sentences = repository.getAllSentencesSnapshot(),
                    activityLogs = repository.allActivityLogs.first(),
                    progress = repository.getUserProgress(),
                    achievements = repository.getAllAchievementsSnapshot(),
                    challenges = repository.getAllChallengesSnapshot(),
                    settings = sharedPrefs.all.entries.associate { it.key to it.value }
                )
                val json = com.example.data.BackupCodec.encode(payload, System.currentTimeMillis())
                val file = java.io.File(cacheDir, "backup-selftest.json")
                file.writeText(json)
                val bytes = file.length()

                val decoded = com.example.data.BackupCodec.decode(file.readText())
                restorePayload(decoded)
                val after = backupFingerprint()
                val fontAfter = sharedPrefs.getFloat("key_font_size", 1.0f)

                val corrupt = java.io.File(cacheDir, "backup-corrupt.json")
                corrupt.writeText(json.take(40))
                var corruptRejected = false
                try {
                    com.example.data.BackupCodec.decode(corrupt.readText())
                } catch (e: com.example.data.BackupCodec.BadBackupException) {
                    corruptRejected = true
                }
                val afterCorrupt = backupFingerprint()

                val ok = before == after && before == afterCorrupt && corruptRejected && bytes > 0L
                backupStatus.value = (if (ok) "Self-test OK" else "Self-test FAILED") +
                    " | before: " + before + " | after import: " + after +
                    " | after corrupt: " + afterCorrupt +
                    " | file=" + bytes + "B font " + fontBefore + "->" + fontAfter +
                    " | corrupt file " + (if (corruptRejected) "rejected" else "ACCEPTED")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w("ReaderVM", "Backup self-test failed", e)
                backupStatus.value = "Self-test FAILED: " + (e.message ?: "unknown error")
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
                if (e is CancellationException) throw e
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
                if (e is CancellationException) throw e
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
                if (e is CancellationException) throw e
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
            if (e is CancellationException) throw e
            e.printStackTrace()
        }
    }

    override fun onCleared() {
        super.onCleared()
        textToSpeechInstance?.stop()
        textToSpeechInstance?.shutdown()
    }
}
