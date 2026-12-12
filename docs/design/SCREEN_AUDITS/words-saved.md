# Screen audit: Words (saved vocabulary)

Audited against `main` at `7337cce`. Files: `ui/SavedScreen.kt`, `MainActivity.kt` (tab label and
header), `ui/SentenceItemView.kt` (review cards).

## 1. What the screen is for

The learner's saved sentences, grouped by story, for review. Reached from the fourth bottom
destination, labelled `Words`.

Three different names are in play for one place: the tab says `Words`, the header eyebrow says
`STARRED VOCABULARY REVIEWS`, the header subtitle says `Vocabulary`, and the content is grouped by
story under a heading that says `REVIEW CATEGORY`.

## 2. What is in the code

- Empty state: `EmptyState` with "No words to review yet" and a `Start reading` action
  (`SavedScreen.kt:124`).
- Non-empty: a centred instruction paragraph, then a horizontal `LazyRow` of 300dp-wide cards
  (`:160-235`), each with an animated height between 174dp and 380dp (`:188`), `inverseSurface`
  fill, a 48sp watermark index at 11% alpha, the eyebrow `REVIEW CATEGORY`, and the story list when
  expanded.
- Tapping a story shows that story's saved sentences as `SentenceItemView` cards with
  `alwaysShowTranslation = showTranslationAlways` (`:418`), which is the only place the setting is
  honoured.
- A `BackHandler` returns from a story to the categories (`:95`).

## 3. Findings

### Usability

1. **A three-sentence instruction paragraph explains the screen** ("Select a category below to review. Tap
   a category card to see its story collection. Tap any story inside to begin."). If the layout
   needed three sentences to explain itself, the layout is the problem. Cost: the user reads instead
   of acting, and the paragraph pushes the content down.
2. **The structure is two levels of nesting for a flat list of saved sentences.** Category, then
   story, then sentence. A learner who saved eleven sentences from four articles has to navigate two
   levels to reach any of them, and the first level is a horizontal scroll.
3. **Horizontal scrolling inside a vertical screen, with fixed-width 300dp cards.** Discoverability
   of the second card depends on a peek that the 24dp content padding gives; the cards expand on tap
   rather than opening, so the tap target does two things (expand and scroll the tapped card to the
   start of the row, `:207-212`).
4. **Fixed animated heights (174dp / 380dp)** cannot hold variable text. At a large font size, or
   with an Arabic translation, the content clips or the card overflows.
5. **Three names for the place** (see above), plus `REVIEW CATEGORY` as a fourth label inside a card.
6. **The empty state's action says `Start reading` and navigates to the reading tab**, which is
   reasonable, but the screen never says where saved items come from. The Explore saved-state empty
   copy does say it ("Tap Save on any article and it lands here", `ForYouFeed.kt:700`). Two empty
   states for the same concept, different explanations.

### Visual

7. **`inverseSurface` is used as a card fill in light mode**, producing a dark card in a light
   screen. Nothing else in the app does this; it reads as an imported component rather than a
   deliberate accent, and it inverts the hierarchy (the deck shouts louder than the content).
8. **A 48sp watermark number at 11% alpha** is decoration with no informational value, and at 11%
   alpha it is invisible in bright light, so it is not even a reliable decoration.
9. **The bouncy spring on the height animation** (medium bouncy, low stiffness) overshoots, so the
   card grows past its content and settles back. On a screen whose job is reading, that is noise.
10. **Review cards inherit the reader's card treatment** (`SentenceItemView` with `flatCard`), so the
    screen mixes the app's deck cards with the reader's cards in one hierarchy.

### Accessibility

11. **Fixed heights around text** (174dp / 380dp) fail at 200% font scale. Critical for the deck
    cards.
12. **The horizontal row is not announced as a list**, and each card contains a nested column of
    stories; TalkBack order is expand-then-scroll, which is hard to follow.
13. **The 48sp watermark number is read by TalkBack** as content (it is a `Text`, not decorative
    semantics), so a user hears "0, 1" before the category name.
14. **`REVIEW CATEGORY` is an all-caps label with 1sp letter spacing**, read letter by letter by some
    screen readers.
15. Review sentences themselves inherit the reader's issues where `alwaysShowTranslation` is off.

### Performance

16. **`animateDpAsState` on a fixed height inside a `LazyRow`** re-measures the row on every frame of
    the animation.
17. **The saved list is filtered in `remember(savedSentences, selectedStoryForReview)`** (`:99`),
    which is fine for the sizes involved.

### Localization

18. Every string is hardcoded English, including the instruction paragraph and `REVIEW CATEGORY`.
19. The 300dp fixed card width plus a +40% translated instruction paragraph will overflow.
20. The watermark number is formatted with `"%02d".format(index + 1)`, which produces Western digits
    in every locale. If Arabic numerals are ever wanted, this is one of the places to change.

## 4. Score

| Category | Weight | Score | Evidence |
| --- | --- | --- | --- |
| Visual hierarchy | 15% | 5/10 | Instruction paragraph first, dark deck cards shout, watermark competes with the title |
| Typography and readability | 10% | 6/10 | Review text uses the reader card (good); all-caps eyebrows and 11sp labels |
| Spacing and alignment | 10% | 5/10 | Fixed heights and widths, 24dp row padding, centred paragraph |
| Navigation and usability | 15% | 5/10 | Three names, two levels of nesting, horizontal deck inside a vertical screen |
| Interaction and animation | 10% | 5/10 | Tap expands and scrolls; bouncy height animation; no press feedback on the deck |
| Accessibility | 10% | 5/10 | Fixed heights fail large fonts (critical), watermark announced, no list semantics |
| Consistency | 10% | 5/10 | `inverseSurface` deck is unique in the app; mixed card treatments |
| Performance | 10% | 6/10 | Animated heights inside a lazy row; filtering is fine |
| Arabic and Russian | 10% | 2/10 | No resources, fixed widths, Western-only digits |
| **Weighted total** | | **49.0/100** | Not approved |

## 5. Shortest path to a passing score

1. Replace the fixed heights with content-driven heights so large fonts work (critical).
2. Delete the instruction paragraph and the watermark; let the cards and a one-line empty state do
   the talking.
3. Choose one name for the place and use it in the tab, the header and the empty state.
4. Replace the horizontal deck with a vertical list of stories, or with the sentences themselves
   grouped by story in one scrolling column. Saved sentences are a list, not a carousel.
5. Use the app's own surface tokens instead of `inverseSurface`, and a 16dp radius.
6. Extract strings.
