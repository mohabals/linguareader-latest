# Screen audit: Reader, Single Cards mode

Audited against `main` at `7337cce`. Files: `ui/ReaderScreen.kt` (the classic branch),
`ui/SentenceItemView.kt`, `ui/UiExtensions.kt`.

## 1. What the screen is for

The second reading mode: one sentence per card in a vertically scrolling list, without the per-word
pill treatment of Bilingual Feed mode. The user switches with the three-dot menu, `Single Cards`
(`MainActivity.kt`, reading-options sheet).

## 2. What is in the code

- `LazyColumn` with `itemsIndexed`, stable keys, `contentType`, `contentPadding` 16dp sides, 16dp
  top, 120dp bottom, `spacedBy(8.dp)` (`ReaderScreen.kt:254-262`).
- `SentenceItemView` with `flatCard = true`, `alwaysShowTranslation = false`, a shadow of
  `2.dp + 8.dp * focus` and the same `centerFocusEffect` (`:279-300`).
- The same two floating action buttons as Bilingual Feed, the same import and clear sheets, the same
  word sheet (word selection is off in this mode: `onWordSelected` is not passed, so the original
  text renders as one `Text`).

## 3. Findings

Findings shared with Bilingual Feed mode are marked as such and are not re-litigated here; the file
names them so the reader of this audit knows they are not new.

### What is better than Bilingual Feed mode

1. **The sentence is real text.** `onWordSelected` is not passed here, so `SentenceItemView` renders
   the sentence as a single `Text` with correct `TextDirection` and `textAlign` (`:336`). Reading
   rhythm, line height and word spacing are normal, Arabic and Russian shape correctly, and the
   accessibility tree has one node per sentence instead of one per word. This mode is the correct
   baseline, and Bilingual Feed mode should converge on it.
2. **The card gap is 8dp rather than 16dp** (`ReaderScreen.kt:262`), which reads as a continuous
   document rather than a deck.

### Usability

3. **The mode is hidden in an overflow menu.** `Single Cards` versus `Bilingual Feed` is a
   first-class choice for a reader and it lives behind a three-dot menu with no indication of the
   current mode (`MainActivity.kt`). A user who does not open the menu never learns there are two
   modes.
4. **The same dead setting.** `alwaysShowTranslation = false` is hardcoded (`ReaderScreen.kt:298`),
   so "Always show translations" does nothing in this mode either.
5. **The same `CARD #N` label** (`SentenceItemView.kt:203`) sits above every sentence.
6. **The same two FABs and the same import tool** (`ReaderScreen.kt:317`, `:336`; `:355`).
7. **Two empty states compete.** With no active story the screen shows "No story selected" with an
   `Open Library Tab` button (`:186-207`); with an active story and no sentences it shows the story
   title, a paragraph about "aligned paragraphs" and an `Import Alignments` button (`:210-250`). The
   second is developer language in an empty state.

### Visual

8. **Forced dark theme and hex literals**, identical to the other mode (`:65`, `:154`).
9. **The focus shadow and the scale effect apply here too**, so cards above and below the focus line
   are scaled to 0.94 and dimmed to 45% alpha. In a document-style list that reads as flicker rather
   than focus, and it is the same critical contrast failure.
10. **Card radius 20dp with an 8dp gap** produces a stack that looks like a list of separate sheets
    rather than a document. That is a legitimate choice, but it is inconsistent with the reading
    mode's own intent, and the two modes should be visually related.

### Accessibility

11. **The 45% alpha dim** (`UiExtensions.kt:116`): critical, as measured.
12. **`CARD #N` announced before every sentence.**
13. **No headings, no live regions.**
14. **This mode is the accessible one**: one semantics node per sentence, real text, copyable. If
    only one mode survives the redesign, it should be this one.

### Performance

15. **No per-word composables here**, so the list is markedly cheaper than Bilingual Feed mode.
16. **`animateContentSize` on expansion** still forces a list relayout (`SentenceItemView.kt:174`).

### Localization

17. Same as Bilingual Feed mode: hardcoded strings, fonts without Cyrillic or Arabic.
18. The single-`Text` sentence means mixed-direction content behaves correctly here, which the other
    mode cannot claim.

## 4. Score

| Category | Weight | Score | Evidence |
| --- | --- | --- | --- |
| Visual hierarchy | 15% | 6/10 | Sentence reads as text; `CARD #N` and two FABs still compete |
| Typography and readability | 10% | 4/10 | Real text run, but 16sp inline override, synthetic bold, no script coverage |
| Spacing and alignment | 10% | 5/10 | 8dp card gap works; 120dp bottom padding is FAB compensation |
| Navigation and usability | 15% | 5/10 | Mode hidden in overflow; dead setting; import tool in the reading flow |
| Interaction and animation | 10% | 5/10 | Bouncy expansion, dimming focus effect, long-press haptics |
| Accessibility | 10% | 3/10 | One node per sentence (good) but 45% alpha text (critical) and no headings |
| Consistency | 10% | 6/10 | Same component as elsewhere; forced theme and hex literals |
| Performance | 10% | 7/10 | No per-word composables; `animateContentSize` cost remains |
| Arabic and Russian | 10% | 3/10 | Direction correct for the sentence; fonts and strings missing |
| **Weighted total** | | **49.5/100** | Not approved |

## 5. Shortest path to a passing score

1. Fix the alpha dim (critical) and wire the translation setting (critical). Both apply to this mode.
2. Make the mode visible: a segmented control or two chips in the reading options, with the current
   mode shown.
3. Remove `CARD #N` and move the FABs out of the reading column.
4. Set the sentence in `bodyLarge` at the token size, scaled by the user's text-size setting.
5. Extract strings, ship fonts with Cyrillic and Arabic coverage.
6. After the paging work lands, decide whether two modes are still needed. One well-built reading
   surface is better than two half-built ones, and this mode is the better base.
