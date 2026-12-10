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

## When prefetch runs (Stage 2, not built yet)

- WorkManager, unique work, `NetworkType.UNMETERED` and `requiresCharging`
  both true. Both conditions are required because this is a download the
  reader did not ask for; on a metered connection or on battery it waits.
- Target: 40 unread cached stories (the same 40 the index holds). The index
  cap and the prefetch target are deliberately the same number.
- A run tops up to the target and stops; it does not keep going while the
  device is idle. Refill triggers when unread cached stories drop below 20,
  which is one deck's worth.
- Order of the queue: the feed's own order (topic and language of the last
  Explore visit), skipping anything already cached for that target language.
- On-demand loading always wins: if the reader opens an article, its
  translation is not competing with a prefetch for the same network or CPU.

## Disk

- 100 MB hard cap over the cache files, enforced after every write.
- Eviction is by file age (last written), oldest first, until under the cap.
  An evicted file is dropped from the index in the same pass, so the deck can
  never offer a card whose article was just deleted.
- Entries that fall out of the 40-entry index window have their file deleted.
- Files written by an older cache format are deleted once, on the first read
  after the upgrade.

## What this deliberately does not do

- No prefetch on first install without a Wi-Fi and charging window. The deck
  is empty until the reader has read something or the phone has been on charge
  on Wi-Fi once.
- No background translation of anything the reader has not been shown a card
  for; the queue is the deck's own order.
