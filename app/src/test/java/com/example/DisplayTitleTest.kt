package com.example

import com.example.util.DisplayTitle
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayTitleTest {

    @Test
    fun `drops the wikipedia language tag from an imported title`() {
        assertEquals(
            "Матч за звание чемпиона мира по шахматам 2026",
            DisplayTitle.clean("[WP:RU→AR] Матч за звание чемпиона мира по шахматам 2026")
        )
    }

    @Test
    fun `leaves a plain title alone`() {
        assertEquals("The Tortoise & The Hare", DisplayTitle.clean("The Tortoise & The Hare"))
    }

    @Test
    fun `only the leading tag goes, brackets inside the title stay`() {
        assertEquals("Notes [Draft] 2026", DisplayTitle.clean("[WP:ES→AR] Notes [Draft] 2026"))
    }

    @Test
    fun `a title that is only a tag becomes empty`() {
        assertEquals("", DisplayTitle.clean("[WP:RU→AR]"))
    }

    @Test
    fun `null and blank titles become empty`() {
        assertEquals("", DisplayTitle.clean(null))
        assertEquals("", DisplayTitle.clean("   "))
    }
}
