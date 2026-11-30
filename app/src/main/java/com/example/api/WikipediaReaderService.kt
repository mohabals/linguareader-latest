package com.example.api

import android.content.Context
import android.util.Log
import androidx.core.text.HtmlCompat
import com.example.BuildConfig
import com.example.model.WikiElement
import com.example.model.WikiElementType
import com.example.model.WikipediaArticle
import com.example.model.WikipediaSearchSuggestion
import com.example.util.LanguageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object WikipediaReaderService {
    private const val TAG = "WikiReaderService"
    private const val USER_AGENT = "BilingualReader/1.0 (Android; language-learning)"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val translationMemory = ConcurrentHashMap<String, String>()

    fun initTranslationMemory(context: Context) {
        try {
            val prefs = context.getSharedPreferences("wiki_translation_memory_v2", Context.MODE_PRIVATE)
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
            val prefs = context.getSharedPreferences("wiki_translation_memory_v2", Context.MODE_PRIVATE)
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
                    val cleanSnippet = HtmlCompat.fromHtml(
                        item.optString("snippet", ""),
                        HtmlCompat.FROM_HTML_MODE_LEGACY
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
            val cleanDisplayTitle = HtmlCompat.fromHtml(rawDisplayTitle, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()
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

        // Strip scripts, styles, edit links, navboxes, and empty clutter
        container.select(
            ".mw-empty-elt, .mw-editsection, table.ambox, .navbox, .metadata, style, script, noscript, iframe, object, embed, .noprint, .sistersitebox"
        ).remove()

        var elementIdCounter = 0

        for (el in container.children()) {
            val textValue = el.text().trim()
            val tagName = el.tagName().lowercase()

            when {
                tagName in listOf("h1", "h2", "h3", "h4", "h5", "h6") -> {
                    if (textValue.isNotEmpty()) {
                        elementsList.add(
                            WikiElement(
                                id = "elem_${elementIdCounter++}",
                                type = WikiElementType.HEADING,
                                originalText = textValue,
                                metaValue = tagName
                            )
                        )
                    }
                }
                tagName == "p" -> {
                    if (textValue.length > 5) {
                        elementsList.add(
                            WikiElement(
                                id = "elem_${elementIdCounter++}",
                                type = WikiElementType.PARAGRAPH,
                                originalText = sanitizeInlineHtml(el.html().trim())
                            )
                        )
                    }
                }
                tagName == "ul" || tagName == "ol" -> {
                    for (li in el.select("li")) {
                        val liText = li.text().trim()
                        if (liText.isNotEmpty()) {
                            elementsList.add(
                                WikiElement(
                                    id = "elem_${elementIdCounter++}",
                                    type = WikiElementType.LIST_ITEM,
                                    originalText = sanitizeInlineHtml(li.html().trim())
                                )
                            )
                        }
                    }
                }
                tagName == "table" -> {
                    val tableBuilder = StringBuilder()
                    for (row in el.select("tr").take(14)) {
                        val colsList = row.select("td, th").map { it.text().trim() }.filter { it.isNotEmpty() }
                        if (colsList.isNotEmpty()) {
                            tableBuilder.append(colsList.joinToString(" | ")).append("\n")
                        }
                    }
                    val tableContent = tableBuilder.toString().trim()
                    if (tableContent.isNotEmpty()) {
                        elementsList.add(
                            WikiElement(
                                id = "elem_${elementIdCounter++}",
                                type = WikiElementType.TABLE_GRID,
                                originalText = tableContent
                            )
                        )
                    }
                }
                tagName == "div" && (el.hasClass("reflist") || el.hasClass("references")) -> {
                    for ((idx, ref) in el.select("li").take(15).withIndex()) {
                        val refText = ref.text().trim()
                        if (refText.isNotEmpty()) {
                            elementsList.add(
                                WikiElement(
                                    id = "elem_${elementIdCounter++}",
                                    type = WikiElementType.REFERENCE_CITATION,
                                    originalText = "[${idx + 1}] $refText"
                                )
                            )
                        }
                    }
                }
                else -> {
                    val img = el.selectFirst("img")
                    if (img != null) {
                        val src = img.absUrl("src").ifEmpty { img.attr("src") }
                        val finalSrc = normalizeHttpsUrl(src)
                        val caption = el.selectFirst("figcaption, .thumbcaption")?.text()?.trim()
                            ?: img.attr("alt").orEmpty()

                        if (finalSrc.startsWith("https://")) {
                            elementsList.add(
                                WikiElement(
                                    id = "elem_${elementIdCounter++}",
                                    type = WikiElementType.IMAGE_CAPTION,
                                    originalText = caption,
                                    metaValue = finalSrc
                                )
                            )
                        }
                    }
                }
            }
        }

        if (elementsList.isEmpty()) {
            for (p in doc.select("p")) {
                if (p.text().trim().length > 10) {
                    elementsList.add(
                        WikiElement(
                            id = "elem_${elementIdCounter++}",
                            type = WikiElementType.PARAGRAPH,
                            originalText = sanitizeInlineHtml(p.html().trim())
                        )
                    )
                }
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

    private fun sanitizeInlineHtml(rawHtml: String): String {
        val safelist = org.jsoup.safety.Safelist.basic()
            .addAttributes("a", "href", "title")
            .addTags("sup", "sub", "code")
        return Jsoup.clean(rawHtml, safelist)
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

        val apiKey = BuildConfig.GEMINI_API_KEY
        val hasGeminiKey = apiKey.isNotEmpty() && !apiKey.contains("GEMINI_API_KEY")

        if (hasGeminiKey) {
            try {
                val translation = translateWithGemini(apiKey, isoSource, isoTarget, original)
                if (translation.isNotEmpty() && !translation.startsWith("Error")) {
                    saveToTranslationMemory(context, isoSource, isoTarget, original, translation)
                    return@withContext translation
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gemini translation failed (${e::class.java.simpleName}), falling back")
            }
        }

        try {
            val fallback = translateWithGoogle(isoSource, isoTarget, original)
            if (fallback.isNotEmpty()) {
                saveToTranslationMemory(context, isoSource, isoTarget, original, fallback)
                return@withContext fallback
            }
        } catch (e: Exception) {
            Log.e(TAG, "Google Translate fallback failed", e)
        }

        original
    }

    private fun translateWithGemini(apiKey: String, sl: String, tl: String, text: String): String {
        val systemInstructionText = """
            You are a professional bilingual e-book translator. Translate the input from language code [$sl] to [$tl].
            Rules:
            - Translate ONLY human-readable text.
            - Preserve HTML tags (such as <b>, <i>, <a>, <sup>, <code>) accurately.
            - Preserve numbers, chemical formulas, names, scientific notation, and URLs untouched.
            - Never summarize, omit text, or add commentary. Return ONLY the translated text.
        """.trimIndent()

        val requestBodyJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", text)
                        })
                    })
                })
            })
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().apply {
                        put("text", systemInstructionText)
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.1)
            })
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = requestBodyJson.toString().toRequestBody(mediaType)
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        val request = Request.Builder().url(url).post(body).build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw Exception("HTTP ${response.code}")
            val resStr = response.body?.string() ?: ""
            return JSONObject(resStr)
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()
                .orEmpty()
        }
    }

    private fun translateWithGoogle(sl: String, tl: String, text: String): String {
        val plainOrClean = if (text.contains("<a ") || text.contains("<b>") || text.contains("<i>")) {
            text
        } else {
            text
        }
        val encodedText = URLEncoder.encode(plainOrClean, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sl&tl=$tl&dt=t&q=$encodedText"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return ""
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
