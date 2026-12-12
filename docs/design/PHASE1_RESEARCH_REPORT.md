# Phase 1 research report: a professional UI/UX standard for Bilingual Reader

Scope: research and documentation only. No production code was changed in this phase, nothing was
merged to `main`, and no screen was restyled. Everything below is grounded in the app's own code at
`7337cce`, in official platform documentation, and in measurements taken from the app's own tokens.

## 1. Sources studied

Official, primary sources. Each was fetched and resolved on 12 December 2026.

| Source | Link |
| --- | --- |
| Apple Human Interface Guidelines | https://developer.apple.com/design/human-interface-guidelines/ |
| Material Design 3 | https://m3.material.io/ |
| Material 3 type scale | https://m3.material.io/styles/typography/type-scale-tokens |
| Material 3 colour system | https://m3.material.io/styles/color/system/overview |
| Material 3 accessibility | https://m3.material.io/foundations/accessible-design/overview |
| Material 3 navigation bar | https://m3.material.io/components/navigation-bar/guidelines |
| Jetpack Compose | https://developer.android.com/develop/ui/compose |
| Text in Compose | https://developer.android.com/develop/ui/compose/text |
| Accessibility in Compose | https://developer.android.com/develop/ui/compose/accessibility |
| Android accessibility guide | https://developer.android.com/guide/topics/ui/accessibility |
| Compose lazy lists | https://developer.android.com/develop/ui/compose/lists |
| Compose performance | https://developer.android.com/develop/ui/compose/performance/bestpractices |
| Compose animation | https://developer.android.com/develop/ui/compose/animation/introduction |
| Localize your app | https://developer.android.com/guide/topics/resources/localization |
| Per-app language preferences | https://developer.android.com/about/versions/13/features/app-languages |
| NN/g 10 usability heuristics | https://www.nngroup.com/articles/ten-usability-heuristics/ |
| WCAG 2.2 contrast minimum | https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum |
| WCAG 2.2 target size minimum | https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum |

The six areas the brief asks for, and where each landed: visual fundamentals and interaction design
in `DESIGN_CONSTITUTION.md` and `UX_GUIDELINES.md`; accessibility in `ACCESSIBILITY.md`; design systems
in `DESIGN_SYSTEM.md` and `COMPONENT_LIBRARY.md`; UX research in `UX_GUIDELINES.md` (journeys and
states) and the audits; motion and performance in `ANIMATION_GUIDELINES.md` and the performance
sections of each audit.

Products studied for pattern ideas (not authority): Apple Books, Duolingo, Headspace, Notion, and the
single-column X layout the owner chose for Explore. What to take and what to leave is written in
`DESIGN_REFERENCES.md`.

## 2. Design principles established

The full set is in `DESIGN_CONSTITUTION.md`. The seven that matter most for this product:

1. The sentence is the interface. In the reader, chrome does not compete with the sentence.
2. Reading before learning mechanics. A tap reveals the translation; nothing else is in the way.
3. Two languages, one card, equal dignity. No script gets a fallback font or a dimmed treatment.
4. The text never jumps. Position and layout are stable across rotation, tab changes and re-entry.
5. Light and dark are one product, on every screen, including the reader.
6. Nothing is explained in a paragraph that the layout could show.
7. Alpha is not a hierarchy tool on text, because it is a contrast change.

## 3. Recommended design system

What the app has, and what it should become. The current tokens are good; the adoption and the
typography are not.

**Keep:** the two colour schemes, the spacing scale (4 to 48), the radius scale (8/12/20/pill), the
motion durations, the warm dark base, and the `designTokens` CompositionLocal.

**Change:**

1. One theme, applied once at the root. Delete the per-screen `DesignSystemTheme` wrappers, delete
   `MyApplicationTheme`, `Color.kt` and `Type.kt`, and move the two tests that use them onto the live
   theme. The reader stops forcing dark.
2. Reader colours become tokens (`readerSurface`, `onReaderSurface`), not hex literals in
   `MainActivity` and `ReaderScreen`.
3. A typeface set that can draw the content: a Latin and Cyrillic family with real weights, plus an
   Arabic family, with the Arabic face selected for Arabic content. Today both bundled fonts have
   229 glyphs, 0 Arabic and 0 Cyrillic, and only one weight.
