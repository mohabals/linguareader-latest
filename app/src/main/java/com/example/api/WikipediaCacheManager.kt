package com.example.api

import android.content.Context
import android.util.Log
import com.example.model.WikiElement
import com.example.offline.OfflineRefillPolicy
import com.example.model.WikiElementType
import com.example.model.WikipediaArticle
import com.example.util.LanguageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object WikipediaCacheManager {
    private const val TAG = "WikiCacheManager"

    /** Cache format this build writes. Older files are deleted on sight. */
    private const val CACHE_VERSION = 3

    /** Total size the cache may take on disk before the oldest files go. */
    private const val MAX_CACHE_BYTES = 100L * 1024L * 1024L

    /**
     * How many articles the index keeps; the deck reads no more than this.
     *
     * It is the refill fill target on purpose. Anything past this window has its
     * file deleted on the next save, so a window smaller than the target would
     * delete the very articles a fill just cached and cap the deck at the
     * window size no matter what the policy asked for.
     */
    private const val MAX_INDEX_ENTRIES = OfflineRefillPolicy.FILL_TARGET_UNREAD

    /** Longest excerpt kept for a deck card. */
    private const val EXCERPT_CHARS = 160
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    suspend fun getCachedArticle(
        context: Context,
        lang: String,
        targetLang: String,
        title: String
    ): WikipediaArticle? = withContext(Dispatchers.IO) {
        val isoSource = LanguageUtils.toIsoCode(lang)
        val isoTarget = LanguageUtils.toIsoCode(targetLang)
        val file = File(context.filesDir, getSafeFileName(isoSource, isoTarget, title))
        val targetFile = if (file.exists()) {
            file
        } else {
            val legacy = File(context.filesDir, getLegacyFileName(isoSource, title))
            if (legacy.exists()) legacy else return@withContext null
        }

        try {
            val json = JSONObject(targetFile.readText())
            if (json.optInt("cacheVersion", 1) < 3) {
                return@withContext null
            }
            val cachedTargetLang = LanguageUtils.toIsoCode(json.optString("targetLang", "en"))
            if (!cachedTargetLang.equals(isoTarget, ignoreCase = true)) {
                return@withContext null
            }

            val elementsArr = json.getJSONArray("elements")
            val elements = mutableListOf<WikiElement>()
            for (i in 0 until elementsArr.length()) {
                val item = elementsArr.getJSONObject(i)
                val typeName = item.optString("type", WikiElementType.PARAGRAPH.name)
                val parsedType = WikiElementType.entries.firstOrNull { it.name == typeName }
                    ?: WikiElementType.PARAGRAPH
                // Restore every element type (headings, lists, tables, ...), not
                // just paragraphs: saveArticleToCache writes all types, and the
                // reader renders the same list for fresh articles.
                elements.add(
                    WikiElement(
                        id = item.getString("id"),
                        type = parsedType,
                        originalText = item.getString("originalText"),
                        translatedText = item.optString("translatedText", ""),
                        metaValue = item.optString("metaValue", "")
                    )
                )
            }

            WikipediaArticle(
                title = json.getString("title"),
                pageId = json.getLong("pageId"),
                revId = json.getLong("revId"),
                lang = LanguageUtils.toIsoCode(json.getString("lang")),
                targetLang = cachedTargetLang,
                elements = elements,
                timestamp = json.getLong("timestamp")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read cached article file", e)
            null
        }
    }

    suspend fun saveArticleToCache(
        context: Context,
        article: WikipediaArticle,
        imageUrl: String? = null
    ) = withContext(Dispatchers.IO) {
        val isoSource = LanguageUtils.toIsoCode(article.lang)
        val isoTarget = LanguageUtils.toIsoCode(article.targetLang)
        val file = File(context.filesDir, getSafeFileName(isoSource, isoTarget, article.title))
        try {
            val excerpt = article.elements
                .firstOrNull { it.type == WikiElementType.PARAGRAPH && it.originalText.isNotBlank() }
                ?.originalText
                ?.trim()
                ?.take(EXCERPT_CHARS)
                ?: ""
            val json = JSONObject().apply {
                put("cacheVersion", CACHE_VERSION)
                put("title", article.title)
                put("pageId", article.pageId)
                put("revId", article.revId)
                put("lang", isoSource)
                put("targetLang", isoTarget)
                put("timestamp", article.timestamp)
                if (!imageUrl.isNullOrBlank()) put("imageUrl", imageUrl)

                val elementsArr = JSONArray()
                for (elem in article.elements) {
                    elementsArr.put(JSONObject().apply {
                        put("id", elem.id)
                        put("type", elem.type.name)
                        put("originalText", elem.originalText)
                        put("translatedText", elem.translatedText)
                        put("metaValue", elem.metaValue)
                    })
                }
                put("elements", elementsArr)
            }

            // Write to a temp file and rename, so a run killed mid-write can
            // never leave a half-translated article at the path the reader
            // opens. Rename is atomic on the same filesystem.
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.toString())
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            trackCachedArticleInIndex(
                context = context,
                title = article.title,
                lang = isoSource,
                targetLang = isoTarget,
                revId = article.revId,
                imageUrl = imageUrl,
                excerpt = excerpt
            )
            enforceSizeLimit(context)
        } catch (e: Exception) {
            File(context.filesDir, getSafeFileName(isoSource, isoTarget, article.title) + ".tmp").delete()
            Log.e(TAG, "Failed to save article to cache file", e)
        }
    }

    suspend fun fetchLatestRevisionId(lang: String, title: String): Long = withContext(Dispatchers.IO) {
        val isoSource = LanguageUtils.toIsoCode(lang)
        val encodedTitle = URLEncoder.encode(title, "UTF-8")
        val url = "https://${isoSource.lowercase()}.wikipedia.org/w/api.php?action=query&prop=info&titles=$encodedTitle&format=json&origin=*"
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BilingualReader/1.0 (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext -1L
                val bodyString = response.body?.string() ?: return@withContext -1L
                val json = JSONObject(bodyString)
                val pagesObj = json.optJSONObject("query")?.optJSONObject("pages") ?: return@withContext -1L
                val keys = pagesObj.keys()
                if (keys.hasNext()) {
                    val pageJson = pagesObj.getJSONObject(keys.next())
                    return@withContext pageJson.optLong("lastrevid", -1L)
                }
                -1L
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching latest revision ID", e)
            -1L
        }
    }

    private fun getSafeFileName(lang: String, targetLang: String, title: String): String {
        val isoSource = LanguageUtils.toIsoCode(lang)
        val isoTarget = LanguageUtils.toIsoCode(targetLang)
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)
        val safeHash = title.hashCode().toUInt().toString(16)
        return "wiki_cache_${isoSource}_to_${isoTarget}_${safeTitle}_$safeHash.json"
    }

    private fun getLegacyFileName(lang: String, title: String): String {
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return "wiki_cache_${lang.lowercase()}_${safeTitle}.json"
    }

    /** The file a cached article lives in. Public so callers can check that a
     *  cached row still has its article before showing it. */
    fun articleFile(context: Context, lang: String, targetLang: String, title: String): File =
        File(context.filesDir, getSafeFileName(lang, targetLang, title))

    @Synchronized
    fun getCachedArticlesIndex(context: Context): List<CachedArticleInfo> {
        sweepStaleCacheFilesOnce(context)
        val prefs = context.getSharedPreferences("wiki_cached_index", Context.MODE_PRIVATE)
        val listJson = prefs.getString("articles_list", "[]") ?: "[]"
        val results = mutableListOf<CachedArticleInfo>()
        try {
            val arr = JSONArray(listJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val info = CachedArticleInfo(
                    title = obj.getString("title"),
                    lang = obj.getString("lang"),
                    targetLang = obj.getString("targetLang"),
                    revId = obj.getLong("revId"),
                    timestamp = obj.getLong("timestamp"),
                    imageUrl = obj.optString("imageUrl", "").ifBlank { null },
                    excerpt = obj.optString("excerpt", "")
                )
                // An index row whose file is gone is not readable offline, so
                // it must not be counted in the badge or shown as a card.
                if (articleFile(context, info.lang, info.targetLang, info.title).exists()) {
                    results.add(info)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed parse index", e)
        }
        return results.sortedByDescending { it.timestamp }
    }

    @Synchronized
    private fun trackCachedArticleInIndex(
        context: Context,
        title: String,
        lang: String,
        targetLang: String,
        revId: Long,
        imageUrl: String? = null,
        excerpt: String = ""
    ) {
        val prefs = context.getSharedPreferences("wiki_cached_index", Context.MODE_PRIVATE)
        val currentList = getCachedArticlesIndex(context).toMutableList()

        currentList.removeAll {
            it.title.equals(title, ignoreCase = true) &&
                it.lang.equals(lang, ignoreCase = true) &&
                it.targetLang.equals(targetLang, ignoreCase = true)
        }

        currentList.add(
            0,
            CachedArticleInfo(
                title = title,
                lang = lang,
                targetLang = targetLang,
                revId = revId,
                timestamp = System.currentTimeMillis(),
                imageUrl = imageUrl?.ifBlank { null },
                excerpt = excerpt
            )
        )

        // Entries that fall out of the window lose their file too, otherwise
        // every article past the cap stays on disk forever.
        for (dropped in currentList.drop(MAX_INDEX_ENTRIES)) {
            articleFile(context, dropped.lang, dropped.targetLang, dropped.title).delete()
        }

        try {
            val arr = JSONArray()
            for (info in currentList.take(MAX_INDEX_ENTRIES)) {
                arr.put(JSONObject().apply {
                    put("title", info.title)
                    put("lang", info.lang)
                    put("targetLang", info.targetLang)
                    put("revId", info.revId)
                    put("timestamp", info.timestamp)
                    if (!info.imageUrl.isNullOrBlank()) put("imageUrl", info.imageUrl)
                    put("excerpt", info.excerpt)
                })
            }
            prefs.edit().putString("articles_list", arr.toString()).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed store index", e)
        }
    }

    data class CachedArticleInfo(
        val title: String,
        val lang: String,
        val targetLang: String,
        val revId: Long,
        val timestamp: Long,
        val imageUrl: String? = null,
        val excerpt: String = ""
    )

    /** Files written by an older cache format can never be read again, so they
     *  are deleted once instead of sitting on disk for the life of the install. */
    @Synchronized
    private fun sweepStaleCacheFilesOnce(context: Context) {
        val prefs = context.getSharedPreferences("wiki_cached_index", Context.MODE_PRIVATE)
        if (prefs.getBoolean("swept_v$CACHE_VERSION", false)) return
        try {
            context.filesDir.listFiles()?.forEach { file ->
                if (!file.isFile || !file.name.startsWith("wiki_cache_")) return@forEach
                val version = try {
                    JSONObject(file.readText()).optInt("cacheVersion", 1)
                } catch (e: Exception) {
                    1
                }
                if (version < CACHE_VERSION) file.delete()
            }
            prefs.edit().putBoolean("swept_v$CACHE_VERSION", true).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Stale cache sweep failed", e)
        }
    }

    /** Keeps the cache under [MAX_CACHE_BYTES] by deleting the least recently
     *  written articles first, and dropping them from the index so the deck
     *  never offers a card whose file has just gone. */
    @Synchronized
    private fun enforceSizeLimit(context: Context) {
        try {
            val files = context.filesDir.listFiles()
                ?.filter { it.isFile && it.name.startsWith("wiki_cache_") }
                ?: return
            var total = files.sumOf { it.length() }
            if (total <= MAX_CACHE_BYTES) return
            val oldestFirst = files.sortedBy { it.lastModified() }
            val removedNames = mutableSetOf<String>()
            for (file in oldestFirst) {
                if (total <= MAX_CACHE_BYTES) break
                val size = file.length()
                if (file.delete()) {
                    total -= size
                    removedNames.add(file.name)
                }
            }
            if (removedNames.isNotEmpty()) {
                val prefs = context.getSharedPreferences("wiki_cached_index", Context.MODE_PRIVATE)
                val kept = getCachedArticlesIndex(context).filter { info ->
                    articleFile(context, info.lang, info.targetLang, info.title).name !in removedNames
                }
                val arr = JSONArray()
                for (info in kept) {
                    arr.put(JSONObject().apply {
                        put("title", info.title)
                        put("lang", info.lang)
                        put("targetLang", info.targetLang)
                        put("revId", info.revId)
                        put("timestamp", info.timestamp)
                        if (!info.imageUrl.isNullOrBlank()) put("imageUrl", info.imageUrl)
                        put("excerpt", info.excerpt)
                    })
                }
                prefs.edit().putString("articles_list", arr.toString()).apply()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Cache size limit failed", e)
        }
    }
}
