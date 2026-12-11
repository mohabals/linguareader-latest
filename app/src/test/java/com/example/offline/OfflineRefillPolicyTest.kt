package com.example.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OfflineRefillPolicyTest {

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
