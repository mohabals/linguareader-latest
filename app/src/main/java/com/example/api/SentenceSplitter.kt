package com.example.api

/**
 * Splits text into reading cards. Breaks on sentence punctuation (. ! ? ; :)
 * and newlines, then caps any piece at MAX_WORDS words so one card never
 * grows into a wall of word chips.
 *
 * Abbreviations are protected: a period that belongs to a known abbreviation
 * (e.g. "Civ. Nat. Hist." — the abbreviated title of a book) is not a
 * sentence boundary, so "Nat." and "Hist." never become their own cards.
 * Without this, "The Civil and Natural History of Jamaica abreviado
 * Civ. Nat. Hist." split into "…Civ.", "Nat.", "Hist." as three cards.
 */
object SentenceSplitter {
    const val MAX_WORDS = 25
    private const val MIN_WORDS_BEFORE_COMMA_BREAK = 10

    private val BOUNDARY = Regex("(?<=[.!?؟۔;؛：:])\\s+|\\n+")

    /** Placeholder for an abbreviation's period while splitting. */
    private const val DOT_PLACEHOLDER = "\uE000"

    /**
     * Abbreviations whose trailing period is not a sentence end. Covers the
     * book/journal abbreviations seen in Wikipedia text (Nat., Hist., Civ.)
     * plus common English/Spanish titles, months, and academic shorthands.
     */
    private val ABBREVIATIONS = setOf(
        // Seen in the wild (Wikipedia book titles).
        "Civ", "Nat", "Hist",
        // Titles / honorifics.
        "Dr", "Dra", "Mr", "Mrs", "Ms", "Sr", "Sra", "Srta", "St", "Ste",
        "Prof", "Capt", "Lt", "Col", "Gen", "Sen", "Rep", "Gov",
        // Academic / reference.
        "No", "Vol", "vol", "pp", "pág", "Fig", "fig", "Eq", "eq", "ca",
        "approx", "aprox", "etc", "ej", "cap", "ed",
        "e.g", "i.e", "vs", "U.S", "U.K", "U.N", "Ph.D", "M.D", "B.C", "A.D",
        "Biol", "Chem", "Phys", "Math", "Geol", "Med", "Univ",
        // Months.
        "Jan", "Feb", "Mar", "Apr", "Jun", "Jul", "Aug", "Sep", "Sept",
        "Oct", "Nov", "Dec"
    )

    fun split(text: String): List<String> {
        // Protect each abbreviation's period so the boundary regex cannot
        // see it as a sentence end, split, then restore the periods.
        var protected = text
        for (abbr in ABBREVIATIONS) {
            protected = protected.replace(
                Regex("(?i)(?<=\\b${Regex.escape(abbr)})\\.(?=\\s|$)"),
                DOT_PLACEHOLDER
            )
        }
        return protected.split(BOUNDARY)
            .map { it.trim().replace(DOT_PLACEHOLDER, ".") }
            .filter { it.isNotEmpty() }
            .flatMap { capLength(it) }
    }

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
