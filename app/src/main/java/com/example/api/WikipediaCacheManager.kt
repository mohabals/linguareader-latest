package com.example.api

import android.content.Context
import android.util.Log
import com.example.model.WikiElement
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

    suspend fun saveArticleToCache(context: Context, article: WikipediaArticle) = withContext(Dispatchers.IO) {
        val isoSource = LanguageUtils.toIsoCode(article.lang)
        val isoTarget = LanguageUtils.toIsoCode(article.targetLang)
        val file = File(context.filesDir, getSafeFileName(isoSource, isoTarget, article.title))
        try {
            val json = JSONObject().apply {
                put("cacheVersion", 3)
                put("title", article.title)
                put("pageId", article.pageId)
                put("revId", article.revId)
                put("lang", isoSource)
                put("targetLang", isoTarget)
                put("timestamp", article.timestamp)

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

            file.writeText(json.toString())
            trackCachedArticleInIndex(
                context = context,
                title = article.title,
                lang = isoSource,
                targetLang = isoTarget,
                revId = article.revId
            )
        } catch (e: Exception) {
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

    @Synchronized
    fun getCachedArticlesIndex(context: Context): List<CachedArticleInfo> {
        val prefs = context.getSharedPreferences("wiki_cached_index", Context.MODE_PRIVATE)
        val listJson = prefs.getString("articles_list", "[]") ?: "[]"
        val results = mutableListOf<CachedArticleInfo>()
        try {
            val arr = JSONArray(listJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                results.add(
                    CachedArticleInfo(
                        title = obj.getString("title"),
                        lang = obj.getString("lang"),
                        targetLang = obj.getString("targetLang"),
                        revId = obj.getLong("revId"),
                        timestamp = obj.getLong("timestamp")
                    )
                )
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
        revId: Long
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
                timestamp = System.currentTimeMillis()
            )
        )

        try {
            val arr = JSONArray()
            for (info in currentList.take(40)) {
                arr.put(JSONObject().apply {
                    put("title", info.title)
                    put("lang", info.lang)
                    put("targetLang", info.targetLang)
                    put("revId", info.revId)
                    put("timestamp", info.timestamp)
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
        val timestamp: Long
    )
}
