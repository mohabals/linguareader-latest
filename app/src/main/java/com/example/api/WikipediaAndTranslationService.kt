package com.example.api

import android.util.Log
import androidx.core.text.HtmlCompat
import com.example.util.LanguageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WikipediaArticle(
    val title: String,
    val snippet: String,
    val pageId: Long
)

data class TranslatedPair(
    val original: String,
    val translated: String
)

object WikipediaAndTranslationService {
    private const val TAG = "WikiTransService"
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun searchArticles(lang: String, query: String): List<WikipediaArticle> = withContext(Dispatchers.IO) {
        val isoLang = LanguageUtils.toIsoCode(lang)
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://$isoLang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encodedQuery&format=json&origin=*"

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BilingualReader/1.0 (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val searchArr = JSONObject(bodyString)
                    .optJSONObject("query")
                    ?.optJSONArray("search")
                    ?: return@withContext emptyList()

                val list = mutableListOf<WikipediaArticle>()
                for (i in 0 until searchArr.length()) {
                    val item = searchArr.getJSONObject(i)
                    val cleanSnippet = HtmlCompat.fromHtml(
                        item.optString("snippet", ""),
                        HtmlCompat.FROM_HTML_MODE_LEGACY
                    ).toString().trim()
                    list.add(
                        WikipediaArticle(
                            title = item.optString("title", "Untitled"),
                            snippet = cleanSnippet,
                            pageId = item.optLong("pageid", 0L)
                        )
                    )
                }
                list
            }
        } catch (e: Exception) {
            Log.e(TAG, "Search failed", e)
            emptyList()
        }
    }

    suspend fun fetchArticleExtract(lang: String, title: String): String = withContext(Dispatchers.IO) {
        val isoLang = LanguageUtils.toIsoCode(lang)
        val encodedTitle = URLEncoder.encode(title, "UTF-8")
        val url = "https://$isoLang.wikipedia.org/w/api.php?action=query&prop=extracts&exintro&explaintext&titles=$encodedTitle&format=json&origin=*"

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BilingualReader/1.0 (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext ""
                val bodyString = response.body?.string() ?: return@withContext ""
                val pagesObj = JSONObject(bodyString)
                    .optJSONObject("query")
                    ?.optJSONObject("pages")
                    ?: return@withContext ""
                val keys = pagesObj.keys()
                if (keys.hasNext()) {
                    return@withContext pagesObj.optJSONObject(keys.next())?.optString("extract", "") ?: ""
                }
                ""
            }
        } catch (e: Exception) {
            Log.e(TAG, "Fetch extract failed", e)
            ""
        }
    }

    suspend fun translateTextToEnglish(
        lang: String,
        text: String,
        targetLang: String = "en"
    ): List<TranslatedPair> = translateText(lang, text, targetLang)

    suspend fun translateText(
        lang: String,
        text: String,
        targetLang: String = "en"
    ): List<TranslatedPair> = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext emptyList()
        val isoSource = LanguageUtils.toIsoCode(lang)
        val isoTarget = LanguageUtils.toIsoCode(targetLang)
        if (isoSource == isoTarget) return@withContext emptyList()

        val cleanSentences = text.split(Regex("(?<=[.!?؟])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.length > 3 }
            .take(30)

        if (cleanSentences.isEmpty()) return@withContext emptyList()

        val combinedText = cleanSentences.joinToString("\n")
        val encodedText = URLEncoder.encode(combinedText, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$isoSource&tl=$isoTarget&dt=t&q=$encodedText"

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BilingualReader/1.0 (Android)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext emptyList()
                }
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val outerArray = JSONArray(bodyString).optJSONArray(0)
                    ?: return@withContext emptyList()

                val fullTranslated = StringBuilder()
                for (i in 0 until outerArray.length()) {
                    val translatedSeg = outerArray.optJSONArray(i)?.optString(0).orEmpty()
                    fullTranslated.append(translatedSeg)
                }
                val translatedLines = fullTranslated.toString()
                    .split("\n")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }

                if (translatedLines.size == cleanSentences.size) {
                    cleanSentences.zip(translatedLines).map { (orig, trans) ->
                        TranslatedPair(orig, trans)
                    }
                } else {
                    val pairs = mutableListOf<TranslatedPair>()
                    for (i in 0 until outerArray.length()) {
                        val inner = outerArray.optJSONArray(i)
                        val translatedSeg = inner?.optString(0)?.trim().orEmpty()
                        val originalSeg = inner?.optString(1)?.trim().orEmpty()
                        if (originalSeg.isNotEmpty() && translatedSeg.isNotEmpty()) {
                            pairs.add(TranslatedPair(originalSeg, translatedSeg))
                        }
                    }
                    pairs
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            emptyList()
        }
    }
}
