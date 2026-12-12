# Screen audits

Each file audits one screen of Bilingual Reader against `../DESIGN_CONSTITUTION.md`, scores it with
`../UI_UX_EVALUATION_RUBRIC.md`, and cites a file and line for every finding.

The audits describe `main` at `7337cce`. Work in flight on other branches is not scored here.

| Screen | File | Score | Gate |
| --- | --- | --- | --- |
| Explore feed (For you) | `explore-feed.md` | 56.5 | Not approved |
| Reader, Bilingual Feed mode | `reader-bilingual-feed.md` | 45.0 | Not approved |
| Reader, Single Cards mode | `reader-single-cards.md` | 49.5 | Not approved |
| Words (saved vocabulary) | `words-saved.md` | 49.0 | Not approved |
| Settings | `settings.md` | 68.0 | Not approved |

Screens that exist but are not audited in phase 1, and why:

- `LibraryScreen` (1331 lines, the "Home" tab): the largest screen in the app. It needs its own pass.
- `PremiumOnboardingScreen` (1487 lines): the onboarding flow, a separate journey with its own
  screens and its own copy pass.
- `SignInScreen`, `SignUpScreen`, `VerificationPendingScreen`: auth. These are the closest to the
  design system already (they use `AppCard`, `AppButton`, `AppTextField` and tokens throughout).
- `WikipediaReaderComponent` ("Read Live"): a second reading surface, opened as an overlay from
  Explore. It reuses `SentenceItemView`, so the reader findings apply to it, but its own header,
  progress and font-size sheet need a dedicated audit.
- `DesignSpecimenScreen`: debug only.

## How to read an audit

Each audit has the same shape:

1. What the screen is for, and how the user reaches it.
2. What is in the code (components, states, sizes).
3. Findings, grouped as usability, visual, accessibility, performance, localization. Each one cites
   the file and line and says what it costs the user.
4. The scored table with evidence per category.
5. The shortest path to a passing score, in priority order.

## What every audit shares

Three findings recur on every screen, and they are fixed once rather than per screen:

1. The theme is applied per screen as well as at the root, and the reader overrides it to dark
   (`DESIGN_SYSTEM.md` section 1).
2. Strings are hardcoded, so no screen can be translated (`LOCALIZATION.md`).
3. The fonts cannot draw Arabic or Cyrillic (`DESIGN_SYSTEM.md` section 3).
