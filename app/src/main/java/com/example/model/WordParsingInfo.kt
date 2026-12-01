package com.example.model

// Word breakdown structure (shown in the word sheet when a word is tapped).
// Moved here from BilingualFeedComponent so the ReaderViewModel can hold the
// selected word (rotation-safe) without depending on the UI package.
data class WordParsingInfo(
    val word: String,
    val translation: String,
    val partOfSpeech: String,
    val phonetic: String,
    val contextNotes: String
)
