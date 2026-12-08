package com.example.api

import android.util.Log
import androidx.core.text.HtmlCompat
import com.example.util.LanguageUtils
import com.example.util.WikiTextCleaner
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
    /** No cap: the whole article is imported, however many sentences it has. */
    const val MAX_TRANSLATE_SENTENCES = Int.MAX_VALUE
    /** Sentences per Google Translate request: keeps each GET URL well under length limits. */
    private const val TRANSLATE_CHUNK_SIZE = 50
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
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
        val url = "https://$isoLang.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext&exlimit=max&titles=$encodedTitle&format=json&origin=*"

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

        val cleanedText = text.lines()
            .joinToString("\n") { line -> WikiTextCleaner.cleanProse(line, isoSource) }
        val cleanSentences = SentenceSplitter.split(cleanedText)
            .map { WikiTextCleaner.cleanProse(it, isoSource) }
            .filter { it.length > 3 && it.any { ch -> ch.isLetter() } }
            .take(MAX_TRANSLATE_SENTENCES)

        if (cleanSentences.isEmpty()) return@withContext emptyList()

        // Translate in chunks: one request for all 200 sentences would build a
        // ~30KB GET URL; 50-sentence chunks keep each request well within limits.
        val allPairs = mutableListOf<TranslatedPair>()
        for (chunk in cleanSentences.chunked(TRANSLATE_CHUNK_SIZE)) {
            allPairs.addAll(translateChunk(isoSource, isoTarget, chunk))
        }
        allPairs
    }

    /**
     * Translates one chunk of sentences in a single Google Translate request.
     * Same request/retry behaviour as before; extracted so translateText can
     * chunk a long article instead of sending it all in one huge URL.
     */
    private suspend fun translateChunk(
        isoSource: String,
        isoTarget: String,
        sentences: List<String>
    ): List<TranslatedPair> {
        val combinedText = sentences.joinToString("\n")
        val encodedText = URLEncoder.encode(combinedText, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$isoSource&tl=$isoTarget&dt=t&q=$encodedText"

        for (attempt in 0..1) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "BilingualReader/1.0 (Android)")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw Exception("Translate HTTP ${response.code}")
                    }
                    val bodyString = response.body?.string() ?: return emptyList()
                    val outerArray = JSONArray(bodyString).optJSONArray(0)
                        ?: return emptyList()

                    val fullTranslated = StringBuilder()
                    for (i in 0 until outerArray.length()) {
                        val translatedSeg = outerArray.optJSONArray(i)?.optString(0).orEmpty()
                        fullTranslated.append(translatedSeg)
                    }
                    val translatedLines = fullTranslated.toString()
                        .split("\n")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }

                    val pairs = if (translatedLines.size == sentences.size) {
                        sentences.zip(translatedLines).map { (orig, trans) ->
                            TranslatedPair(orig, trans)
                        }
                    } else {
                        val fallbackPairs = mutableListOf<TranslatedPair>()
                        for (i in 0 until outerArray.length()) {
                            val inner = outerArray.optJSONArray(i)
                            val translatedSeg = inner?.optString(0)?.trim().orEmpty()
                            val originalSeg = inner?.optString(1)?.trim().orEmpty()
                            if (originalSeg.isNotEmpty() && translatedSeg.isNotEmpty()) {
                                fallbackPairs.add(TranslatedPair(originalSeg, translatedSeg))
                            }
                        }
                        fallbackPairs
                    }
                    if (pairs.isNotEmpty()) {
                        return pairs
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Translation attempt ${attempt + 1} failed", e)
            }
            if (attempt == 0) {
                kotlinx.coroutines.delay(250)
            }
        }
        return emptyList()
    }
}
