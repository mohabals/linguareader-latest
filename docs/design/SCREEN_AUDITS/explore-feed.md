# Screen audit: Explore feed ("For you")

Audited against `main` at `7337cce`. Files: `ui/DiscoverScreen.kt`, `ui/ForYouFeed.kt`.

## 1. What the screen is for

The app's landing screen after sign-in and onboarding. It has three jobs at once: a search entry into
Wikipedia, a personalised article feed, and a search-results list. A tap on a card opens the article
in the reader.

Reached from: the first bottom destination (`Explore`). It is the default screen on launch
(`MainActivity.kt`, `currentScreen` initialised to `DISCOVER`).

## 2. What is in the code

- Header: search field as the first list item (`ForYouFeed.kt:455`), then a `For you` heading with a
  refresh button (`:480`), then topic chips in a `LazyRow` (`:501`), then an optional "Pick your
  interests" card (`:545`).
- Feed: `LazyColumn` of `FeedCard` (`ForYouFeed.kt:714`), 16dp radius, 1dp `outlineVariant` border,
  `surface` fill, 16dp padding, 180dp optional image.
- Search mode: the field pins above a results list of `AppCard`s (`DiscoverScreen.kt:418`), each with
  a 54dp thumbnail and two `AppButton`s ("Read Live", "Import").
- A floating compact search pill appears once the field and heading scroll away
  (`DiscoverScreen.kt:643`).
- States: static skeleton cards while searching (`DiscoverScreen.kt:269`), a status/error banner
  (`:310`), an empty state for a search with no results (`:404`), a "no interests yet" prompt, and a
  saved-only filter.

## 3. Findings

### Usability

1. **The card shows up to nine lines before the image**: source line, language in caps, title (3
   lines), translated title (2 lines), excerpt (4 lines) (`ForYouFeed.kt:714-798`, the `FeedCard` body). On a phone that is
   one card per screen, so the feed cannot be scanned. Cost: the user cannot see three options and
   choose; they see one and scroll.
2. **Two names for the same idea.** The tab is `Explore`, the heading is `For you`, and the same
   screen also hosts Wikipedia search results. A user has no name for the place they are in.
3. **The action row is below the fold of the card.** Like, Download and Save sit under up to nine
   lines of text and an optional 180dp image, so the primary affordances of a feed card are often off
   screen (`ForYouFeed.kt:831`).
4. **"Download" is disabled for two of the three sources with no explanation.** Only Wikipedia
   articles can be downloaded (`:845`); the disabled state is a 38% alpha icon and label. A user
   taps, nothing happens, and nothing says why.
5. **Error state is decided by string prefix.** `DiscoverScreen.kt:238-245` classifies an error by
   testing whether the message starts with `No `, `Failed`, `Unable`, `The selected` or `Source and
   translation`. Any copy change or translation silently breaks error styling. The state should be a
   sealed type from the view model.
6. **No reading time, no per-source visual identity.** The owner raised both in a written critique on
   5 December (single column, drop borders and source labels, add reading time). Single column
   shipped; the rest did not, and the source label is now the most prominent element on the card.
7. **A paragraph of instructions is not needed here, but the "Pick your interests" card is a dead
   end if dismissed.** It is a card at the top of the feed with no dismiss action; it stays until
   interests are chosen.

### Visual

8. **Border plus fill on every card.** A 1dp `outlineVariant` border on a `surface` fill in a single
   column produces a boxed, table-like look, and it is the exact pattern the owner asked to drop
   (`ForYouFeed.kt:716`). Reader cards already dropped the stroke; the feed has not.
9. **Vertical rhythm is ad hoc**: spacers of 6, 8 and 12dp inside one card (`:756`, `:769`, `:780`),
   and an 8dp gap between cards plus 16dp inner padding.
10. **The language is shouted**: `article.language.uppercase()` at 11sp on the top right (`:752`),
    next to the source label in primary colour and SemiBold. Two labels compete above the title, and
    the title is the thing the user needs.
