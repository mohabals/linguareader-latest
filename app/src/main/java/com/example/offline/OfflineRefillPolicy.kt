package com.example.offline

import kotlin.random.Random

/**
 * Offline Stage 2 refill policy.
 *
 * Pure decisions, no Android types, so the rules can be unit tested without an
 * emulator: how many new articles to prefetch, which cached ones to drop, and
 * what order the offline deck comes back in.
 */
data class CacheEntry(
    val key: String,
    val bytes: Long,
    val lastUsedAt: Long,
    val unread: Boolean = true
)

enum class StopReason {
    /** Enough unread stock is already cached. */
    ALREADY_STOCKED,
    /** The unread target was met by this batch. */
    TARGET_REACHED,
    /** The batch cap was hit before the unread target. */
    BATCH_LIMIT,
    /** The 100MB cap left no room for another article. */
    CAP_REACHED
}

data class RefillDecision(
    val fetchCount: Int,
    val evictKeys: List<String>,
    val stopReason: StopReason
)

object OfflineRefillPolicy {

    /** Refill starts when unread stock drops BELOW this many. */
    const val TRIGGER_UNREAD = 40

    /** A refill keeps going until unread stock reaches this, budget allowing.
     *  The trigger and the fill target are deliberately different numbers: the
     *  trigger is when to start, the target is how far to go. */
    const val FILL_TARGET_UNREAD = 200

    /** Never fetch more than this in one run, so a first sync cannot drain the battery. */
    const val HARD_BATCH_LIMIT = 200

    /** Hard cap on the offline cache. */
    const val CACHE_CAP_BYTES = 100L * 1024L * 1024L

    /** Average size of a cached article, used to plan before fetching. */
    const val ASSUMED_ARTICLE_BYTES = 180_000L

    /**
     * Decide what the next refill run should do.
     *
     * Rules, in order:
     *  1. Unread stock at [fillTargetUnread]: nothing left to do.
     *  2. Unread stock at or above [triggerUnread] and no fill in flight: do
     *     nothing. The trigger starts a fill; it is not a ceiling.
     *  3. Otherwise fetch towards [fillTargetUnread], never more than
     *     [batchLimit]. A run keeps adding past the trigger until it reaches
     *     the fill target or runs out of time or room. When it runs out of time
     *     the caller sets [fillPending] so the next run continues.
     *  3. Before fetching, evict read articles, least recently used first, until
     *     the planned batch fits under [capBytes]. Unread articles are never
     *     evicted: they are the stock this policy exists to keep.
     *  4. If the cap still leaves no room, fetch less (possibly nothing) rather
     *     than break the cap.
     */
    fun decide(
        entries: List<CacheEntry>,
        capBytes: Long = CACHE_CAP_BYTES,
        triggerUnread: Int = TRIGGER_UNREAD,
        fillTargetUnread: Int = FILL_TARGET_UNREAD,
        batchLimit: Int = HARD_BATCH_LIMIT,
        averageBytes: Long = ASSUMED_ARTICLE_BYTES,
        fillPending: Boolean = false
    ): RefillDecision {
        val unread = entries.count { it.unread }
        // The fill target is the only hard "stop" for stock. The trigger decides
        // when a fill starts, never how far it goes: a run that ran out of time
        // leaves [fillPending] set and the next run carries on past the trigger.
        if (unread >= fillTargetUnread) {
            return RefillDecision(0, emptyList(), StopReason.TARGET_REACHED)
        }
        if (!fillPending && unread >= triggerUnread) {
            return RefillDecision(0, emptyList(), StopReason.ALREADY_STOCKED)
        }

        var need = (fillTargetUnread - unread).coerceAtMost(batchLimit)
        var total = entries.sumOf { it.bytes }
        val evicted = mutableListOf<String>()

        // Least recently used first, read articles only.
        val victims = entries.filterNot { it.unread }.sortedBy { it.lastUsedAt }
        var index = 0
        while (total + need * averageBytes > capBytes && index < victims.size) {
            val victim = victims[index++]
            evicted.add(victim.key)
            total -= victim.bytes
        }

        val room = ((capBytes - total) / averageBytes).coerceAtLeast(0L).toInt()
        val planned = need.coerceAtMost(room)
        val reason = when {
            planned <= 0 -> StopReason.CAP_REACHED
            planned == batchLimit -> StopReason.BATCH_LIMIT
            else -> StopReason.TARGET_REACHED
        }
        need = planned
        return RefillDecision(need, evicted, reason)
    }
}

/**
 * Ordering for the offline deck: unseen articles first, then the ones already
 * seen, each group shuffled. A card that has been seen moves behind the unseen
 * ones, so opening the deck twice never hands back the same order.
 */
object OfflineDeckOrder {
    fun order(
        keys: List<String>,
        seen: Set<String>,
        random: Random = Random.Default
    ): List<String> {
        val unseen = keys.filterNot { it in seen }.shuffled(random)
        val repeat = keys.filter { it in seen }.shuffled(random)
        return unseen + repeat
    }
}
