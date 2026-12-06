package com.example.api

import android.util.Log
import com.example.model.FeedArticle
import com.example.model.FeedSource
import com.example.model.WikiElement
import com.example.model.WikiElementType
import com.example.model.WikipediaArticle
import com.example.util.LanguageUtils
import com.example.util.WikiTextCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Extra "For you" feed sources (DS PR 14): Global Voices (WordPress REST
 * API, CC BY) and Wikisource (MediaWiki API, CC BY-SA). Both are fetched in
 * the profile target language. A source that has no site for a language, or
 * that fails for any reason, is skipped (empty list) so the other sources
 * still show. Global Voices cards are text only — no third-party images.
 * Full article text is parsed into [WikipediaArticle] sentences so the
 * existing reader can open it and translate it, exactly like Wikipedia.
 */
object FeedSourcesService {
    private const val TAG = "FeedSourcesService"
    private const val USER_AGENT = "BilingualReader/1.0 (Android; language-learning)"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        // Total call timeout: a dead network must fail a page within
        // ~15s instead of hanging on connect/read for 30-45s per
        // attempt (loadMoreFeed retries the rotation up to 3 times, so
        // without this a user with no signal stares at a bottom spinner
        // for a minute or more instead of getting Retry).
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Global Voices language editions. A language not listed here has no
     * Global Voices site, so that source is skipped for it. */
    private val GLOBAL_VOICES_SITES = mapOf(
        "en" to "globalvoices.org",
        "es" to "es.globalvoices.org",
        "fr" to "fr.globalvoices.org",
        "pt" to "pt.globalvoices.org",
        "ar" to "ar.globalvoices.org",
        "ru" to "ru.globalvoices.org",
        "de" to "de.globalvoices.org",
        "it" to "it.globalvoices.org",
        "ja" to "ja.globalvoices.org",
        "zh" to "zh.globalvoices.org"
    )

    private fun stripHtml(html: String): String {
        if (html.isBlank()) return ""
        return Jsoup.parse(html).text().replace(Regex("\\s+"), " ").trim()
    }

