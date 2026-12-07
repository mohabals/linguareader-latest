# IMPROVEMENT_ROADMAP.md

A prioritised plan derived from the other four audit documents. Each item states why it matters, what it touches, how it is verified, and what it costs. Items are ordered so that each phase leaves `main` green and shippable.

**Direction settled on 7 December 2026.** The plain-Material-only rule was revoked: the project now has full authority over its visual identity, so the design system in Phase 2 may define its own colours, type scale, spacing, radii and component styles instead of inheriting stock Material 3 defaults. It must be built as tokens and reusable components, not per-screen styling. The first deliverable is a rendered specimen of the tokens and core components in light and dark, reviewed before any screen is restyled. The taste rules from the brief still govern: restraint, hierarchy, consistency; no gradients or shadows for their own sake, no decorative animation.

---

## Phase 0 - Correctness and safety (start now, no design decisions)

| # | Item | Why | Verification | Size |
| --- | --- | --- | --- | --- |
| 0.1 | Replace `fallbackToDestructiveMigration()` with real migrations | A schema change can wipe the user's saved words | Migration test in Robolectric; Room schema JSON committed | S |
| 0.2 | Add an overall call timeout and `withTimeout` to every network call; stop catching `CancellationException` | The retry bug that hid for hours was exactly this | Unit test with a stalled fake client; e2e retry shot | S |
| 0.3 | Introduce a typed error model (`Result`/sealed error) for the feed, Wikipedia and translation paths | 87 blanket catches make failures invisible | Each screen shows an explicit error state; unit tests per path | M |
| 0.4 | Give every screen a `Surface` root with a themed background | The auth header was invisible at 1.08:1 for exactly this reason | Contrast measured from CI screenshots for every screen | S |
| 0.5 | Make the e2e suite fail loudly: exit non-zero on missing elements, and assert a required shot list | It reported success on a run that never left the sign-in screen | A deliberately broken build must turn CI red | M |
| 0.6 | Version identity: `versionCode` from CI run number, `versionName` from the commit | No two builds can currently be told apart inside the app | Settings shows the build; two APKs install as an upgrade | S |

## Phase 1 - Structural work (direction-independent)

| # | Item | Why | Verification | Size |
| --- | --- | --- | --- | --- |
| 1.1 | Constructor-inject the ViewModel's collaborators (DAO, `SentenceRepository`, `FirestoreStoryRepository`, `AuthRepository`) | Nothing is testable today; this is the smallest change that unlocks tests | First ViewModel unit tests with fakes | M |
| 1.2 | Split `ReaderViewModel` (2,044 lines, 63 functions) into feature state holders: Feed, Reader, Library, Settings, Auth | Every change collides in one file; wide recomposition scope | Each holder tested; screens unchanged | L |
| 1.3 | Move business logic out of `LibraryScreen` and `PremiumOnboardingScreen` into those holders | Two screens own flow-level logic they cannot test | Screen composables become pure layout over state | M |
| 1.4 | Expose read-only state (`asStateFlow()`) instead of public mutable flows | Stops screens writing each other's state | Compile-time; no behaviour change | S |
| 1.5 | Remove unused dependencies (Retrofit, Moshi + codegen, navigation-compose) and unused fonts | Smaller artifact, fewer things to bump | APK size before/after; build green | S |
| 1.6 | One shared OkHttp client with the logging interceptor, cache policy and timeouts | Two ad-hoc clients today; no HTTP cache means every tab switch re-fetches | Network call count per session, measured | M |

## Phase 2 - Design system

Direction settled; start after the audit lands and the specimen is reviewed:

- Tokens for colour, type, spacing, radius and elevation in one place, consumed by components rather than literals at call sites.
- Shared components for: app bar, section header, card, list row, primary/secondary/text button, text field, bottom sheet, loading state, empty state, error state with retry.
- Replace the bespoke loading/empty/error blocks on Discover, Library, Feed, Saved and the readers with those components.
- One feed card implementation replacing the two that exist today.
- Contrast and touch-target rules encoded as component defaults, so a new screen cannot ship the black-on-black defect.

## Phase 2.5 - Data durability (the next data-layer item, after the specimen is approved)

