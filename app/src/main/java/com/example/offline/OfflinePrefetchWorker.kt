package com.example.offline

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.LocalDatabase
import com.example.model.OfflineDeckState
import com.example.api.WikipediaCacheManager
import com.example.api.WikipediaReaderService
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Offline Stage 2: keeps the device stocked with translated articles.
 *
 * Runs only on an unmetered network while charging, and only does work when the
 * unread stock is below the target. The policy itself lives in
 * [OfflineRefillPolicy] so the rules are unit tested; this class is the Android
 * shell around it: constraints, the cache index, eviction and a run report.
 */
class OfflinePrefetchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val index = WikipediaCacheManager.getCachedArticlesIndex(context)
        val dao = try {
            LocalDatabase.getDatabase(context).sentenceDao()
        } catch (e: Exception) {
            Log.w(TAG, "no database, falling back to the reader's seen set", e)
            null
        }
        val roomState = try {
            dao?.getOfflineDeckState().orEmpty().associateBy { it.key }
        } catch (e: Exception) {
            Log.w(TAG, "could not read the deck state", e)
            emptyMap()
        }
        val seen = if (roomState.isNotEmpty()) {
            roomState.filterValues { !it.unread }.keys
        } else {
            seenKeys(context)
        }

        val entries = index.map { info ->
            val file = WikipediaCacheManager.articleFile(context, info.lang, info.targetLang, info.title)
            CacheEntry(
                key = keyOf(info.lang, info.targetLang, info.title),
                bytes = if (file.exists()) file.length() else 0L,
                lastUsedAt = info.timestamp,
                unread = keyOf(info.lang, info.targetLang, info.title) !in seen
            )
        }

        // A fill that ran out of time last run left this set, so this run keeps
        // going past the trigger instead of stopping at it.
        val pendingBefore = isFillPending(context)
        val decision = OfflineRefillPolicy.decide(entries, fillPending = pendingBefore)
        Log.d(
            TAG,
            "refill: entries=${entries.size} unread=${entries.count { it.unread }} " +
                "bytes=${entries.sumOf { it.bytes }} fetch=${decision.fetchCount} " +
                "evict=${decision.evictKeys.size} reason=${decision.stopReason} " +
                "pending=$pendingBefore"
        )

        var evicted = 0
        for (key in decision.evictKeys) {
            val parts = key.split('|')
            if (parts.size != 3) continue
            val file = WikipediaCacheManager.articleFile(context, parts[0], parts[1], parts[2])
            if (file.exists() && file.delete()) evicted++
        }

        // Fill the shortfall the policy asked for, one article at a time, so a
        // slow network or a failure in the middle still leaves what it managed
        // to cache. The cap is re-checked after every article.
        val unreadBefore = entries.count { it.unread }
        // Mark the fill as in flight before the first article. A run the system
        // kills mid-fill then still leaves the next run continuing past the
        // trigger instead of deciding the stock is fine.
        if (decision.fetchCount > 0) {
            setFillPending(context, true)
            writeRunReport(
                context = context,
                entries = entries.size,
                unread = unreadBefore,
                unreadAfter = unreadBefore,
                bytes = entries.sumOf { it.bytes },
                decision = decision,
                evicted = evicted,
                fetched = 0,
                pending = true
            )
        }
        var fetched = 0
        if (decision.fetchCount > 0) {
            fetched = refill(context, decision.fetchCount, entries.map { it.key }.toSet())
        }
        // The fill continues on the next run while unread stock is short of the
        // target, unless the disk cap is what stopped it: nothing more can be
        // cached then, and a pending flag would only re-run the same dead end.
        val unreadAfter = unreadBefore + fetched
        val stillPending = unreadAfter < OfflineRefillPolicy.FILL_TARGET_UNREAD &&
            decision.stopReason != StopReason.CAP_REACHED
        setFillPending(context, stillPending)
        writeRunReport(
            context = context,
            entries = entries.size,
            unread = unreadBefore,
            unreadAfter = unreadAfter,
            bytes = entries.sumOf { it.bytes },
            decision = decision,
            evicted = evicted,
            fetched = fetched,
            pending = stillPending
        )
        return Result.success()
    }

    /**
     * Fetches, translates and caches up to [need] articles that are not already
     * on the device. Returns how many were actually stored.
     */
    private suspend fun refill(context: Context, need: Int, cachedKeys: Set<String>): Int {
        // The language comes from the app's own store, not from the cache: on a
        // fresh install the cache is empty and that is exactly when the first
        // refill matters. Room's user_progress row is the source of truth; the
        // prefs session is only a fallback for a build where the row is missing.
        val progress = try {
            LocalDatabase.getDatabase(context).sentenceDao().getUserProgress()
        } catch (e: Exception) {
            Log.w(TAG, "could not read the progress row", e)
            null
        }
        val prefs = context.getSharedPreferences("auth_session", Context.MODE_PRIVATE)
        val lang = progress?.targetLanguage?.takeIf { it.isNotBlank() }
            ?: prefs.getString("user_target_lang", null)?.takeIf { it.isNotBlank() }
            ?: WikipediaCacheManager.getCachedArticlesIndex(context).firstOrNull()?.lang
            ?: run {
                Log.w(TAG, "no target language yet (no progress row, no session, empty cache), nothing to fetch")
                return 0
            }
        val targetLang = progress?.nativeLanguage?.takeIf { it.isNotBlank() }
            ?: prefs.getString("user_native_lang", null)?.takeIf { it.isNotBlank() }
            ?: WikipediaCacheManager.getCachedArticlesIndex(context).firstOrNull()?.targetLang
            ?: "English"
        val suggestions = try {
            WikipediaReaderService.getTrendingWikipediaArticles(lang, limit = 50)
        } catch (e: Exception) {
            Log.w(TAG, "could not list candidates", e)
            return 0
        }
        // Keys are compared against the cache index, which stores ISO codes, so
        // the profile's display names have to be normalised first. Without this
        // a second run re-fetched articles the first run had already cached.
        val isoLang = com.example.util.LanguageUtils.toIsoCode(lang)
        val isoTarget = com.example.util.LanguageUtils.toIsoCode(targetLang)
        var stored = 0
        var concurrency = TRANSLATE_CONCURRENCY
        var backoff = BACKOFF_START_MS
        // WorkManager kills a worker at about ten minutes, so the loop stops
        // itself first and leaves the rest for the next run. What is already
        // cached is skipped by key, so the next run resumes where this stopped.
        val deadline = System.currentTimeMillis() + RUN_BUDGET_MS
        for (suggestion in suggestions) {
            if (stored >= need) break
            if (System.currentTimeMillis() >= deadline) {
                Log.d(TAG, "run budget reached after $stored cached, the rest waits for the next run")
                break
            }
            if (keyOf(isoLang, isoTarget, suggestion.title) in cachedKeys) continue
            try {
                val article = WikipediaReaderService.fetchAndParseArticle(lang, targetLang, suggestion.title)
                // Translating element by element serially took two to three
                // minutes an article on the emulator, so a small amount of
                // concurrency is what makes a batch finish inside the budget.
                val semaphore = Semaphore(concurrency)
                val translated = coroutineScope {
                    article.elements.map { element ->
                        async {
                            semaphore.withPermit {
                                element.copy(
                                    translatedText = WikipediaReaderService.translateElement(
                                        context = context,
                                        lang = lang,
                                        targetLang = targetLang,
                                        element = element
                                    )
                                )
                            }
                        }
                    }.awaitAll()
                }
                WikipediaCacheManager.saveArticleToCache(context, article.copy(elements = translated))
                try {
                    LocalDatabase.getDatabase(context).sentenceDao().upsertOfflineDeckState(
                        OfflineDeckState(
                            key = keyOf(isoLang, isoTarget, suggestion.title),
                            unread = true,
                            lastUsedAt = System.currentTimeMillis()
                        )
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "could not record the deck state", e)
                }
                stored++
                backoff = BACKOFF_START_MS
                Log.d(TAG, "cached '${suggestion.title}' ($stored/$need, concurrency=$concurrency)")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                // A provider that pushes back is a signal, not a retry loop:
                // drop to one translation at a time and pause before the next
                // article rather than hammering it.
                if (concurrency > 1) {
                    concurrency = 1
                    Log.d(TAG, "provider pushed back, translating one at a time from here")
                }
                Log.w(TAG, "could not cache '${suggestion.title}', backing off ${backoff}ms", e)
                kotlinx.coroutines.delay(backoff)
                backoff = (backoff * 2).coerceAtMost(BACKOFF_MAX_MS)
            }
        }
        return stored
    }

    private fun writeRunReport(
        context: Context,
        entries: Int,
        unread: Int,
        unreadAfter: Int,
        bytes: Long,
        decision: RefillDecision,
        evicted: Int,
        fetched: Int,
        pending: Boolean
    ) {
        try {
            val report = JSONObject()
                .put("entries", entries)
                .put("unread", unread)
                .put("unreadAfter", unreadAfter)
                .put("pending", pending)
                .put("bytes", bytes)
                .put("fetch", decision.fetchCount)
                .put("evicted", evicted)
                .put("fetched", fetched)
                .put("deckHead", deckHead(context))
                .put("reason", decision.stopReason.name)
                .put("at", System.currentTimeMillis())
            File(context.cacheDir, REPORT_FILE).writeText(report.toString())
        } catch (e: Exception) {
            Log.w(TAG, "could not write the run report", e)
        }
    }

    /** First few cards of the offline deck order, so two runs can be compared. */
    private fun deckHead(context: Context): String {
        val keys = WikipediaCacheManager.getCachedArticlesIndex(context)
            .map { keyOf(it.lang, it.targetLang, it.title) }
        return OfflineDeckOrder.order(keys, seenKeys(context)).take(5).joinToString(",")
    }

    /** True while a fill is still short of the target, so runs keep going. */
    private fun isFillPending(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(FILL_PENDING_KEY, false)

    private fun setFillPending(context: Context, pending: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(FILL_PENDING_KEY, pending)
            .apply()
    }

    private fun seenKeys(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(SEEN_KEY, emptySet())
            ?.toSet()
            ?: emptySet()

    companion object {
        private const val TAG = "OfflinePrefetch"
        /** Stop before WorkManager's own ten minute limit. */
        private const val RUN_BUDGET_MS = 8L * 60L * 1000L
        /** Elements translated in parallel inside one article. */
        private const val TRANSLATE_CONCURRENCY = 3
        /** First pause after a provider error, doubled on each further one. */
        private const val BACKOFF_START_MS = 2_000L
        private const val BACKOFF_MAX_MS = 60_000L
        // The reader already keeps the deck's seen set here, so the worker reads
        // the same keys instead of keeping a parallel set.
        private const val PREFS = "deck_seen_v1"
        private const val SEEN_KEY = "seen"
        /** Set while a fill is short of the target; the trigger does not stop it. */
        private const val FILL_PENDING_KEY = "fill_pending"
        const val REPORT_FILE = "offline_stage2_last_run.json"

        fun keyOf(lang: String, targetLang: String, title: String): String =
            "$lang|$targetLang|$title"

        /**
         * Schedules the refill. Periodic, because the point is to keep stock on
         * the device; the constraints do the gating, so an idle phone on Wi-Fi
         * and a charger is the only time it can run.
         */
        /**
         * QA entry point: enqueues the same constrained work once, so a capture
         * can prove it runs when the device is on Wi-Fi and charging.
         */
        fun scheduleNow(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresCharging(true)
                .setRequiresBatteryNotLow(true)
                .build()
            // QA seeding: a fresh install has no profile, so the refill cannot
            // resolve a language and would do nothing. The capture needs a real
            // run, so this path writes the default pair when the row is missing.
            // It has to finish before the work is enqueued: the worker can start
            // within seconds, and a worker that runs first finds no profile, no
            // session and an empty cache, and quietly fetches nothing.
            // It is only reachable from the QA extra, never from normal use.
            try {
                kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                    val dao = LocalDatabase.getDatabase(context).sentenceDao()
                    if (dao.getUserProgress() == null) {
                        dao.insertUserProgress(
                            com.example.model.UserProgress(
                                nativeLanguage = "English",
                                targetLanguage = "Spanish"
                            )
                        )
                        Log.d(TAG, "QA: seeded the default progress row")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "QA: could not seed the progress row", e)
            }
            val request = OneTimeWorkRequestBuilder<OfflinePrefetchWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "offline_prefetch_qa",
                ExistingWorkPolicy.REPLACE,
                request
            )
            Log.d(TAG, "enqueued one-shot refill with the same constraints")
        }

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresCharging(true)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<OfflinePrefetchWorker>(3, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "offline_prefetch",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            Log.d(TAG, "scheduled: unmetered + charging, every 3h")
        }
    }
}
