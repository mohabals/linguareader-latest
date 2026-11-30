package com.example.util

object WikiTextCleaner {
    private val ipaChars = setOf(
        'ˈ', 'ˌ', 'ː', 'ˑ', 'ʔ', 'ʕ', 'ⓘ',
        'ʰ', 'ʲ', 'ʷ', 'ˤ', 'ˠ', '˞', '\u032F', '\u0361', '\u035C', '\u0329'
    )

    private val bidiControlChars = Regex("[\u200B\u200E\u200F\u202A-\u202E\u2066-\u2069\uFEFF]")
    private val slashIpaInText = Regex("""/(?=[^/\s]*[\u0250-\u02AFˈˌːʔʕθðŋ])[^/\s]+/""")

    private fun isLatinLetter(ch: Char): Boolean {
        return ch in 'A'..'Z' ||
            ch in 'a'..'z' ||
            ch in '\u00C0'..'\u024F' ||
            ch in '\u1E00'..'\u1EFF'
    }

    private fun isIpaChar(ch: Char): Boolean {
        return ch in '\u0250'..'\u02AF' || ch in ipaChars
    }

    private fun isSameNonLatinScript(ch: Char, isoLang: String): Boolean {
        return when (isoLang) {
            "ar", "fa", "ur" -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' ||
                ch in '\u08A0'..'\u08FF' || ch in '\uFB50'..'\uFDFF' || ch in '\uFE70'..'\uFEFF'
            "he", "iw" -> ch in '\u0590'..'\u05FF'
            "ru", "uk", "bg" -> ch in '\u0400'..'\u04FF' || ch in '\u0500'..'\u052F'
            "ja" -> ch in '\u3040'..'\u30FF' || ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF'
            "ko" -> ch in '\uAC00'..'\uD7AF' || ch in '\u1100'..'\u11FF' || ch in '\u3130'..'\u318F'
            "zh" -> ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF'
            "el" -> ch in '\u0370'..'\u03FF'
            else -> false
        }
    }

    private fun isNonLatinArticle(isoLang: String): Boolean {
        return isoLang in setOf("ar", "fa", "ur", "he", "iw", "ru", "uk", "bg", "ja", "ko", "zh", "el", "hi", "th")
    }

    private fun shouldStripParenthetical(inner: String, isoLang: String): Boolean {
        val trimmed = inner.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.none { it.isLetterOrDigit() } || trimmed.endsWith(":")) return true
        if (trimmed.any { isIpaChar(it) }) return true

        val nonLatinArticle = isNonLatinArticle(isoLang)
        val hasForeignNonLatin = trimmed.any { ch ->
            ch.isLetter() && !isLatinLetter(ch) && (!nonLatinArticle || !isSameNonLatinScript(ch, isoLang))
        }
        if (hasForeignNonLatin) return true

        if (nonLatinArticle && trimmed.contains(":") && trimmed.any { isLatinLetter(it) }) {
            return true
        }

        if (Regex("""/[^/\s]{2,}/""").containsMatchIn(trimmed) &&
            (trimmed.contains("pron", ignoreCase = true) ||
                trimmed.contains("afi", ignoreCase = true) ||
                trimmed.contains("ipa", ignoreCase = true) ||
                trimmed.startsWith("/"))
        ) {
            return true
        }

        return false
    }

    private fun stripPronunciationParentheticals(input: String, isoLang: String): String {
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            if (input[i] == '(') {
                var depth = 1
                var j = i + 1
                while (j < input.length && depth > 0) {
                    when (input[j]) {
                        '(' -> depth++
                        ')' -> depth--
                    }
                    j++
                }
                if (depth == 0) {
                    val inner = input.substring(i + 1, j - 1)
                    if (shouldStripParenthetical(inner, isoLang)) {
                        // Trim any dangling colon immediately before the removed group
                        while (out.isNotEmpty() && out.last() == ' ') {
                            out.deleteCharAt(out.length - 1)
                        }
                        if (out.isNotEmpty() && out.last() == ':') {
                            out.deleteCharAt(out.length - 1)
                        }
                        out.append(' ')
                        // Skip any stray colon immediately after the removed group
                        var next = j
                        while (next < input.length && input[next] == ' ') {
                            next++
                        }
                        if (next < input.length && input[next] == ':') {
                            j = next + 1
                        }
                        i = j
                        continue
                    } else {
                        out.append(input, i, j)
                        i = j
                        continue
                    }
                }
            }
            out.append(input[i])
            i++
        }
        return out.toString()
    }

    private fun removeUnmatchedBrackets(input: String, open: Char, close: Char): String {
        val keep = BooleanArray(input.length) { true }
        val openStack = ArrayDeque<Int>()
        for (i in input.indices) {
            when (input[i]) {
                open -> openStack.addLast(i)
                close -> {
                    if (openStack.isEmpty()) {
                        keep[i] = false
                    } else {
                        openStack.removeLast()
                    }
                }
            }
        }
        while (openStack.isNotEmpty()) {
            keep[openStack.removeLast()] = false
        }
        val out = StringBuilder(input.length)
        for (i in input.indices) {
            if (keep[i]) out.append(input[i])
        }
        return out.toString()
    }

    fun cleanProse(raw: String, sourceLang: String): String {
        if (raw.isBlank()) return ""
        val isoLang = LanguageUtils.toIsoCode(sourceLang)

        var text = raw.replace(bidiControlChars, "")
            .replace("\u24D8", "") // ⓘ
            .replace("🔊", "")
            .replace("\u00A0", " ")

        // Strip empty, citation, or IPA square brackets like [1], [nota 1], [ælˈqɑːhɪrɑ]
        text = text.replace(Regex("""\[(?:\s*|\d+|[a-zA-Z]|nota\s*\d+|[^\]]*[\u0250-\u02AFˈˌːʔʕθðŋ][^\]]*)\]"""), " ")

        // Strip parenthetical pronunciation/transliteration groups
        text = stripPronunciationParentheticals(text, isoLang)

        // Strip any remaining inline slash IPA tokens
        text = text.replace(slashIpaInText, " ")

        // Strip stray/unmatched brackets
        text = removeUnmatchedBrackets(text, '(', ')')
        text = removeUnmatchedBrackets(text, '[', ']')

        // Clean stray colons and broken punctuation
        text = text.replace(Regex("""\(\s*[,.;:]*\s*\)"""), " ")
            .replace(Regex("""\s*:\s*(?=[,.;!?]|$)"""), "")
            .replace(Regex("""(?<=^|\s):+(?=\s|$)"""), " ")
            .replace(Regex("""\s+([,.;!?])"""), "$1")
            .replace(Regex("""([,;])\s*([,;])+"""), "$1")
            .replace(Regex("""^\s*[,.;:!?]+\s*"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()

        return text
    }
}