| # | Item | Why | Verification | Size |
| --- | --- | --- | --- | --- |
| 2.5.1 | Real cloud restore: on sign-in, download the account's progress, groups, stories and sentences and merge them with what is on the device | The cloud mirror only uploads; nothing is ever read back, so a new phone or a reinstall starts empty. The JSON export is a manual bridge, not a fix | Sign in on a wiped device and get the library back; a second device shows the same saved words | L |
| 2.5.2 | Upload sentences, saved words, activity logs and achievements, and make `updateSentenceSaved` create the document it updates | Four repository writers have no callers; the only sentence write updates a document that was never created | Firestore documents exist for a saved word after saving one | M |
| 2.5.3 | Replace `fallbackToDestructiveMigration` with real migrations before any schema change (same as 0.1, blocking once the data layer is touched) | A schema change can wipe the saved words | Migration test in Robolectric | S |

Manual bridge that exists now: Settings > Backup & Restore writes one JSON file holding all seven tables plus the settings, and reads it back on a fresh install.

## Phase 3 - Screen implementation

Order by user impact and by how much of the design system each screen exercises:

1. Sign in / sign up / verification (small, already rebuilt, sets the pattern).
2. Discover (the landing surface).
3. Feed (the heaviest screen, two implementations to unify).
4. Reader and Wikipedia reader (the core value; keeps its RTL handling).
5. Library and Saved.
6. Settings.
7. Onboarding (1,466 lines, its own visual language).

Each screen: layout and component adoption, all four states (loading, empty, error, content), contrast measured, touch targets checked, verified in CI screenshots in light and dark before it is called done.

The order being worked on main from 7 December 2026 is: sign in / sign up, then Home, then Discover, then Reading (feed and saved), then Reviews, then Settings. The app root moved onto the design system theme in the same pass, so every screen inherits its palette and type while its own layout is still the old one; each remaining screen's turn is judged on whether that inherited look survives it.

### Rollout log

- 7 Dec 2026 - Auth (sign in, sign up) moved onto the design system: each screen wraps itself in `DesignSystemTheme` so the rest of the app keeps its current look until its own turn, the app name uses the display face, the form sits in one `AppCard`, fields and buttons are the shared `AppTextField` / `AppButton`, and the Google button stays the standard white one. `AppTextField` gained optional keyboard options, visual transformation and a trailing icon so password fields stay in the system. Verified from CI screenshots in light and dark, contrast measured from the rendered pixels.
- 7 Dec 2026 - Home (LibraryScreen) moved onto the design system: the stat tiles sit on `AppCard`, the two primary actions use `AppButton` filled and tonal, the category card and spotlight cards keep their layout on the new surfaces. The same pass moved the app root from the old `MyApplicationTheme` onto `DesignSystemTheme`, and made `DesignSystemTheme` publish `LocalIsDarkTheme`, because until then the page background and the bottom navigation bar behind every screen were still painted by the old theme.

## Phase 4 - Performance

1. Macrobenchmark startup on a release-like build, then a baseline profile, then re-measure. Target: a measured improvement, reported as a before/after pair on the same harness.
2. Frame timing on the feed scroll.
3. Firebase initialisation moved off the critical path (lazy init behind first use).
4. An HTTP cache for the feed so returning to the tab does not re-fetch.
5. Leak check on a long reading session.

## Phase 5 - Testing and quality gates

1. Unit tests per state holder and per service (target: the feed parsing, paging and retry paths first, since they have produced every real defect so far).
2. Compose UI tests for the four critical journeys: guest entry, email sign-in, read an article and save a word, feed scroll to the end.
3. Instrumented smoke test on the emulator in CI.
4. The hardened e2e suite as the visual regression net, with a required screenshot manifest.

---

## What this roadmap deliberately does not do

- It does not rewrite the architecture. The current shape (single activity, single ViewModel, Compose, Room, Firestore) is workable; the changes above are surgical.
- It does not add libraries beyond what each row justifies. No DI framework, no Paging, no new UI kit: the existing stack can carry every item above.
- It does not change authentication behaviour, remove screens, or touch the signing and release rules in force.
- It does not restyle more than one screen at a time. The restyle started on main on the owner's instruction on 7 December 2026: one screen per commit, each verified from CI screenshots before the next one starts.
