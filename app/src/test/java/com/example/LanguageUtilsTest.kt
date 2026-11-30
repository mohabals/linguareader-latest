package com.example

import com.example.util.LanguageUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageUtilsTest {

    @Test
    fun `toIsoCode maps language names to ISO codes`() {
        assertEquals("fa", LanguageUtils.toIsoCode("farsi"))
        assertEquals("fa", LanguageUtils.toIsoCode("Farsi"))
        assertEquals("fa", LanguageUtils.toIsoCode("Persian"))
        assertEquals("ur", LanguageUtils.toIsoCode("urdu"))
        assertEquals("ur", LanguageUtils.toIsoCode("Urdu"))
        assertEquals("de", LanguageUtils.toIsoCode("German"))
        assertEquals("es", LanguageUtils.toIsoCode("Spanish"))
    }

    @Test
    fun `toIsoCode keeps valid ISO codes and rejects invalid ones`() {
        assertEquals("es", LanguageUtils.toIsoCode("es"))
        assertEquals("pt", LanguageUtils.toIsoCode("pt-BR"))
        assertEquals("zh", LanguageUtils.toIsoCode("zh-Hans"))
        assertEquals("iw", LanguageUtils.toIsoCode("iw"))
        // "eng" is not a valid ISO 639-1 code; it used to pass through
        // verbatim and break Wikipedia/Translate URLs.
        assertEquals("en", LanguageUtils.toIsoCode("eng"))
        assertEquals("en", LanguageUtils.toIsoCode("xx"))
        assertEquals("en", LanguageUtils.toIsoCode(""))
        assertEquals("en", LanguageUtils.toIsoCode(null))
    }
}
