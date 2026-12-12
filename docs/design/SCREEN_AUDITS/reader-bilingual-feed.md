# Screen audit: Reader, Bilingual Feed mode

Audited against `main` at `7337cce`. Files: `ui/ReaderScreen.kt`, `ui/BilingualFeedComponent.kt`,
`ui/SentenceItemView.kt`, `ui/UiExtensions.kt`, `MainActivity.kt` (header and reading-options sheet).

## 1. What the screen is for

The product. A learner reads an article or a story one sentence per card, taps a card to reveal the
translation, taps a word to look it up, and saves sentences they want to review. Everything else in
the app exists to get the user here.

Reached from: Explore (tap an article), the Words screen, or the `Reading` tab. The bottom navigation
is hidden while this screen is open.

## 2. What is in the code

- Shell: `MainActivity.kt` renders a header row with the article title, a back arrow, a three-dot
  menu that opens the reading-options sheet (Bilingual Feed / Single Cards / Discover stories), and a
  background of `Color(0xFF0E0E11)` for the reading tab.
- Screen: `ReaderScreen` forces `DesignSystemTheme(darkTheme = true)` (`:65`), then renders
  `BilingualFeedComponent`.
- List: `LazyColumn` with `itemsIndexed`, stable keys, `contentType`, 16dp horizontal padding, 16dp
  gap, 140dp bottom padding (`BilingualFeedComponent.kt:226-247`).
- Card: `SentenceItemView` with `flatCard = true`, a shadow of `2.dp + 8.dp * focus`, a per-card
  scale and alpha from `centerFocusEffect`, and a per-word `FlowRow` of clickable pills.
- Floating controls: a 64dp FAB bottom-right (import) and a 52dp FAB bottom-left (clear story),
  hidden only while the word sheet is open (`ReaderScreen.kt:317`, `:336`).
- Overlays: word sheet (`ModalBottomSheet`), import sheet, clear-story confirmation.

## 3. Findings

### Usability

1. **Two floating buttons sit on top of the reading column.** Import (64dp, bottom right) and Clear
   story (52dp, bottom left) overlay the cards, and the list carries 140dp of bottom padding to keep
   text clear of them (`BilingualFeedComponent.kt:235`). Cost: a permanent loss of reading space, and
   a destructive action one mistap from the reader's thumb. This is a critical usability finding on
   the core surface.
2. **"Always show translations" does nothing here.** The setting is persisted and defaults to true
   (`ReaderViewModel.kt:104`), but both reader modes hardcode `alwaysShowTranslation = false`
   (`BilingualFeedComponent.kt:269`, `ReaderScreen.kt:298`). The Words screen is the only consumer
   (`SavedScreen.kt:418`). A control that promises a behaviour and does not deliver it is a
   functionality failure, and it is one of the two that block approval.
3. **`CARD #N` is the first thing on every card** (`SentenceItemView.kt:203`), in primary colour with
   1.2sp letter spacing. It is a debug affordance occupying the position where the sentence should
   start. A reader gains nothing from knowing the card index; the only useful index information is
   "where was I", which is a different feature.
4. **Every word is a separate tappable pill** (`SentenceItemView.kt:296-325`): a grey
   `surfaceContainerLow` background, 8x4dp padding, 4dp gaps. Word spacing grows from about 4dp to
   about 20dp, the sentence stops reading as a sentence, and long sentences turn into a wall of chips.
   This is the single biggest obstacle to reading comfort on this screen.
5. **Five unlabelled icon actions** in a `SpaceEvenly` row once a card is expanded: Gemini analyze,
   speak, external Google Translate, mark stopped, copy (`SentenceItemView.kt:440-535`). Three of
   them duplicate something already available (word sheet, system selection, share sheet), and the
   "mark stopped" check competes with the "save" star as a second bookmark metaphor on the same card.
6. **The Gemini action contradicts a standing instruction.** The owner said on 9 December that AI
   features are not wanted for now, and specifically that the Gemini button should be removed from
   the word sheet. It was removed there but survives here as `onAnalyze`. Either remove it or get an
   explicit decision.
7. **Haptic on every tap is a long-press haptic.** `HapticFeedbackType.LongPress` fires on card tap,
   star tap and chevron tap (`SentenceItemView.kt:166`, `:248`, `:273`). The signal is wrong and it
   fires constantly.
8. **The import sheet is a developer tool in a consumer flow.** It asks for pipe-delimited pairs,
   shows a monospace example (`Я живу в Москве. | I live in Moscow.`), offers a `.txt` picker, and a
   "Append to current story" checkbox (`ReaderScreen.kt:355-505`). If import stays, it belongs behind
   Settings or the library, not over the reading surface.

### Visual

