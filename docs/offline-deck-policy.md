# Offline deck: prefetch and ordering policy

This is the decision the Stage 1 code was missing. Everything below is what the
code should do; where the code does not match yet, it says so.

## What "seen" means

Seen means **shown to the reader in a deck card**, not "downloaded" and not
"opened". The deck is a shuffle of what is cached, and the point of the
unread-first rule is that a story you have already been offered comes back
after the ones you have not.

The old code marked a story seen only when a network refresh succeeded, which
meant that opening Explore (which never refreshes) degraded the ordering over
time without ever marking anything. That is fixed: the deck marks the cards it
actually put on screen, at the moment it puts them there.

Seen is keyed by `targetLang:sourceLang:title`, the same key as the card id, so
the same article cached for two target languages has two independent seen
states. The set is capped at 2000 entries, oldest dropped first.

## What the deck shows

- Up to 20 cards per open, from the cached index for the current feed language
  and the current target language.
- Only rows whose article file exists. The index can name a file that is gone;
  counting those is how the "N ready offline" badge over-counts.
- Unread first, shuffled within each group. If everything is read, the whole
  cached set is shuffled instead, so the deck is never empty when a cache
  exists.
- A card carries the article's own first paragraph as its excerpt and its
  stored image URL when there is one, so it looks like a feed card rather than
  a title with two empty lines.

## When prefetch runs (Stage 2)

- WorkManager, unique work, `NetworkType.UNMETERED` and `requiresCharging`
  both true. Both conditions are required because this is a download the
  reader did not ask for; on a metered connection or on battery it waits.
- Two different numbers, on purpose:
  - **Trigger: 40 unread.** A fill starts when unread stock drops below 40.
  - **Fill target: 200 unread.** A fill keeps adding past 40 until unread stock
    reaches 200, or it hits the run budget, or the disk cap.
  The trigger is when to start, never how far to go. A run that stops early
  leaves a pending fill behind, and the next run carries on from there even
  though unread stock is already above the trigger.
- Run budget: 8 minutes, because WorkManager kills a worker at about ten. What
  is left waits for the next run; the next run skips anything already cached by
  key, so no article is translated twice.
- Batch ceiling: 200 in one run, so a first sync cannot flatten the battery.
  It is a ceiling, not a target: the target is what the fill aims at and the
  ceiling is only what one run may take.
- Order of the queue: the feed's own order (topic and language of the last
  Explore visit), skipping anything already cached for that target language.
- On-demand loading always wins: if the reader opens an article, its
  translation is not competing with a prefetch for the same network or CPU.

## Why the cache index window is 200 too

The index keeps one row per cached article and deletes the file of anything
that falls out of its window. A window of 40 would therefore delete exactly the
articles a fill towards 200 had just cached, and the deck would stay capped at
40 no matter what the policy asked for. The window is defined as the fill
target in code, so the two cannot drift apart again.

## Disk

- 100 MB hard cap over the cache files, enforced after every write. At the
  measured ~56 KB per cached article, 200 articles is about 11 MB, so the fill
  target fits well inside the cap; the cap is the backstop, not the limit that
  binds in normal use.
- Eviction is by file age (last written), oldest first, until under the cap.
  An evicted file is dropped from the index in the same pass, so the deck can
  never offer a card whose article was just deleted.
- Entries that fall out of the index window (200, the fill target) have their
  file deleted.
- Files written by an older cache format are deleted once, on the first read
  after the upgrade.

## What this deliberately does not do

- No prefetch on first install without a Wi-Fi and charging window. The deck
  is empty until the reader has read something or the phone has been on charge
  on Wi-Fi once.
- No background translation of anything the reader has not been shown a card
  for; the queue is the deck's own order.
