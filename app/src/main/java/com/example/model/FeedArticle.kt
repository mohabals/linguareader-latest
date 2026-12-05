package com.example.model

import java.io.Serializable

/** Which source a "For you" feed card comes from (DS PR 14). */
enum class FeedSource {
    WIKIPEDIA,
    GLOBAL_VOICES,
    WIKISOURCE
}

/**
 * One card in the "For you" feed, from any of the three sources.
 * Wikipedia cards carry an image and a pageId; Global Voices and
 * Wikisource cards are text only (no third-party images) and carry the
 * original page URL instead. [id] is unique across sources and is the
 * dedupe key: "wiki:<pageId>" / "gv:<postId>" / "ws:<title>".
 */
data class FeedArticle(
    val id: String,
    val title: String,
    val excerpt: String,
    val source: FeedSource,
    val sourceLabel: String,
    val language: String,
    val imageUrl: String? = null,
    val pageId: Long = 0L,
    val url: String? = null,
    val author: String? = null,
    val description: String? = null
) : Serializable
