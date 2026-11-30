package com.example

import com.example.util.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakCalculatorTest {

    @Test
    fun `currentStreak counts consecutive days ending today`() {
        val active = setOf("2026-11-28", "2026-11-29", "2026-11-30")
        assertEquals(3, StreakCalculator.currentStreak(active, "2026-11-30"))
    }

    @Test
    fun `currentStreak stops at a gap`() {
        val active = setOf("2026-11-28", "2026-11-30")
        assertEquals(1, StreakCalculator.currentStreak(active, "2026-11-30"))
    }

    @Test
    fun `currentStreak is zero when today has no activity`() {
        val active = setOf("2026-11-29")
        assertEquals(0, StreakCalculator.currentStreak(active, "2026-11-30"))
        assertEquals(0, StreakCalculator.currentStreak(emptySet(), "2026-11-30"))
    }

    @Test
    fun `currentStreak handles month boundaries`() {
        val active = setOf("2026-01-30", "2026-01-31", "2026-02-01")
        assertEquals(3, StreakCalculator.currentStreak(active, "2026-02-01"))
    }

    @Test
    fun `longestStreak finds the longest run anywhere`() {
        val active = setOf(
            "2026-01-01", "2026-01-02", "2026-01-03",
            "2026-01-10", "2026-01-11"
        )
        assertEquals(3, StreakCalculator.longestStreak(active))
        assertEquals(0, StreakCalculator.longestStreak(emptySet()))
        assertEquals(1, StreakCalculator.longestStreak(setOf("2026-05-09")))
    }

    @Test
    fun `malformed dates are ignored`() {
        val active = setOf("not-a-date", "2026-13-40", "2026-01-01")
        assertEquals(1, StreakCalculator.longestStreak(active))
        assertEquals(0, StreakCalculator.currentStreak(active, "2026-01-02"))
    }
}
