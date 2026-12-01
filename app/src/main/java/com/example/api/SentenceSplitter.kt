package com.example.api

/**
 * Splits text into reading cards. Breaks on sentence punctuation (. ! ? ; :)
 * and newlines, then caps any piece at MAX_WORDS words so one card never
 * grows into a wall of word chips.
 */
object SentenceSplitter {
    const val MAX_WORDS = 25
    private const val MIN_WORDS_BEFORE_COMMA_BREAK = 10

    private val BOUNDARY = Regex("(?<=[.!?؟۔;؛：:])\\s+|\\n+")

    fun split(text: String): List<String> =
        text.split(BOUNDARY)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .flatMap { capLength(it) }

    fun capLength(piece: String, maxWords: Int = MAX_WORDS): List<String> {
        val words = piece.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= maxWords) return listOf(piece.trim())
        val out = mutableListOf<String>()
        var start = 0
        while (words.size - start > maxWords) {
            var end = start + maxWords
            for (i in (start + maxWords - 1) downTo (start + MIN_WORDS_BEFORE_COMMA_BREAK)) {
                val w = words[i]
                if (w.endsWith(",") || w.endsWith("،") || w.endsWith("，")) {
                    end = i + 1
                    break
                }
            }
            out.add(words.subList(start, end).joinToString(" "))
            start = end
        }
        if (start < words.size) out.add(words.subList(start, words.size).joinToString(" "))
        return out
    }
}
