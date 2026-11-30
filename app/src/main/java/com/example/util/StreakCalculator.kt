package com.example.util

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure streak math over activity-log dates ("yyyy-MM-dd").
 *
 * Kept dependency-free (no Android APIs, no java.time so it stays safe on
 * minSdk 24) so it is unit-testable on the JVM. All date arithmetic runs in
 * UTC so parsing and formatting round-trip exactly.
 */
object StreakCalculator {

    /** Consecutive days with at least one sentence read, ending on [today]. */
    fun currentStreak(activeDates: Set<String>, today: String): Int {
        val todayDay = parseDay(today) ?: return 0
        var streak = 0
        var day = todayDay
        while (formatDay(day) in activeDates) {
            streak++
            day--
        }
        return streak
    }

    /** Longest run of consecutive active days anywhere in [activeDates]. */
    fun longestStreak(activeDates: Set<String>): Int {
        val days = activeDates.mapNotNull { parseDay(it) }.toSortedSet()
        var best = 0
        var run = 0
        var prev: Long? = null
        for (day in days) {
            run = if (prev != null && day == prev + 1) run + 1 else 1
            if (run > best) best = run
            prev = day
        }
        return best
    }

    /** "yyyy-MM-dd" -> days since epoch, or null for malformed input. */
    private fun parseDay(dateStr: String): Long? {
        val parts = dateStr.split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(year, month - 1, day, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis / 86_400_000L
    }

    private fun formatDay(epochDay: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = epochDay * 86_400_000L
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(year, month, day)
    }
}
