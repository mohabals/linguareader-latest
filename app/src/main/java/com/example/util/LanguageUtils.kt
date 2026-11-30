package com.example.util

object LanguageUtils {
    data class SupportedLanguage(
        val isoCode: String,
        val displayName: String,
        val badgeLabel: String
    )

    val supportedLanguages = listOf(
        SupportedLanguage("en", "English", "English"),
        SupportedLanguage("es", "Spanish", "Spanish"),
        SupportedLanguage("de", "German", "German"),
        SupportedLanguage("fr", "French", "French"),
        SupportedLanguage("it", "Italian", "Italian"),
        SupportedLanguage("pt", "Portuguese", "Portuguese"),
        SupportedLanguage("ru", "Russian", "Russian"),
        SupportedLanguage("ar", "Arabic", "Arabic"),
        SupportedLanguage("ja", "Japanese", "Japanese"),
        SupportedLanguage("ko", "Korean", "Korean"),
        SupportedLanguage("zh", "Chinese", "Chinese"),
        SupportedLanguage("tr", "Turkish", "Turkish"),
        SupportedLanguage("nl", "Dutch", "Dutch")
    )

    fun toIsoCode(nameOrCode: String?): String {
        val normalized = nameOrCode?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return "en"
        // A known ISO code wins first ("es", "pt-BR", "fa", ...). The old code
        // returned any 2-5 letter string verbatim, so "farsi" -> "farsi",
        // "urdu" -> "urdu" and "eng" -> "eng", which are not valid codes and
        // broke Wikipedia/Translate URLs and RTL detection.
        val code = normalized.substringBefore('-')
        val knownCodes = supportedLanguages.map { it.isoCode } + listOf("he", "fa", "ur", "iw")
        if (code in knownCodes) return code
        return when {
            normalized.contains("english") -> "en"
            normalized.contains("spanish") || normalized.contains("español") -> "es"
            normalized.contains("german") || normalized.contains("deutsch") -> "de"
            normalized.contains("french") || normalized.contains("français") -> "fr"
            normalized.contains("italian") || normalized.contains("italiano") -> "it"
            normalized.contains("portuguese") || normalized.contains("português") -> "pt"
            normalized.contains("russian") || normalized.contains("русский") -> "ru"
            normalized.contains("arabic") || normalized.contains("العربية") -> "ar"
            normalized.contains("hebrew") || normalized.contains("עברית") -> "he"
            normalized.contains("persian") || normalized.contains("farsi") || normalized.contains("فارسی") -> "fa"
            normalized.contains("urdu") || normalized.contains("اردو") -> "ur"
            normalized.contains("japanese") || normalized.contains("日本語") -> "ja"
            normalized.contains("korean") || normalized.contains("한국어") -> "ko"
            normalized.contains("chinese") || normalized.contains("mandarin") -> "zh"
            normalized.contains("turkish") || normalized.contains("türkçe") -> "tr"
            normalized.contains("dutch") || normalized.contains("nederlands") -> "nl"
            else -> "en"
        }
    }

    fun isRtlLanguage(nameOrCode: String?): Boolean {
        val normalized = nameOrCode?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return false
        val iso = toIsoCode(normalized)
        return iso == "ar" || iso == "he" || iso == "iw" || iso == "fa" || iso == "pes" || iso == "ur"
    }

    fun toDisplayName(nameOrCode: String?): String {
        val iso = toIsoCode(nameOrCode)
        return supportedLanguages.firstOrNull { it.isoCode == iso }?.displayName
            ?: nameOrCode?.takeIf { it.isNotBlank() }
            ?: "English"
    }
}
