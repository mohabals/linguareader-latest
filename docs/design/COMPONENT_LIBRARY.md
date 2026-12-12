# Component library

What exists in `app/src/main/java/com/example/ui/components/` plus the shared composables in `ui/`.
For each: where it lives, its anatomy, the states it defines, and what it is missing.

The rule that governs this file: a screen uses these. A screen that builds its own version is a
finding in the audit.

## AppCard

`ui/components/AppCard.kt`

- Anatomy: `Surface` with `surfaceContainer`, radius from the parameter (default 12dp), 16dp inner
  padding, optional `onClick`.
- States: clickable and static. No pressed or focused styling of its own (relies on the Surface
  indication).
- Used by: the auth card, Explore search results, `InterestsSheet`.
- Gaps: the default radius (12dp) does not match the card radius used by the feed (16dp) or the reader
  (20dp), so three card shapes ship today. Elevation is fixed at `level0`, so a card cannot be
  raised. There is no loading or skeleton variant.

## AppButton

`ui/components/AppButton.kt`

- Variants: `Filled`, `Tonal`, `Outlined`, `Text`, `Destructive`.
- Height fixed at `spacing.xxxl` (48dp), radius `radii.md` (12dp), optional leading icon with 8dp gap.
- Gaps: no size variants (a 48dp button in a card action row is too tall, which is presumably why
  `DiscoverScreen` uses two full-width `AppButton`s in its search-result cards and the reader uses
  bare `Button`s). No loading state. No icon-only form. The disabled state is Material's default,
  which at 12% container is nearly invisible on the light background.

## AppChip

`ui/components/AppChip.kt`

- `FilterChip`, pill radius, `secondaryContainer` when selected, check icon when selected.
- Used by: `InterestsSheet` only. Explore topic chips (`ForYouFeed.kt:519`) and the Settings theme
  chips (`SettingsScreen.kt:682`) build raw `FilterChip`s instead, so the same control has two looks
  in one app.
- Gap: no assist or input chip variant, no dismissible chip for the interests list.

## AppListRow

`ui/components/AppListRow.kt`

- Row with a 40dp icon slot, title (`titleMedium`), optional supporting text (`bodyMedium`,
  `onSurfaceVariant`), optional trailing slot, optional click.
- Gap: not used by Settings, which has its own `SettingsRow` (`SettingsScreen.kt:136`) with a
  different icon size (22dp), different minimum heights (56/72/88dp) and supporting text that
  inherits `onSurface` instead of `onSurfaceVariant`. Two list rows in one app, with different
  hierarchy, is a consistency defect.

## AppSheet

`ui/components/AppSheet.kt`

- `ModalBottomSheet` on `surfaceContainerHigh`, drag handle, 24dp horizontal padding.
- Used by: `InterestsSheet`.
- Gap: every other sheet in the app calls `ModalBottomSheet` directly (`ReaderScreen` import and
  clear sheets, `MainActivity` reading-options sheet, `BilingualFeedComponent` word sheet). Padding,
  corner treatment and title style therefore differ per sheet. This component should be the only way
  a sheet is opened.

## AppTextField

`ui/components/AppTextField.kt`

- Outlined or filled, label, supporting text, error text, single line, trailing icon.
- Used by: the auth screens.
- Gap: the Explore search field is a raw `OutlinedTextField` with its own colours, radius (20dp) and
  a circular submit icon inside the trailing slot (`DiscoverScreen.kt:583`). That is a second search
  field design.

## AppAppBar

`ui/components/AppAppBar.kt`

- Small top bar wrapper. Not used by the main shell: `MainActivity` builds its own header row with
  hand-set paddings and colours per tab, including the reader's `#0E0E11` background.
- Gap: either adopt it in the shell or delete it.

## EmptyState

`ui/EmptyState.kt`

- 64dp icon, one message, one action button, max width 320dp, 24dp padding.
- Uses a raw Material `Button`, not `AppButton`.
- Good component, wrong button. Also: it takes one action only, so an empty state that needs a
  secondary action (for example "Clear search" plus "Browse") cannot use it.

## StateBlocks

