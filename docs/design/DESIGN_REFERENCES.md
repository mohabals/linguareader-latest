# Design references

Only official, primary sources are used to settle a rule. Product examples are used for ideas, never
as authority. Every link below was fetched and resolved when this document was written (12 December
2026).

## 1. Official sources

| Source | Link | What we take from it | Status |
| --- | --- | --- | --- |
| Apple Human Interface Guidelines | https://developer.apple.com/design/human-interface-guidelines/ | Hierarchy, restraint, typography discipline, the idea that a reading surface should feel like paper rather than an app. Inspiration only. | Preference |
| Material Design 3 | https://m3.material.io/ | The Android component set, state layers, sheets, navigation bar, and the token model the app already uses. | Platform convention |
| Material 3 type scale | https://m3.material.io/styles/typography/type-scale-tokens | The scale in `Tokens.kt` derives from this. Sizes and line heights are checked against it. | Preference with platform weight |
| Material 3 colour system | https://m3.material.io/styles/color/system/overview | Role-based colour: a role, not a hex, is chosen per element. Contrast is a property of the pair. | Preference with platform weight |
| Material 3 accessibility | https://m3.material.io/foundations/accessible-design/overview | Contrast floors, touch targets, and the requirement that state is never carried by colour alone. | Requirement |
| Material 3 navigation bar | https://m3.material.io/components/navigation-bar/guidelines | Three to five destinations, one name per destination, labels always visible. | Requirement for the pattern |
| Jetpack Compose | https://developer.android.com/develop/ui/compose | The implementation baseline for everything in `COMPONENT_LIBRARY.md`. | Requirement |
| Compose text | https://developer.android.com/develop/ui/compose/text | Text styles, `TextDirection`, bidi, and font scaling behaviour. | Requirement |
| Compose accessibility | https://developer.android.com/develop/ui/compose/accessibility | Semantics, `mergeDescendants`, custom actions, headings, live regions. | Requirement |
| Android accessibility guide | https://developer.android.com/guide/topics/ui/accessibility | The platform's own accessibility checklist, including 48dp targets and content descriptions. | Requirement |
| Compose lazy lists | https://developer.android.com/develop/ui/compose/lists | Keys, `contentType`, and why a list must not be given a scroll gesture it does not own. | Requirement |
| Compose performance | https://developer.android.com/develop/ui/compose/performance/bestpractices | No work in composition, stable types, deferred state reads, sized images. | Requirement |
| Compose animation | https://developer.android.com/develop/ui/compose/animation/introduction | Which API for which change, and the cost of animating layout size. | Requirement |
| Localize your app | https://developer.android.com/guide/topics/resources/localization | String resources, plurals, RTL support, pseudo-locales. | Requirement |
| Per-app language | https://developer.android.com/about/versions/13/features/app-languages | A language setting inside the app, which this product specifically needs. | Requirement (Android 13+) |
| Nielsen Norman Group, 10 usability heuristics | https://www.nngroup.com/articles/ten-usability-heuristics/ | The vocabulary for the UX findings: visibility of status, match with the real world, user control, consistency, error prevention, recognition over recall. | Preference with strong evidence |
| WCAG 2.2 contrast minimum | https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum | 4.5:1 for body text, 3:1 for large text. Used for every measurement in `ACCESSIBILITY.md`. | Requirement |
| WCAG 2.2 target size minimum | https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum | The 24px floor in WCAG, and why this app holds itself to the stricter 48dp Android figure. | Requirement (floor), stricter internal rule |

### Platform requirement vs design preference

- **Requirement.** Contrast floors, touch target minimums, content descriptions for icon-only
  controls, screen-reader reachability, translatable strings, RTL correctness, and the platform's
  back behaviour. These are not negotiable by taste.
- **Preference.** Visual style, typeface choice, corner radii, the density of a card, whether the
  reader dims neighbours, how much chrome a screen carries. These are argued with reasons and settled
  by the owner.
- **Convention with weight.** Material 3 component shapes, navigation bar counts, sheet behaviour.
  Deviating is allowed, but the deviation is written down with its reason.

## 2. Products studied, and what to take

These are pattern observations, not measured sources. Take the principle, not the surface.

**Apple Books.** A reading surface that gets out of the way: one line of context, then text. Type
size, theme and line spacing are user controls that apply instantly and visibly. Take: the reader is
a document, not a dashboard; typography controls are first-class; the pager moves exactly one screen
per gesture.

**Duolingo.** Progress is visible and small, and a single action dominates each screen. Take: one
primary action per screen, and encouragement that does not interrupt. Do not take: celebration
overlays, streak pressure, or decorative mascots. This app has already removed celebration popups
once, and that was right.

**Headspace.** Calm comes from a restrained palette, generous space and one idea per screen. Take:
the spacing discipline and the calm dark base the app already has. Do not take: heavy illustration.

**Notion.** Information architecture that a user can predict: one name per object, consistent list
rows, no surprise navigation. Take: one name per place (this app has three names for the Words
screen), and uniform list rows (Settings and the rest of the app use two different rows today).

**X (Twitter), as the reference for the Explore layout the owner chose.** Single column, dense but
scannable, action row at the bottom of each card, source as a byline. Take: the single-column rhythm
and the bottom action row. Do not take: the engagement machinery, the aggressive density, or the
nine-line cards that result when a title, a translated title and a four-line excerpt are all shown.

**Material 3's own apps and samples.** For state layers, sheet behaviour, and the navigation bar with
its pill indicator, which the app already uses well.

## 3. How to cite in an audit

- A rule from a requirement source is quoted with its link and applied as written.
- A preference is attributed to its source and marked as a preference, then applied with a reason
  that mentions this app's users.
- A product example is described as an observation, never as proof that the pattern is correct.
- Nothing is copied wholesale. If a pattern is borrowed, the audit says what problem it solves here.