9. **The reading screen is always dark.** `ReaderScreen.kt:65` passes `darkTheme = true`, so a user
   who set the app to Light gets a dark reader, and the shell around it (status bar icons, dock,
   header) resolves the real mode. The owner reported a mixed-theme bug in December as
   "السمات باظت خالص"; this is the same class of defect, still present.
10. **Hex literals in two files.** `#0E0E11` and `#E6E1E5` appear in `MainActivity.kt` and
    `ReaderScreen.kt:154`, against the rule that `Tokens.kt` is the only file with hex values. The
    reader therefore has colours that no theme can change.
11. **Two motions for one state change.** `animateContentSize` with a low-bounce spring
    (`SentenceItemView.kt:174`) plus a 180ms fade and slide for the translation (`:372`). The card
    bounces while its text reflows.
12. **The focused card's shadow reaches 10dp** (`BilingualFeedComponent.kt:254`), which is more than
    the token scale allows and close enough to the next card to look like a collision.
13. **The focus line is 170dp, hardcoded** (`UiExtensions.kt:46`). It is tuned to one card height and
    will be wrong at a larger text size or in Arabic.

### Accessibility

14. **Neighbour cards render text at 45% alpha** (`UiExtensions.kt:116`): 2.1:1 in light, 2.7:1 to
    3.9:1 in dark, measured in `../ACCESSIBILITY.md`. Critical failure.
15. **Word pills are 20+ focusable nodes per sentence.** TalkBack reads a sentence one word at a time
    and the sentence cannot be read or copied as a unit.
16. **`CARD #N` is announced on every card** before the sentence, so every card starts with noise.
17. **The 140dp bottom padding exists to avoid the FABs**, so a screen reader user also meets the
    buttons mid-list rather than after it.
18. **No headings and no live regions**: the background-translation progress is silent.

### Performance

19. **Per-word composables multiply the cost of the list.** A 25-word sentence builds 25 clickable
    boxes plus 25 texts; with 8 visible cards that is hundreds of nodes on every frame of a scroll.
20. **`animateContentSize` inside a lazy list** forces a relayout of the list on every expansion.
21. **The focus effect is written correctly** (draw-phase read via `graphicsLayer`), which is the one
    part of this screen that is already at a professional level.

### Localization

22. Every string on the screen is a hardcoded English literal, including the reader header
    (`READING: <TITLE>`), `CARD #N`, `TRANSLATION` / `<LANGUAGE> TRANSLATION`, the empty states and
    the import instructions.
23. Russian and Arabic sentence text renders in a system fallback font while `CARD #N` and the action
    icons stay in Plus Jakarta Sans, so the card mixes typefaces.
24. The per-word `FlowRow` cannot shape Arabic correctly across words (see `../LOCALIZATION.md`).

## 4. Score

| Category | Weight | Score | Evidence |
| --- | --- | --- | --- |
| Visual hierarchy | 15% | 5/10 | `CARD #N` above the sentence, two FABs over the text, five icons in a row |
| Typography and readability | 10% | 4/10 | 16sp inline overrides, synthetic bold, no Cyrillic or Arabic in the fonts, per-word pills breaking the line |
| Spacing and alignment | 10% | 5/10 | 16dp list padding correct; 140dp bottom padding is FAB compensation; 4dp pill gaps inflate word spacing |
| Navigation and usability | 15% | 5/10 | Reader ignores the theme setting; settings switch dead in the reader; import tool in the reading flow |
| Interaction and animation | 10% | 5/10 | Two motions per state change, long-press haptics on taps, five ungrouped actions |
| Accessibility | 10% | 2/10 | 45% alpha text (2.1:1), 20+ nodes per sentence, no headings, no live regions |
| Consistency | 10% | 6/10 | Cards share `SentenceItemView` with the rest of the app; hex literals and a forced theme break the system |
| Performance | 10% | 5/10 | Per-word composables, `animateContentSize` in a lazy list; focus effect is well done |
| Arabic and Russian | 10% | 3/10 | Direction handled per block, which is right; fonts and strings are not |
| **Weighted total** | | **45.0/100** | Not approved |

## 5. Shortest path to a passing score

1. Remove alpha from text; express focus with scale and surface tone (critical accessibility).
2. Wire `showTranslationAlways` into both reader modes, and make the default match the UI (critical
   functionality).
3. Remove `CARD #N` and the two FABs from the reading surface. Import and clear move to the reading
   options sheet.
4. Replace the word pills with a single text run plus a long-press word lookup, or with Compose text
   selection.
5. Collapse the five card actions into one overflow menu with labels.
6. Delete the forced dark theme and the hex literals; read the active scheme.
7. Extract strings, and ship fonts that cover the scripts the app reads.
