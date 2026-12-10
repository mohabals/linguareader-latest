# Explore scrolling spec

Status: draft, unmerged. Written against branch `explore-scroll` at `18b17b1`.

Styling is not defined here. Dimensions, radii, shadows, fills and motion come from
`docs/design/glassy-design-system.md`; this document covers behaviour only, so the two
files do not drift apart.

## What scrolls

The search field, the "For you" heading, the topic chips and the "Pick your interests"
prompt are list items of the feed, in that order, ahead of the cards. Scrolling takes them
off screen so the cards get the full height.

Before this change the same block was a fixed column above a nested list: the feed scrolled
inside the space left under it, and cards clipped under the interests prompt.

## Compact search pill

- Appears only once both the search field and the heading are gone:
  `firstVisibleItemIndex > 1`, or `firstVisibleItemIndex == 1` with an offset past 24.
- Fades and slides in and out. Its size, radius, shadow, fill and motion follow the search
  field section and the glass tokens in `docs/design/glassy-design-system.md`.
- Floats over the list inside the screen's own Box. It takes no layout space, so appearing
  and disappearing cannot push the feed or shift the reading position.
- Shows the current query text, or the placeholder when the query is empty.
- Tap: the list animates back to the first item, then focus moves to the real search field
  after a 300ms delay, which brings up the keyboard.
- The pill is the tap target in its band. Content directly behind it does not receive taps
  there.

## Open decisions

1. Overlap. Cards scroll under the pill, which covers the top strip of whichever card is
   under it. That is the intended floating behaviour, and the action row sits at the card
   bottom so it stays reachable. The cost is that the covered strip of a card cannot be
   tapped while the pill is showing. Not yet measured (see QA).
2. Hysteresis. There is a single threshold with no gap around it, so slow scrolling near
   the heading can toggle the pill repeatedly. If that reads as flicker, the fix is a small
   offset gap between the show and hide thresholds. One measurement so far: 1 toggle over
   20 small moves in a band that had already drifted, which is not conclusive.

## QA matrix

Run on an API 34 emulator, 1080x2400 @420dpi, via `.github/workflows/explore-qa*.yml`;
screenshots are pushed to `qa-shots-*` branches.

| Check | Result | Evidence |
| --- | --- | --- |
| Pill appears once the heading is off screen | PASS | `qa-shots-explore-qa` |
| Pill disappears when scrolled back to the top | PASS | `qa-shots-explore-qa` |
| Pill tap returns to the top and focuses the real search field | PASS | `qa-shots-explore-qa` |
| Appending a page keeps the reading position | PASS | `qa-shots-explore-qa2` |
| Saved filter shows its empty state, All restores the feed | PASS | `qa-shots-explore-qa2` |
| Save registers on a card (purple fill, not the content description) | PASS | `qa-shots-explore-qa2` |
| Like registers on a card | PASS | `qa-shots-explore-qa2` |
| Like still registers while the pill is showing | PASS | `qa-shots-explore-qa2` |
| Arabic UI: bottom nav and cards mirror to RTL, Arabic articles render with the AR badge and right-aligned body | PASS | `qa-shots-explore-qa3`, `l1-ar-feed-top.png` |
| Small screen, 720x1280 @320dpi, still fits | PASS | `qa-shots-explore-qa2` |
| Russian (Cyrillic) feed content | UNTESTED | language switch failed, feed stayed Arabic |
| Refresh position while the pill is up | UNTESTED | the tap missed the refresh icon |
| Long query inside the pill (ellipsis) | UNTESTED | typed text was truncated to one character |
| Tap just below the pill surface: does the card behind receive it | UNTESTED | earlier tap landed on the pill itself |
| Threshold flicker on slow scrolling | UNTESTED | one inconclusive measurement, 1 toggle over 20 moves |

## Frame timing on the CI emulator

Same runner, same eight swipes, 69 frames each:

| Build | Janky frames | 50th percentile | 90th percentile |
| --- | --- | --- | --- |
| main code (`33fe0fa`) | 97.10% | 89ms | 150ms |
| `explore-scroll` branch | 95.65% | 97ms | 150ms |

Both builds are equally poor on this emulator, so the absolute numbers describe the runner,
not the app. There is no regression signal in either direction here, and nothing on this
page is a claim about real-device performance.
