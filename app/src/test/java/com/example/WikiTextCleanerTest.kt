package com.example

import com.example.util.LanguageUtils
import com.example.util.WikiTextCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WikiTextCleanerTest {

    @Test
    fun `isRtlLanguage returns true only for Arabic Hebrew Persian and Urdu`() {
        assertTrue(LanguageUtils.isRtlLanguage("ar"))
        assertTrue(LanguageUtils.isRtlLanguage("Arabic"))
        assertTrue(LanguageUtils.isRtlLanguage("he"))
        assertTrue(LanguageUtils.isRtlLanguage("iw"))
        assertTrue(LanguageUtils.isRtlLanguage("Hebrew"))
        assertTrue(LanguageUtils.isRtlLanguage("fa"))
        assertTrue(LanguageUtils.isRtlLanguage("Persian"))
        assertTrue(LanguageUtils.isRtlLanguage("Farsi"))
        assertTrue(LanguageUtils.isRtlLanguage("ur"))
        assertTrue(LanguageUtils.isRtlLanguage("Urdu"))

        assertFalse(LanguageUtils.isRtlLanguage("es"))
        assertFalse(LanguageUtils.isRtlLanguage("Spanish"))
        assertFalse(LanguageUtils.isRtlLanguage("en"))
        assertFalse(LanguageUtils.isRtlLanguage("English"))
        assertFalse(LanguageUtils.isRtlLanguage("fr"))
        assertFalse(LanguageUtils.isRtlLanguage("ru"))
        assertFalse(LanguageUtils.isRtlLanguage(""))
        assertFalse(LanguageUtils.isRtlLanguage(null))
    }

    @Test
    fun `cleanProse strips Arabic and IPA parentheticals from Spanish El Cairo sentence`() {
        val raw = "El Cairo (en árabe: القاهرة, al-Qāhiraⓘ; pronunciación: /el ˈkai̯.ɾo/) es la capital de Egipto."
        val cleaned = WikiTextCleaner.cleanProse(raw, "es")
        assertEquals("El Cairo es la capital de Egipto.", cleaned)
    }

    @Test
    fun `cleanProse strips nested parentheticals and stray brackets or colons`() {
        val raw = "El Cairo (en árabe: القاهرة (al-Qāhira)): es una ciudad importante (20 millones de habitantes)."
        val cleaned = WikiTextCleaner.cleanProse(raw, "es")
        assertEquals("El Cairo es una ciudad importante (20 millones de habitantes).", cleaned)

        val broken = "El Cairo e) es la capital: [1]"
        val cleanedBroken = WikiTextCleaner.cleanProse(broken, "es")
        assertEquals("El Cairo e es la capital", cleanedBroken)
    }

    @Test
    fun `cleanProse preserves legitimate parentheticals in non-Latin articles`() {
        val raw = "القاهرة (عاصمة مصر) هي أكبر مدينة (بالإنجليزية: Cairo)."
        val cleaned = WikiTextCleaner.cleanProse(raw, "ar")
        assertEquals("القاهرة (عاصمة مصر) هي أكبر مدينة.", cleaned)
    }
}