    private fun getJson(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw Exception("HTTP ${response.code} for $url")
            return response.body?.string() ?: throw Exception("Empty response for $url")
        }
    }

    /**
     * Recent Global Voices posts in [lang] (query null/blank), or posts
     * matching [query] (a topic chip). [page] is the WordPress page number
     * (1-based) so load-more can page forward. Returns an empty list when
     * the language has no Global Voices site or the request fails.
     */
    suspend fun fetchGlobalVoicesArticles(
        lang: String,
        query: String?,
        page: Int = 1
    ): List<FeedArticle> =
        withContext(Dispatchers.IO) {
            val isoLang = LanguageUtils.toIsoCode(lang)
            val site = GLOBAL_VOICES_SITES[isoLang] ?: return@withContext emptyList()
            try {
                val base = "https://$site/wp-json/wp/v2/posts?per_page=8&page=$page" +
                    "&_fields=id,title,excerpt,link&_embed=author"
                val url = if (query.isNullOrBlank()) {
                    "$base&orderby=date&order=desc"
                } else {
                    "$base&search=${URLEncoder.encode(query.trim(), "UTF-8")}"
                }
                val arr = JSONArray(getJson(url))
                val results = mutableListOf<FeedArticle>()
                for (i in 0 until arr.length()) {
                    val post = arr.getJSONObject(i)
                    val id = post.optLong("id", 0L)
                    if (id == 0L) continue
                    val title = stripHtml(post.optJSONObject("title")?.optString("rendered").orEmpty())
                        .ifBlank { continue }
                    val excerpt = stripHtml(post.optJSONObject("excerpt")?.optString("rendered").orEmpty())
                        .take(200).trim()
                    val link = post.optString("link", "").ifBlank { null }
                    var author: String? = null
                    try {
                        val embedded = post.optJSONObject("_embedded")
                            ?.optJSONArray("author")
                        if (embedded != null && embedded.length() > 0) {
                            author = embedded.getJSONObject(0).optString("name", "").ifBlank { null }
                        }
                    } catch (_: Exception) {
                        author = null
                    }
                    results.add(
                        FeedArticle(
                            id = "gv:$id",
                            title = title,
                            excerpt = excerpt,
                            source = FeedSource.GLOBAL_VOICES,
                            sourceLabel = "Global Voices",
                            language = isoLang,
                            imageUrl = null,
                            pageId = id,
                            url = link,
                            author = author
                        )
                    )
                }
                results
            } catch (e: Exception) {
                Log.w(TAG, "Global Voices fetch failed for $isoLang", e)
                emptyList()
            }
        }

    /**
     * Wikisource works in [lang] matching [query] (a topic chip, or an
     * interest for "All"). [offset] is the search offset (sroffset) so
     * load-more can page forward. Returns an empty list when the query is
     * blank, the language has no Wikisource, or the request fails.
     */
    suspend fun fetchWikisourceArticles(
        lang: String,
        query: String,
        offset: Int = 0
    ): List<FeedArticle> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            val isoLang = LanguageUtils.toIsoCode(lang)
            try {
                val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
                val url = "https://$isoLang.wikisource.org/w/api.php?action=query" +
                    "&list=search&srsearch=$encodedQuery&srlimit=10&sroffset=$offset&format=json&origin=*"
                val searchArr = JSONObject(getJson(url))
                    .optJSONObject("query")
                    ?.optJSONArray("search")
                    ?: return@withContext emptyList()
                val results = mutableListOf<FeedArticle>()
                for (i in 0 until searchArr.length()) {
                    val item = searchArr.getJSONObject(i)
                    val title = item.optString("title", "").ifBlank { continue }
                    val pageId = item.optLong("pageid", 0L)
                    val excerpt = stripHtml(item.optString("snippet", "")).take(200).trim()
                    val pageUrl = "https://$isoLang.wikisource.org/wiki/" +
                        URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                    results.add(
                        FeedArticle(
                            id = "ws:$title",
                            title = title,
                            excerpt = excerpt,
                            source = FeedSource.WIKISOURCE,
                            sourceLabel = "Wikisource",
                            language = isoLang,
                            imageUrl = null,
                            pageId = pageId,
                            url = pageUrl
                        )
                    )
                }
                results
            } catch (e: Exception) {
                Log.w(TAG, "Wikisource fetch failed for $isoLang", e)
                emptyList()
            }
        }

    /**
     * Full text of a feed article, parsed into [WikipediaArticle] sentences
     * so the existing reader can open and translate it. Wikipedia delegates
     * to the Wikipedia service; Global Voices reads the post's rendered
     * content; Wikisource uses the MediaWiki parse API. Throws on failure
     * (the caller shows an error).
     */
    suspend fun fetchFeedArticleContent(article: FeedArticle, targetLang: String): WikipediaArticle =
        withContext(Dispatchers.IO) {
            val isoSource = LanguageUtils.toIsoCode(article.language)
            val isoTarget = LanguageUtils.toIsoCode(targetLang)
            when (article.source) {
                FeedSource.WIKIPEDIA -> WikipediaReaderService.fetchAndParseArticle(
                    isoSource, isoTarget, article.title
                )

                FeedSource.GLOBAL_VOICES -> {
                    val postId = article.id.removePrefix("gv:").toLongOrNull()
                        ?: throw Exception("Bad Global Voices id ${article.id}")
                    val site = GLOBAL_VOICES_SITES[isoSource]
                        ?: throw Exception("No Global Voices site for $isoSource")
                    val url = "https://$site/wp-json/wp/v2/posts/$postId" +
                        "?_fields=title,content,link"
                    val post = JSONObject(getJson(url))
                    val title = stripHtml(post.optJSONObject("title")?.optString("rendered").orEmpty())
                        .ifBlank { article.title }
                    val html = post.optJSONObject("content")?.optString("rendered").orEmpty()
                    val elements = parseHtmlToWikiElements(html, isoSource)
                    WikipediaArticle(
                        title = title,
                        pageId = postId,
                        revId = 1L,
                        lang = isoSource,
                        targetLang = isoTarget,
                        elements = elements
                    )
                }

                FeedSource.WIKISOURCE -> {
                    val encodedTitle = URLEncoder.encode(article.title, "UTF-8")
                    val url = "https://$isoSource.wikisource.org/w/api.php?action=parse" +
                        "&page=$encodedTitle&prop=text&format=json&origin=*&redirects=true"
                    val json = JSONObject(getJson(url))
                    if (json.has("error")) {
                        val info = json.optJSONObject("error")?.optString("info") ?: "Article not found"
                        throw Exception(info)
                    }
                    val parseObj = json.optJSONObject("parse")
                        ?: throw Exception("Unable to load article '${article.title}'")
                    val title = stripHtml(parseObj.optString("displaytitle", article.title))
                        .ifBlank { article.title }
                    val pageId = parseObj.optLong("pageid", article.pageId)
                    val revId = parseObj.optLong("revid", 1L)
                    val html = parseObj.optJSONObject("text")?.optString("*", "").orEmpty()
                    val elements = parseHtmlToWikiElements(html, isoSource)
                    WikipediaArticle(
                        title = title,
                        pageId = pageId,
                        revId = revId,
                        lang = isoSource,
                        targetLang = isoTarget,
                        elements = elements
                    )
                }
            }
        }

    /** Article HTML (MediaWiki or WordPress) into reading sentences.
     * NOTE: bare <table> is NOT removed. Wikisource proofread pages wrap
     * the whole article body in a table (prp-pages-output), so removing
     * tables deletes the article — that is why a Wikisource page opened
     * with "No readable sentences found". Only metadata/navigation tables
     * are removed, by class. If no <p> yields a sentence, the visible
     * body text is used instead, so verse/list pages still open. */
    private fun parseHtmlToWikiElements(html: String, lang: String): List<WikiElement> {
        val elementsList = mutableListOf<WikiElement>()
        if (html.isBlank()) return elementsList

        val doc = Jsoup.parse(html)
        doc.select(
            "script, style, noscript, iframe, object, embed, audio, video, " +
                "figure, .thumb, .gallery, table.infobox, table.navbox, " +
                "table.toc, table.metadata, table.ambox, table.tmbox, " +
                "table.ombox, table.sidebar, .infobox, .navbox, .toc, " +
                "#toc, sup.reference, .reference, .noprint, .mw-references-wrap, " +
                ".reflist, .references, .hatnote, .ambox, .ombox, .tmbox"
        ).remove()

        var elementIdCounter = 0
        fun addSentencesFromText(rawText: String) {
            val paragraphText = WikiTextCleaner.cleanProse(
                rawText.replace(Regex("\\s+"), " ").trim(), lang
            )
            if (paragraphText.length < 10 || !paragraphText.any { it.isLetter() }) return

            val sentences = paragraphText
                .let { SentenceSplitter.split(it) }
                .map { WikiTextCleaner.cleanProse(it, lang) }
                .filter { it.length > 3 && it.any { ch -> ch.isLetter() } }

            for (sentence in sentences) {
                elementsList.add(
                    WikiElement(
                        id = "elem_${elementIdCounter++}",
                        type = WikiElementType.PARAGRAPH,
                        originalText = sentence
                    )
                )
            }
        }

        for (p in doc.select("p")) {
            addSentencesFromText(p.text())
        }

        // Fallback: some pages keep their prose outside <p> (verse, lists,
        // plain divs). If no sentence was found, use all visible body text.
        if (elementsList.isEmpty()) {
            val bodyText = doc.body()?.wholeText().orEmpty()
            for (chunk in bodyText.split(Regex("\\n\\s*\\n"))) {
                addSentencesFromText(chunk)
            }
            if (elementsList.isEmpty()) {
                addSentencesFromText(bodyText)
            }
        }

        return elementsList
    }
}
