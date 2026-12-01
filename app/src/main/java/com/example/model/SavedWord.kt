package com.example.model

// A word saved from the word sheet (the "Save word" button). Stored in
// SharedPreferences by the ReaderViewModel; no database table needed.
data class SavedWord(
    val word: String,
    val translation: String,
    val partOfSpeech: String,
    val phonetic: String
)
