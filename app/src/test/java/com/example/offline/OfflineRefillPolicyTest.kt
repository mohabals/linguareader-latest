package com.example.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OfflineRefillPolicyTest {

    /** Measured on the emulator: 17 cached articles came to 958,621 bytes. */
    private val ARTICLE_BYTES = 56_000L

    /** Measured on the emulator: about 18 articles fit in the eight minute budget. */
    private val ARTICLES_PER_RUN = 18

    private fun entry(key: String, bytes: Long, age: Long, unread: Boolean) =
        CacheEntry(key = key, bytes = bytes, lastUsedAt = age, unread = unread)

    @Test
    fun `does nothing while unread stock is at or above the trigger`() {
        val entries = (1..40).map { entry("a$it", 100_000L, it.toLong(), unread = true) }
        val decision = OfflineRefillPolicy.decide(entries)
        assertEquals(0, decision.fetchCount)
        assertTrue(decision.evictKeys.isEmpty())
        assertEquals(StopReason.ALREADY_STOCKED, decision.stopReason)
    }

    @Test
    fun `below the trigger it fills towards the target, not just to the trigger`() {
        // 39 unread is one below the trigger, and the fill target is 200, so a
        // run keeps adding past 40 instead of stopping there.
        val entries = (1..39).map { entry("a$it", 100_000L, it.toLong(), unread = true) }
        val decision = OfflineRefillPolicy.decide(entries)
        assertEquals(161, decision.fetchCount)
        assertEquals(StopReason.TARGET_REACHED, decision.stopReason)
    }

    @Test
    fun `fetches the shortfall up to the fill target`() {
        val entries = (1..10).map { entry("a$it", 100_000L, it.toLong(), unread = true) }
        val decision = OfflineRefillPolicy.decide(entries)
        assertEquals(190, decision.fetchCount)
        assertEquals(StopReason.TARGET_REACHED, decision.stopReason)
    }

    @Test
    fun `a pending fill carries on past the trigger towards the target`() {
        // 45 unread is above the 40 trigger, so a fresh run would do nothing.
        // The previous run stopped at its time budget, so the fill is still
        // pending and this run keeps adding towards 200.
        val entries = (1..45).map { entry("a$it", 100_000L, it.toLong(), unread = true) }
        val decision = OfflineRefillPolicy.decide(entries, fillPending = true)
        assertEquals(155, decision.fetchCount)
        assertEquals(StopReason.TARGET_REACHED, decision.stopReason)
    }

    @Test
    fun `a pending fill stops once the target is reached`() {
        val entries = (1..200).map { entry("a$it", 100_000L, it.toLong(), unread = true) }
        val decision = OfflineRefillPolicy.decide(entries, fillPending = true)
        assertEquals(0, decision.fetchCount)
        assertEquals(StopReason.TARGET_REACHED, decision.stopReason)
    }

    @Test
    fun `successive runs keep filling past the trigger until the target`() {
        // The device caches about 18 articles in its eight minute budget, so a
        // fill from empty takes several runs. What the trigger must not do is
        // stop the later ones: every run below starts above 40 unread and still
        // has to keep fetching towards the 200 target.
        val cached = linkedMapOf<String, CacheEntry>()
        var pending = false
        var next = 0
        var pass = 0
        var continuedPastTrigger = false

        while (pass < 20) {
            val entries = cached.values.toList()
            if (entries.count { it.unread } >= OfflineRefillPolicy.TRIGGER_UNREAD) {
                continuedPastTrigger = true
            }
            val decision = OfflineRefillPolicy.decide(entries, fillPending = pending)
            if (decision.fetchCount == 0) break
            pass++
            // One run's worth of work: the rest waits for the next run.
            repeat(minOf(decision.fetchCount, ARTICLES_PER_RUN)) {
                val key = "article-${next++}"
                assertTrue("no article may be cached twice", key !in cached)
                cached[key] = CacheEntry(
                    key = key,
                    bytes = ARTICLE_BYTES,
                    lastUsedAt = next.toLong(),
                    unread = true
                )
            }
            pending = cached.values.count { it.unread } < OfflineRefillPolicy.FILL_TARGET_UNREAD
        }

        val unread = cached.values.count { it.unread }
        assertEquals(OfflineRefillPolicy.FILL_TARGET_UNREAD, unread)
        assertTrue("the fill has to take more than one run", pass > 3)
        assertTrue("a run has to continue after unread is already past 40", continuedPastTrigger)
        assertTrue(
            "the cache stays under the cap",
            cached.values.sumOf { it.bytes } < OfflineRefillPolicy.CACHE_CAP_BYTES
        )
        assertEquals("every cached article is distinct", cached.size, cached.keys.toSet().size)
    }

    @Test
    fun `never fetches more than the batch limit`() {
        val decision = OfflineRefillPolicy.decide(
            entries = emptyList(),
            triggerUnread = 40,
            fillTargetUnread = 500,
            batchLimit = 200
        )
        assertEquals(200, decision.fetchCount)
        assertEquals(StopReason.BATCH_LIMIT, decision.stopReason)
    }

    @Test
    fun `evicts read articles least recently used first and never unread ones`() {
        // The cache is exactly full, so making room for one more article means
        // dropping a read article, and the oldest read one goes first.
        val entries = listOf(
            entry("read-old", 60_000_000L, 1L, unread = false),
            entry("read-new", 30_000_000L, 9L, unread = false),
            entry("unread", 10_000_000L, 2L, unread = true)
        )
        val decision = OfflineRefillPolicy.decide(entries, capBytes = 100_000_000L, triggerUnread = 2, fillTargetUnread = 3)
        assertEquals(listOf("read-old"), decision.evictKeys)
        assertEquals(2, decision.fetchCount)
        assertTrue(decision.evictKeys.none { it == "unread" })
    }

    @Test
    fun `holds the cap by fetching nothing when only unread stock fills it`() {
        val entries = (1..5).map { entry("u$it", 20_000_000L, it.toLong(), unread = true) }
        val decision = OfflineRefillPolicy.decide(entries, capBytes = 100_000_000L, triggerUnread = 40)
        assertEquals(0, decision.fetchCount)
        assertTrue(decision.evictKeys.isEmpty())
        assertEquals(StopReason.CAP_REACHED, decision.stopReason)
    }

    @Test
    fun `second open puts seen cards behind unseen ones`() {
        val keys = (1..6).map { "c$it" }
        val first = OfflineDeckOrder.order(keys, emptySet(), Random(7))
        assertEquals(keys.toSet(), first.toSet())

        val seen = first.take(3).toSet()
        val second = OfflineDeckOrder.order(keys, seen, Random(7))
        assertEquals(keys.toSet(), second.toSet())
        assertTrue(second.take(3).none { it in seen })
        // Every card that was on screen in the first order has moved behind the
        // ones that were not, so the same card cannot lead twice.
        assertTrue(second.indexOf(first[0]) >= 3)
    }
}