11. **Section headings are inconsistent across the app.** `For you` is `titleLarge` bold here;
    Settings uses `titleSmall` in primary colour (`SettingsScreen.kt:122`); Words uses an all-caps
    eyebrow (`SavedScreen.kt`). Three section header styles.

### Accessibility

12. **Card actions are about 34dp tall** (`ForYouFeed.kt:866`: 18dp icon, 8dp vertical padding). Below
    the 48dp minimum, on every card, for Like, Download and Save. This is a critical finding.
13. **The compact search pill is 44dp** (`DiscoverScreen.kt:650`). Below minimum.
14. **Chip semantics override the label.** `Modifier.semantics { contentDescription = "Topic $topic" }`
    (`ForYouFeed.kt:519`) replaces a chip label that already reads correctly, so TalkBack says
    "Topic Sport, selected" for a chip whose visible label is "Sport". Redundant at best.
15. **No headings.** The `For you` heading is a plain `Text`, so TalkBack cannot jump to it.
16. **The search field's submit control is an icon inside the trailing slot with a circular
    background** (`DiscoverScreen.kt:594`). It has a description ("Search"), which is right, but it
    duplicates the IME action and occupies the clear-button slot when a query is present.

### Performance

17. **Coil requests are correctly sized** (`ForYouFeed.kt:790`: explicit width and height, crossfade).
    Good, keep it.
18. **The feed's header is composed as list items**, which is the right call for scroll performance
    and for letting cards own the screen (`ForYouFeed.kt:444`).
19. **Static skeletons** (`DiscoverScreen.kt:269`) are cheap and correct; they do not match the real
    card shape, so the swap still shifts layout.

### Localization

20. Every label on this screen is a hardcoded English literal (96 string literals across the two Explore files). The
    error classification depends on English prefixes. The `Saved` chip, the `For you` heading and the
    two buttons in a search result all need resources before an Arabic or Russian interface exists.
21. The search field placeholder is "Search Wikipedia", which names the source rather than the
    action. In a localized build this becomes a long string in a narrow field.

## 4. Score

| Category | Weight | Score | Evidence |
| --- | --- | --- | --- |
| Visual hierarchy | 15% | 6/10 | Two competing labels above the title (`ForYouFeed.kt:745-752`); actions below the fold (`:820`); nine lines per card |
| Typography and readability | 10% | 6/10 | Scale mostly respected, but uppercase language, 11sp label, synthetic SemiBold, no Cyrillic or Arabic coverage |
| Spacing and alignment | 10% | 6/10 | 6/8/12dp ad hoc spacers; border plus fill; 16dp inset correct |
| Navigation and usability | 15% | 7/10 | Search and feed in one place works; three names for the screen; disabled Download unexplained |
| Interaction and animation | 10% | 6/10 | Pill collapse is well done; no pressed states on card actions; 34dp targets |
| Accessibility | 10% | 4/10 | 34dp and 44dp targets, redundant chip semantics, no headings, contrast of amber risk |
| Consistency | 10% | 6/10 | Two card shapes, three section header styles, raw `FilterChip` beside `AppChip` |
| Performance | 10% | 7/10 | Correct list keys, sized images, header as items; skeleton shape mismatch |
| Arabic and Russian | 10% | 2/10 | No strings resources, no fonts, no RTL test, uppercase transforms |

**Weighted total: 56.5 / 100.** Not approved.

## 5. Shortest path to a passing score

1. Make card actions 48dp (accessibility, cheap).
2. Cut the card to source byline, title (2 lines), excerpt (2 lines), actions. Move the translated
   title behind the existing setting only. (hierarchy)
3. Drop the border, keep the fill, and set the card radius to 16dp from the token. (visual)
4. Type the feed state in the view model and stop parsing strings for errors. (usability)
5. Make the section header a shared component and use it on every screen. (consistency)
6. Extract strings. (localization)