`ui/components/StateBlocks.kt`

- Loading and message blocks used by several screens. Not adopted by Explore, which renders its own
  skeleton and banner (`DiscoverScreen.kt:290-350`).

## SentenceItemView

`ui/SentenceItemView.kt`, 552 lines, the most important component in the product.

- Anatomy: `Card` with 16dp padding, a header row (`CARD #N` label, optional "Last stopped here"
  badge, star button, expand chevron), the original text as a `FlowRow` of per-word pills when word
  selection is on, an optional always-on translation, an animated translation block (divider,
  `LANGUAGE TRANSLATION` header, translation text), and a five-icon action row.
- States: collapsed, expanded, saved, stopped-here, focus fraction, RTL original, RTL translation,
  loading translation, unavailable translation.
- Findings:
  - `CARD #N` is a permanent label in primary colour on every card. It is a debug affordance in the
    content's most valuable position.
  - Every word becomes its own clickable pill with a grey background and 4dp gaps
    (`SentenceItemView.kt:296-325`). The sentence stops reading as a sentence: word spacing becomes
    about 20dp, line rhythm breaks, and each word is a separate accessibility node. It also multiplies
    composables per card by the word count.
  - Five icon buttons in a `SpaceEvenly` row (Gemini, speak, external Google Translate, mark stopped,
    copy) with no labels and no grouping. Three of them duplicate functions that also exist in the
    word sheet or the system share sheet.
  - The expand animation uses `animateContentSize` with a low-bounce spring, and the translation
    block adds a 180ms fade and slide. Two motions for one state change.
  - `FontWeight.SemiBold` and `Bold` are synthesized (see `DESIGN_SYSTEM.md`), and sizes are inline
    (`16 * fontSizeScale`, line height `22 * fontSizeScale`), bypassing the type scale.
  - The `alwaysShowTranslation` parameter is hardcoded `false` by both reader callers, so the
    setting does nothing where it matters.
- What it should become: a card with the sentence as the only content at rest, one tap to reveal the
  translation, one overflow menu for the actions, and word selection handled by text selection
  (or by a long-press on a word that resolves to the same sheet), not by wrapping every word.

## FeedCard and FeedAction

`ui/ForYouFeed.kt:714` and `:866`

- FeedCard: 16dp radius, 1dp `outlineVariant` border, `surface` fill, 16dp padding, source line,
  language in caps, title (3 lines), optional translated title (2 lines), excerpt (4 lines), optional
  180dp image, action row.
- FeedAction: icon plus label, pill ripple, 34dp tall (below the 48dp minimum).
- Gaps: border and fill together, up to nine lines of text before the image, no reading time, no
  per-source distinction beyond a text label, and the "Download" action is disabled for non-Wikipedia
  sources with only a 38% alpha to explain it.

## SettingsRow, SettingsSwitchRow, SettingsSliderRow

`ui/SettingsScreen.kt:136`, `:191`, `:212`

- 22dp icon, 16dp gap, title `bodyLarge`, optional supporting text, optional trailing control,
  minimum heights 56/72/88dp depending on line count.
- Gaps: supporting text inherits `onSurface` (no de-emphasis), so title and description look
  identical; the row duplicates `AppListRow`; the slider row builds its own labels and reset button.

## NavIcon (in the shell)

`MainActivity.kt`, `AnimatedNavIcon`

- Selected icon scales to 1.0 from 0.84 with a medium-bouncy spring; Material 3 supplies the pill.
- Gap: it lives in `MainActivity`, so it cannot be reused or previewed.

## Missing components

These do not exist and the app needs them before the next round of screen work:

1. `ReaderCard` (one component for both reading modes, with the mode as a parameter).
2. `ReadingHeader` (title, back, overflow, one place, one set of colours).
3. `SectionHeader` (used by Settings, Explore and Words today, three different styles).
4. `InlineBanner` (info, warning, error, progress, with a typed state).
5. `EmptyState` with primary and secondary action.
6. `SkeletonCard` per list shape.
7. `AppToast` or, better, an inline snackbar host, so confirmations stop being platform toasts.
