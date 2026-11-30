package com.example.api

import android.content.Context
import android.util.Log
import com.example.model.WikiElement
import com.example.model.WikiElementType
import com.example.model.WikipediaArticle
import com.example.model.WikipediaSearchSuggestion
import com.example.util.LanguageUtils
import com.example.util.WikiTextCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object WikipediaReaderService {
    private const val TAG = "WikiReaderService"
    private const val USER_AGENT = "BilingualReader/1.0 (Android; language-learning)"
    private const val MEMORY_PREFS = "wiki_translation_memory_v3"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val translationMemory = ConcurrentHashMap<String, String>()

    fun initTranslationMemory(context: Context) {
        try {
            val prefs = context.getSharedPreferences(MEMORY_PREFS, Context.MODE_PRIVATE)
            prefs.all.forEach { (k, v) ->
                if (v is String) {
                    translationMemory[k] = v
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load translation memory", e)
        }
    }

    private fun memoryKey(lang: String, targetLang: String, original: String): String =
        "${lang.lowercase()}:${targetLang.lowercase()}:${original.hashCode()}:${original.take(48)}"

    private fun saveToTranslationMemory(
        context: Context,
        lang: String,
        targetLang: String,
        original: String,
        translated: String
    ) {
        if (original.isBlank() || translated.isBlank() || original == translated) return
        val key = memoryKey(lang, targetLang, original)
        translationMemory[key] = translated
        try {
            val prefs = context.getSharedPreferences(MEMORY_PREFS, Context.MODE_PRIVATE)
            prefs.edit().putString(key, translated).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save translation memory", e)
        }
    }

    suspend fun searchWikipedia(lang: String, query: String): List<WikipediaSearchSuggestion> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val isoLang = LanguageUtils.toIsoCode(lang)
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://$isoLang.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encodedQuery&gsrlimit=12&prop=pageimages|pageterms|info&piprop=thumbnail&pithumbsize=160&format=json&origin=*"

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext fallbackSearch(isoLang, query)
                }
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val json = JSONObject(bodyString)
                val pagesObj = json.optJSONObject("query")?.optJSONObject("pages")
                    ?: return@withContext fallbackSearch(isoLang, query)

                val results = mutableListOf<WikipediaSearchSuggestion>()
                val keys = pagesObj.keys()
                while (keys.hasNext()) {
                    val pageJson = pagesObj.getJSONObject(keys.next())
                    val title = pageJson.optString("title", "").ifBlank { continue }
                    val pageId = pageJson.optLong("pageid", 0L)
                    val rawThumb = pageJson.optJSONObject("thumbnail")?.optString("source")
                    val imageUrl = rawThumb?.let { normalizeHttpsUrl(it) }
                    val description = pageJson.optJSONObject("terms")
                        ?.optJSONArray("description")
                        ?.optString(0)
                        .orEmpty()

                    results.add(
                        WikipediaSearchSuggestion(
                            title = title,
                            snippet = description,
                            pageId = pageId,
                            imageUrl = imageUrl,
                            description = description
                        )
                    )
                }
                results.sortedBy { it.title.length }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Rich search failed, using fallback", e)
            fallbackSearch(isoLang, query)
        }
    }

    suspend fun getTrendingWikipediaArticles(lang: String): List<WikipediaSearchSuggestion> = withContext(Dispatchers.IO) {
        val isoLang = LanguageUtils.toIsoCode(lang)
        val topics = when (isoLang) {
            "es" -> listOf("Planeta", "Ciencia", "Historia", "Universo", "Arte", "Naturaleza")
            "de" -> listOf("Sonne", "Wissenschaft", "Geschichte", "Universum", "Kunst", "Natur")
            "fr" -> listOf("Terre", "Science", "Histoire", "Univers", "Art", "Nature")
            "it" -> listOf("Terra", "Scienza", "Storia", "Universo", "Arte", "Natura")
            "pt" -> listOf("Planeta", "Ciência", "História", "Universo", "Arte", "Natureza")
            "ru" -> listOf("Земля", "Наука", "История", "Вселенная", "Искусство", "Природа")
            "ar" -> listOf("الأرض", "العلوم", "التاريخ", "الكون", "الفن", "الطبيعة")
            "ja" -> listOf("地球", "科学", "歴史", "宇宙", "芸術", "自然")
            else -> listOf("Earth", "Science", "History", "Universe", "Art", "Nature")
        }
        val targetTopic = topics.randomOrNull() ?: "Science"
        try {
            searchWikipedia(isoLang, targetTopic).take(8)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch trending articles", e)
            emptyList()
        }
    }

    private suspend fun fallbackSearch(lang: String, query: String): List<WikipediaSearchSuggestion> = withContext(Dispatchers.IO) {
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encodedQuery&srlimit=10&format=json&origin=*"
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val searchArr = JSONObject(bodyString)
                    .optJSONObject("query")
                    ?.optJSONArray("search")
                    ?: return@withContext emptyList()

                val results = mutableListOf<WikipediaSearchSuggestion>()
                for (i in 0 until searchArr.length()) {
                    val item = searchArr.getJSONObject(i)
                    val cleanSnippet = androidx.core.text.HtmlCompat.fromHtml(
                        item.optString("snippet", ""),
                        androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY
                    ).toString().trim()
                    results.add(
                        WikipediaSearchSuggestion(
                            title = item.optString("title", "Untitled"),
                            snippet = cleanSnippet,
                            pageId = item.optLong("pageid", 0L),
                            imageUrl = null,
                            description = cleanSnippet
                        )
                    )
                }
                results
            }
        } catch (e: Exception) {
            Log.e(TAG, "Fallback search failed", e)
            emptyList()
        }
    }

    suspend fun fetchAndParseArticle(
        lang: String,
        targetLang: String,
        title: String
    ): WikipediaArticle = withContext(Dispatchers.IO) {
        val isoSource = LanguageUtils.toIsoCode(lang)
        val isoTarget = LanguageUtils.toIsoCode(targetLang)
        val encodedTitle = URLEncoder.encode(title, "UTF-8")
        val url = "https://$isoSource.wikipedia.org/w/api.php?action=parse&page=$encodedTitle&prop=text|sections|revid|displaytitle&format=json&origin=*&redirects=true"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("Wikipedia returned HTTP ${response.code}")
            }
            val bodyString = response.body?.string() ?: throw Exception("Empty Wikipedia response")
            val json = JSONObject(bodyString)
            if (json.has("error")) {
                val info = json.optJSONObject("error")?.optString("info") ?: "Article not found"
                throw Exception(info)
            }
            val parseObj = json.optJSONObject("parse")
                ?: throw Exception("Unable to load article '$title'")

            val rawDisplayTitle = parseObj.optString("displaytitle", title)
            val cleanDisplayTitle = androidx.core.text.HtmlCompat.fromHtml(
                rawDisplayTitle,
                androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY
            ).toString().trim()
            val revId = parseObj.optLong("revid", 1L)
            val pageId = parseObj.optLong("pageid", 1L)
            val html = parseObj.getJSONObject("text").optString("*", "")

            val elements = parseHtmlToWikiElements(html, isoSource)

            WikipediaArticle(
                title = cleanDisplayTitle.ifEmpty { title },
                pageId = pageId,
                revId = revId,
                lang = isoSource,
                targetLang = isoTarget,
                elements = elements
            )
        }
    }

    private fun parseHtmlToWikiElements(html: String, lang: String): List<WikiElement> {
        val elementsList = mutableListOf<WikiElement>()
        if (html.isBlank()) return elementsList

        val doc = Jsoup.parse(html, "https://$lang.wikipedia.org/")
        val container = doc.selectFirst(".mw-parser-output") ?: doc.body()

        // Strip all infoboxes, tables, sidebars, navboxes, images, captions, references, and non-prose clutter
        container.select(
            ".mw-empty-elt, .mw-editsection, table, .infobox, .infobox_v2, .infobox_v3, .vcard, " +
                ".sidebar, .navbox, .vertical-navbox, .metadata, .hatnote, .dablink, .shortdescription, " +
                ".toc, #toc, #coordinates, .geo-inline, .geo-dms, .mw-references-wrap, .reflist, .references, " +
                ".refbegin, figure, .thumb, .gallery, .box-More_citations_needed, .ambox, .ombox, .tmbox, " +
                "sup.reference, .reference, .mw-ext-cite-error, .noprint, .sistersitebox, .portal, " +
                ".ext-phonos, .haudio, style, script, noscript, iframe, object, embed, audio, video"
        ).remove()

        var elementIdCounter = 0
        // Generous sanity cap: Read Live shows the whole article, up to 200 sentences.
        val maxSentences = 200

        for (p in container.select("p")) {
            if (elementsList.size >= maxSentences) break
            val rawParagraph = p.text().replace(Regex("\\s+"), " ").trim()
            val paragraphText = WikiTextCleaner.cleanProse(rawParagraph, lang)
            if (paragraphText.length < 10 || !paragraphText.any { it.isLetter() }) continue

            val sentences = paragraphText
                .split(Regex("(?<=[.!?؟۔])\\s+"))
                .map { WikiTextCleaner.cleanProse(it, lang) }
                .filter { it.length > 3 && it.any { ch -> ch.isLetter() } }

            for (sentence in sentences) {
                if (elementsList.size >= maxSentences) break
                elementsList.add(
                    WikiElement(
                        id = "elem_${elementIdCounter++}",
                        type = WikiElementType.PARAGRAPH,
                        originalText = sentence
                    )
                )
            }
        }

        return elementsList
    }

    private fun normalizeHttpsUrl(url: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://") -> "https://" + trimmed.removePrefix("http://")
            else -> trimmed
        }
    }

    suspend fun translateElement(
        context: Context,
        lang: String,
        targetLang: String,
        element: WikiElement
    ): String = withContext(Dispatchers.IO) {
        val isoSource = LanguageUtils.toIsoCode(lang)
        val isoTarget = LanguageUtils.toIsoCode(targetLang)
        val original = element.originalText.trim()
        if (original.isEmpty()) return@withContext ""
        if (isoSource == isoTarget) return@withContext original

        val key = memoryKey(isoSource, isoTarget, original)
        translationMemory[key]?.let { return@withContext it }

        if (original.matches(Regex("^[0-9.,\\-\\s+/*=!@#\\$%^&*()_+=\\[\\]]*$"))) {
            return@withContext original
        }

        // Free Google Translate endpoint only, retrying once if a request fails
        for (attempt in 0..1) {
            try {
                val translated = translateWithGoogle(isoSource, isoTarget, original)
                if (translated.isNotBlank()) {
                    saveToTranslationMemory(context, isoSource, isoTarget, original, translated)
                    return@withContext translated
                }
            } catch (e: Exception) {
                Log.w(TAG, "Google Translate attempt ${attempt + 1} failed", e)
            }
            if (attempt == 0) {
                delay(250)
            }
        }

        ""
    }

    private fun translateWithGoogle(sl: String, tl: String, text: String): String {
        val encodedText = URLEncoder.encode(text, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sl&tl=$tl&dt=t&q=$encodedText"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("Translate HTTP ${response.code}")
            }
            val bodyString = response.body?.string() ?: return ""
            val segments = JSONArray(bodyString).optJSONArray(0) ?: return ""
            val builder = StringBuilder()
            for (i in 0 until segments.length()) {
                val translatedPart = segments.optJSONArray(i)?.optString(0).orEmpty()
                builder.append(translatedPart)
            }
            return builder.toString().trim()
        }
    }
}

