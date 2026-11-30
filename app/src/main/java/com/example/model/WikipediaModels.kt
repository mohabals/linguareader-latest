package com.example.model

import java.io.Serializable

enum class WikiElementType {
    TITLE,
    SUBTITLE,
    HEADING,
    PARAGRAPH,
    LIST_ITEM,
    TABLE_GRID,
    IMAGE_CAPTION,
    REFERENCE_CITATION
}

data class WikiElement(
    val id: String, // Unique identifier (e.g. "elem_0", "elem_1")
    val type: WikiElementType,
    val originalText: String,
    var translatedText: String = "",
    val metaValue: String = "" // Heading level ("h2", "h3"), image url, etc.
) : Serializable

data class WikipediaArticle(
    val title: String,
    val pageId: Long,
    val revId: Long,
    val lang: String,
    val targetLang: String,
    val elements: List<WikiElement>,
    val timestamp: Long = System.currentTimeMillis()
) : Serializable

data class WikipediaSearchSuggestion(
    val title: String,
    val snippet: String,
    val pageId: Long,
    val imageUrl: String? = null,
    val description: String? = null
) : Serializable
