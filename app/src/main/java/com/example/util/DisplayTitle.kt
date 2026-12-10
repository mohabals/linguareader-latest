package com.example.util

/**
 * Wikipedia imports store their language pair inside the title, as
 * "[WP:RU->AR] Article title". The stored title is the key the import uses, so it
 * stays in the database untouched; this is only about what the reader is shown.
 */
object DisplayTitle {

    /** Matches a leading Wikipedia language tag, e.g. "[WP:RU->AR] ". */
    private val LANGUAGE_TAG = Regex("^\\s*\\[WP:[^\\]]*\\]\\s*")

    /** The title as a reader should see it: no language tag, no stray spaces. */
    fun clean(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.replace(LANGUAGE_TAG, "").trim()
    }
}