4. A single text-scale mechanism: the user's text size multiplies the type scale once, in the theme,
   instead of per call site.
5. Token adoption in screens. `designTokens` is used in six files; raw `dp` literals appear by the
   hundred.
6. One component per job, listed in `COMPONENT_LIBRARY.md`, including the seven components that are
   missing today (`ReaderCard`, `ReadingHeader`, `SectionHeader`, `InlineBanner`, a two-action
   `EmptyState`, `SkeletonCard`, and an inline confirmation).

## 4. Recommended Compose libraries and APIs

No new dependency is needed for most of this. The list is ordered by value per line of change.

| Need | API or artifact | Why |
| --- | --- | --- |
| Page exactly one card per gesture | `LazyColumn` with `rememberSnapFlingBehavior(lazyListState)` from `androidx.compose.foundation.gestures.snapping` | The platform's own snapping gives one-item steps without taking the scroll gesture away from the list. Relevant to the paging work in flight. |
| Sentence selection and word lookup | `SelectionContainer`, `Text` with a `pointerInput` long-press, `AnnotatedString` annotations | Keeps the sentence one accessible node and one shaped run, which the per-word pills cannot do. |
| Screen reader structure | `Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }`, `customActions`, `mergeDescendants = true`, `stateDescription` | Fixes headings, status announcements, and the per-word node explosion. |
| Large fonts and variable heights | Content-driven heights, `Modifier.heightIn(min = ...)`, `WindowInsets.safeDrawing`, `Modifier.imePadding()` | Removes the fixed 174/380dp cards and the manual inset maths. |
| Reduced motion | A `CompositionLocal` reading `Settings.Global.ANIMATOR_DURATION_SCALE` | Nothing in the app honours the system setting today. |
| Theme and mode selection | Material 3 `SingleChoiceSegmentedButtonRow` | Correct control for `System / Light / Dark` and for the reading mode choice. |
| Colour and type roles | `MaterialTheme.colorScheme` roles only, `MaterialTheme.designTokens` for spacing, radii and motion | Enforces the token rule mechanically. |
| Locale-aware formatting | `java.time` formatters, `NumberFormat`, `stringResource`, `<plurals>` | Replaces `"%.2fx".format(...)` and English-only messages. |
| Per-app language | `android:localeConfig` plus the AndroidX `AppCompatDelegate.setApplicationLocales` path, or the platform API on Android 13+ | A language-learning app should let the interface language differ from the phone's. |
| Performance proof | `androidx.benchmark.macro` (Macrobenchmark) plus Baseline Profiles, and the Roborazzi screenshot tests already in the project | Motion and list changes need a release-build measurement, not an opinion. |
| Screenshot coverage | Roborazzi with Robolectric qualifiers for `ar`, `ru`, `night`, and a 200% font scale | The project already has Roborazzi wired; the coverage is the gap. |

Deliberately **not** recommended: `ui-text-google-fonts` (downloads fonts at runtime, which breaks an
offline reading app), any animation library, any new design-system framework, and any additional
icon pack. The app has what it needs.

## 5. Arabic and Russian localization requirements

Full detail in `LOCALIZATION.md`. The requirements, in order:

1. Extract about 206 hardcoded strings into `res/values/strings.xml`; type the view model's messages
   instead of pre-formatting English sentences (34 `getString` call sites).
2. Write plurals for Arabic (six categories) and Russian (four). The existing plural has two.
3. Bundle an Arabic family and a Cyrillic-capable Latin family, and select the Arabic face for Arabic
   content. Today both fonts cover Latin only.
4. Replace 16 directional icons with `Icons.AutoMirrored.*`.
5. Isolate embedded runs (numbers, Latin words) inside Arabic text with Unicode isolation characters.
6. Redesign word selection so the sentence stays one shaped run.
7. Add `android:localeConfig` and a language row in Settings.
8. Screenshot tests for `ar` and `ru` interface, light and dark, at 100% and 200% font scale.

## 6. Common UX mistakes to avoid

Each of these is present in the app today; the audit that names it is in brackets.

1. Explaining an interface in a paragraph instead of making it obvious (`words-saved.md`).
2. A setting that does not change the thing it names ("Always show translations", both reader
   audits).
