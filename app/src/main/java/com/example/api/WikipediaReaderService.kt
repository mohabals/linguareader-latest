package com.example.api

import android.content.Context
import android.util.Log
import com.example.model.WikiElement
import com.example.model.WikiElementType
import com.example.model.WikipediaArticle
import com.example.model.WikipediaSearchSuggestion
import com.example.util.LanguageUtils
import com.example.util.WikiTextCleaner
import kotlinx.coroutines.CancellationException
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
        .callTimeout(120, TimeUnit.SECONDS)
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

    /** "List of" style pages (and their localized equivalents) are not
     * real articles — drop them from the feed when the title matches. */
    private val LIST_PREFIXES = listOf(
        "List of ", "Lista de ", "Anexo:", "Liste von ", "Liste der ",
        "Liste de ", "Liste des ", "Lista di ", "Список", "قائمة", "一覧"
    )

    private fun isListPage(title: String): Boolean {
        val t = title.trim()
        return LIST_PREFIXES.any { t.startsWith(it, ignoreCase = true) }
    }

    /** One page from a query response (generator, pageids, or titles) into
     * a feed suggestion, or null when the page must not be shown:
     * disambiguation (pageprops flag, works in every language), a "List
     * of" style page, or an empty excerpt (no extract and no description).
     * The excerpt is the first 1-2 sentences (extracts) and falls back to
     * the short description. */
    private fun parsePageDetails(pageJson: JSONObject): WikipediaSearchSuggestion? {
        val title = pageJson.optString("title", "").ifBlank { return null }
        if (isListPage(title)) return null
        val pageProps = pageJson.optJSONObject("pageprops")
        if (pageProps != null && pageProps.has("disambiguation")) return null
        val pageId = pageJson.optLong("pageid", 0L)
        val rawThumb = pageJson.optJSONObject("thumbnail")?.optString("source")
        val imageUrl = rawThumb?.let { normalizeHttpsUrl(it) }
        val description = pageJson.optJSONObject("terms")
            ?.optJSONArray("description")
            ?.optString(0)
            .orEmpty()
        val extract = pageJson.optString("extract", "").trim()
        val excerpt = extract.ifBlank { description }.trim()
        if (excerpt.isBlank()) return null
        return WikipediaSearchSuggestion(
            title = title,
            snippet = excerpt,
            pageId = pageId,
            imageUrl = imageUrl,
            description = description
        )
    }

    /** Batch page details (thumbnail, description, 1-2 sentence extract,
     * disambiguation flag) for [pageIds] or [titles] (exactly one must be
     * non-empty). Returns only pages that pass parsePageDetails. */
    private suspend fun fetchPageDetails(
        isoLang: String,
        pageIds: List<Long> = emptyList(),
        titles: List<String> = emptyList()
    ): List<WikipediaSearchSuggestion> = withContext(Dispatchers.IO) {
        val selector = when {
            pageIds.isNotEmpty() -> "pageids=" + pageIds.joinToString("|")
            titles.isNotEmpty() -> "titles=" + titles.joinToString("|") {
                URLEncoder.encode(it.replace(' ', '_'), "UTF-8")
            }
            else -> return@withContext emptyList()
        }
        val url = "https://$isoLang.wikipedia.org/w/api.php?action=query" +
            "&prop=pageimages|pageterms|extracts|pageprops" +
            "&piprop=thumbnail&pithumbsize=160" +
            "&exintro&explaintext&exsentences=2&ppprop=disambiguation" +
            "&$selector&format=json&origin=*"
        try {
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val pagesObj = JSONObject(bodyString)
                    .optJSONObject("query")?.optJSONObject("pages")
                    ?: return@withContext emptyList()
                val results = mutableListOf<WikipediaSearchSuggestion>()
                val keys = pagesObj.keys()
                while (keys.hasNext()) {
                    val pageJson = pagesObj.getJSONObject(keys.next())
                    parsePageDetails(pageJson)?.let { results.add(it) }
                }
                results
            }
        } catch (e: Exception) {
            Log.w(TAG, "Page details fetch failed", e)
            emptyList()
        }
    }

    suspend fun searchWikipedia(
        lang: String,
        query: String,
        offset: Int = 0
    ): List<WikipediaSearchSuggestion> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val isoLang = LanguageUtils.toIsoCode(lang)
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://$isoLang.wikipedia.org/w/api.php?action=query" +
            "&generator=search&gsrsearch=$encodedQuery&gsrlimit=12&gsroffset=$offset" +
            "&prop=pageimages|pageterms|extracts|pageprops" +
            "&piprop=thumbnail&pithumbsize=160" +
            "&exintro&explaintext&exsentences=2&ppprop=disambiguation" +
            "&format=json&origin=*"

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext fallbackSearch(isoLang, query, offset)
                }
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val json = JSONObject(bodyString)
                val pagesObj = json.optJSONObject("query")?.optJSONObject("pages")
                    ?: return@withContext fallbackSearch(isoLang, query, offset)

                val results = mutableListOf<WikipediaSearchSuggestion>()
                val keys = pagesObj.keys()
                while (keys.hasNext()) {
                    val pageJson = pagesObj.getJSONObject(keys.next())
                    parsePageDetails(pageJson)?.let { results.add(it) }
                }
                results.sortedBy { it.title.length }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // A network failure is not "no results": let the caller report
            // that the search did not complete instead of an empty list.
            if (e is java.io.IOException) throw e
            Log.e(TAG, "Rich search failed, using fallback", e)
            fallbackSearch(isoLang, query, offset)
        }
    }

    /** Real most-read list (DS PR 15), cached per language. The Wikimedia
     * Pageviews API returns the day's most-read titles; [offset]/[limit]
     * slice that cached list so load-more pages through it. Falls back to
     * the old random-word search when the API fails. */
    private var trendingCacheLang: String? = null
    private var trendingCache: List<WikipediaSearchSuggestion> = emptyList()

    suspend fun getTrendingWikipediaArticles(
        lang: String,
        offset: Int = 0,
        limit: Int = 8
    ): List<WikipediaSearchSuggestion> = withContext(Dispatchers.IO) {
        val isoLang = LanguageUtils.toIsoCode(lang)
        val mostRead = fetchMostRead(isoLang)
        if (mostRead.isNotEmpty()) {
            val start = offset.coerceIn(0, mostRead.size)
            val end = (start + limit).coerceAtMost(mostRead.size)
            if (start < end) return@withContext mostRead.subList(start, end)
            return@withContext emptyList()
        }
        // Fallback: the old hardcoded random-word behaviour.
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
            if (e is CancellationException) throw e
            Log.e(TAG, "Failed to fetch trending articles", e)
            emptyList()
        }
    }

    /** Most-read articles for [isoLang] (cached). Fetches the titles from
     * the Pageviews API, then their details (thumbnail, extract,
     * disambiguation flag) in one batch. */
    private suspend fun fetchMostRead(isoLang: String): List<WikipediaSearchSuggestion> {
        if (trendingCacheLang == isoLang && trendingCache.isNotEmpty()) return trendingCache
        val titles = fetchMostReadTitles(isoLang)
        if (titles.isEmpty()) return emptyList()
        val details = fetchPageDetails(isoLang, titles = titles.take(25))
        trendingCacheLang = isoLang
        trendingCache = details
        return details
    }

    /** Most-read titles for [isoLang]. Tries yesterday, then the day
     * before. Skips Main_Page and non-article namespaces. */
    private fun fetchMostReadTitles(isoLang: String): List<String> {
        for (daysBack in listOf(1, 2)) {
            val (yyyy, mm, dd) = mostReadDate(daysBack)
            val url = "https://wikimedia.org/api/rest_v1/metrics/pageviews/top/" +
                "$isoLang.wikipedia/all-access/$yyyy/$mm/$dd"
            try {
                val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) continue
                    val body = response.body?.string() ?: continue
                    val articles = JSONObject(body)
                        .optJSONArray("items")?.optJSONObject(0)?.optJSONArray("articles")
                        ?: continue
                    val titles = mutableListOf<String>()
                    for (i in 0 until articles.length()) {
                        val article = articles.getJSONObject(i).optString("article", "")
                        if (article.isBlank()) continue
                        if (article == "Main_Page") continue
                        if (isSkippedMostReadNamespace(article)) continue
                        titles.add(article.replace('_', ' '))
                    }
                    if (titles.isNotEmpty()) return titles
                }
            } catch (e: Exception) {
                Log.w(TAG, "Most-read fetch failed for $isoLang ($yyyy-$mm-$dd)", e)
            }
        }
        return emptyList()
    }

    /** Namespaces that are not articles. The Pageviews "article" field uses
     * underscores, e.g. "Special:Search". */
    private fun isSkippedMostReadNamespace(article: String): Boolean {
        val prefixes = listOf(
            "Special:", "Wikipedia:", "File:", "Category:", "Template:",
            "Help:", "Portal:", "MediaWiki:", "Draft:", "User:", "Talk:",
            "Module:", "TimedText:", "Gadget:", "Book:", "Education_Program:"
        )
        return prefixes.any { article.startsWith(it) }
    }

    /** UTC date [daysBack] days ago, as (year, month, day) zero-padded. */
    private fun mostReadDate(daysBack: Int): Triple<String, String, String> {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.add(java.util.Calendar.DAY_OF_YEAR, -daysBack)
        val yyyy = cal.get(java.util.Calendar.YEAR).toString()
        val mm = "%02d".format(cal.get(java.util.Calendar.MONTH) + 1)
        val dd = "%02d".format(cal.get(java.util.Calendar.DAY_OF_MONTH))
        return Triple(yyyy, mm, dd)
    }

    private suspend fun fallbackSearch(
        lang: String,
        query: String,
        offset: Int = 0
    ): List<WikipediaSearchSuggestion> = withContext(Dispatchers.IO) {
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encodedQuery&srlimit=10&sroffset=$offset&format=json&origin=*"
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

                val pageIds = mutableListOf<Long>()
                for (i in 0 until searchArr.length()) {
                    val pageId = searchArr.getJSONObject(i).optLong("pageid", 0L)
                    if (pageId != 0L) pageIds.add(pageId)
                }
                // Enrich with extracts + disambiguation flag; if that fails,
                // fall back to the raw search snippets (list pages filtered,
                // empty excerpts dropped).
                val enriched = fetchPageDetails(lang, pageIds = pageIds)
                if (enriched.isNotEmpty()) return@withContext enriched
                val results = mutableListOf<WikipediaSearchSuggestion>()
                for (i in 0 until searchArr.length()) {
                    val item = searchArr.getJSONObject(i)
                    val title = item.optString("title", "Untitled")
                    if (isListPage(title)) continue
                    val cleanSnippet = androidx.core.text.HtmlCompat.fromHtml(
                        item.optString("snippet", ""),
                        androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY
                    ).toString().trim()
                    if (cleanSnippet.isBlank()) continue
                    results.add(
                        WikipediaSearchSuggestion(
                            title = title,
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
            if (e is CancellationException) throw e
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
        // No cap: Read Live shows the whole article.
        val maxSentences = Int.MAX_VALUE

        for (p in container.select("p")) {
            if (elementsList.size >= maxSentences) break
            val rawParagraph = p.text().replace(Regex("\\s+"), " ").trim()
            val paragraphText = WikiTextCleaner.cleanProse(rawParagraph, lang)
            if (paragraphText.length < 10 || !paragraphText.any { it.isLetter() }) continue

            val sentences = paragraphText
                .let { SentenceSplitter.split(it) }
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
