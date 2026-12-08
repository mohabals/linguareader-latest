package com.example

import com.example.api.SentenceSplitter
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The reading cards come from this splitter, so a wrong break shows up as a
 * mangled sentence in the reader. These cases pin the behaviour that the
 * reader, the feed and the backup round-trip all rely on.
 */
class SentenceSplitterTest {

    @Test
    fun `splits on sentence punctuation`() {
        assertEquals(
            listOf("Hello world.", "How are you?"),
            SentenceSplitter.split("Hello world. How are you?")
        )
    }

    @Test
    fun `keeps Arabic question marks with their sentence`() {
        assertEquals(
            listOf("مرحبا بك؟", "كيف حالك؟"),
            SentenceSplitter.split("مرحبا بك؟ كيف حالك؟")
        )
    }

    @Test
    fun `splits on newlines and drops blank pieces`() {
        assertEquals(listOf("One", "Two"), SentenceSplitter.split("One\nTwo"))
        assertEquals(emptyList<String>(), SentenceSplitter.split("   \n  "))
    }

    @Test
    fun `splits on semicolons and colons`() {
        assertEquals(listOf("a;", "b"), SentenceSplitter.split("a; b"))
    }

    @Test
    fun `caps a long sentence at the word limit`() {
        val words = (1..30).map { "w$it" }
        val pieces = SentenceSplitter.split(words.joinToString(" "))
        assertEquals(listOf(25, 5), pieces.map { it.split(" ").size })
        assertEquals("w25", pieces[0].split(" ").last())
        assertEquals("w26", pieces[1].split(" ").first())
    }

    @Test
    fun `prefers a comma break when the piece is too long`() {
        val words = (1..26).map { "w$it" }.toMutableList()
        words[10] = "w11,"
        val pieces = SentenceSplitter.split(words.joinToString(" "))
        assertEquals(11, pieces[0].split(" ").size)
        assertEquals("w11,", pieces[0].split(" ").last())
    }

    @Test
    fun `trims surrounding whitespace and keeps a single long word`() {
        assertEquals(listOf("padded"), SentenceSplitter.split("  padded  "))
        assertEquals(
            listOf("supercalifragilisticexpialidocious"),
            SentenceSplitter.split("supercalifragilisticexpialidocious")
        )
    }
}