3. Two or three names for one place (`words-saved.md`, `explore-feed.md`).
4. Debug affordances in the content's best position (`CARD #N` on every reading card).
5. Destructive actions as floating buttons over content (reader FABs).
6. Dimming text to create hierarchy (45% alpha in the reader).
7. Borders plus fill plus shadow on the same card (Explore cards).
8. Multiple actions with no labels in a row of icons (five icons in the reading card).
9. Error state inferred from English string prefixes (`DiscoverScreen.kt:238`).
10. Fixed heights and widths around variable text (`SavedScreen.kt:188`).
11. Horizontal carousels for lists that are really vertical lists (Words deck).
12. Toasts for things the user must notice (Settings confirmations).
13. An accessibility tree that mirrors the visual layout instead of the content (one node per word).
14. Motion that overshoots on layout size (bouncy expand).
15. Localization treated as a later task, which retrofits a cost into every screen.

## 7. Implementation recommendations

Ordered so that each step makes the next one cheaper, and so that the two critical failures are
removed before any visual polish is attempted.

**P0, the two criticals (small, surgical, do first):**

1. Remove alpha from text in the reader's focus effect; express focus with scale and surface tone.
   One file (`ui/UiExtensions.kt`) plus the two call sites.
2. Wire `showTranslationAlways` into both reader modes and make the default match the UI.
3. Delete the forced dark theme in `ReaderScreen.kt:65` and the hex literals in `MainActivity` and
   `ReaderScreen`.

**P1, the reading surface (the product):**

4. Redesign the reading card: sentence as text, translation on tap, actions in one overflow menu, no
   `CARD #N`, no per-word pills.
5. Remove the two FABs; move import and clear into the reading options sheet.
6. Make the reading mode visible and choose one mode as the primary.
7. Reading header as a component: title, back, overflow, token colours.

**P2, the system:**

8. One theme, one text scale, tokens in screens.
9. Fonts with Cyrillic and Arabic coverage.
10. Extract strings, type the view model messages, write plurals.
11. Consolidate components (`SectionHeader`, `SettingsRow` versus `AppListRow`, `AppSheet` everywhere,
    `AppChip` everywhere).
12. Motion: tokens only, no size springs, reduced-motion support.

**P3, proof and reach:**

13. Screenshot tests per audited screen: light, dark, `ar`, `ru`, 200% font scale.
14. Macrobenchmark and Baseline Profiles for the reading list and the Explore feed.
15. Per-app language setting, locale config, and the Arabic and Russian interface shipped together.
16. Navigation decision (four destinations versus five, one name per place), which is the owner's
    call.

## 8. Prioritized roadmap

| Priority | Work | Why now | Rough size |
| --- | --- | --- | --- |
| P0 | Reader contrast, dead setting, forced theme | Critical accessibility and functionality failures; blocks approval of the core screen | 1 short branch |
| P1 | Reading card and reading header redesign, FABs removed | The product's reason to exist; also removes the per-word accessibility failure | 1 branch, needs a screenshot review with the owner |
| P1 | Fonts with Cyrillic and Arabic coverage | Every Russian and Arabic sentence currently renders in a fallback face | 1 branch, plus a licence check |
| P2 | String extraction and typed messages | Blocks Arabic and Russian interface, and blocks fixing the error-state logic | 1 to 2 branches |
| P2 | One theme, tokens in screens, component consolidation | Removes the inconsistency that every future screen would inherit | 2 to 3 branches |
| P3 | Screenshot and benchmark coverage | Makes every later change provable instead of arguable | 1 branch, then per-screen |
| P3 | Navigation and information architecture decision | A product decision, not a design tweak: four destinations versus five, and one name per place | Owner decision, then 1 branch |

## 9. Approval request

The next step changes how the app looks and behaves on every screen, so it needs the owner's
approval before any code is written:

1. Redesign the reading card and header (P1 above), which removes `CARD #N`, the per-word pills and
   the two floating buttons, and changes how a sentence is presented.
2. Move the whole app onto one theme with one text scale.
3. Ship new fonts, which changes how every screen looks.
4. Reduce the bottom navigation to four destinations, and give each place one name.

None of these is a bug fix that can be made quietly. Each one is a visible change and each will come
with a screenshot of the rendered result before it is merged, as the owner requires.

## 10. What phase 1 changed

Nothing in `app/`. This phase added documentation only: the ten files in `docs/design/` and the five
audits in `docs/design/SCREEN_AUDITS/`.
