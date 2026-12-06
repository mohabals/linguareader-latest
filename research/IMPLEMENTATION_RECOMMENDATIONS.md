# Implementation Recommendations

Research only: nothing here is implemented. Ordered by what unblocks the most with the least risk. Costs are effort estimates for this codebase, not quotes.

## Top ten

| # | Recommendation | Problem it solves | Why now | Source | Effort |
|---|----------------|-------------------|---------|--------|--------|
| 1 | Move every user-visible string into resources and add `values-ar` and `values-ru` | The app cannot be Arabic or Russian at all today: 10 strings, everything else in Kotlin | It blocks every other localization and design change, and it is invisible to users until done | S1e, S1d, S71 | L |
| 2 | Make the reading surface direction-aware per article, with bidi isolates around every dynamic fragment | Arabic content renders in an LTR layout with mixed-direction breakage | This is the core product promise, and it is a small, contained change once strings are out | S84, S85, S1d | M |
| 3 | Adopt a script-complete font strategy: Rubik for UI, Literata for Latin/Cyrillic reading, Noto Naskh Arabic for Arabic reading, subset at build time | Arabic falls back to OEM fonts; two bundled fonts are unused; typography is inconsistent | Cheap, reversible, and fixes the most visible quality gap in reading | S95a, S95k, S95l, S78 | M |
| 4 | Upgrade the Compose BOM to 2026.12.00 (ui 1.13.1, material3 1.5.0) in a branch, verify the build, then merge | The app is two years behind: no LineBreak tuning, no TextAutoSize, no per-line line height, no Expressive components | Every text and design improvement below assumes it | S2, S4, S102, S103 | M |
| 5 | Room becomes the single source of truth; Firestore becomes a batched sync channel | Four competing stores (Room, Firestore, SharedPreferences, JSON files) and a 50k reads/day free ceiling | Prevents the app from failing on quota and from losing progress offline | S74, S80, S81 | L |
| 6 | Add R8 and resource shrinking to release, plus a baseline profile and `profileinstaller` | 26.6 MB debug APK, unminified release, no profile | Free size and start-up wins, measurable in CI | S75, S76, S68 | S |
| 7 | Replace the local password store with Firebase persistence and re-authentication | Passwords are written to EncryptedSharedPreferences for "remember me" | Security liability with no user benefit | S1d (AuthRepository 58-72) | S |
| 8 | Add ML Kit on-device translation as the offline fallback behind the existing engine | Reading breaks without network; the current endpoint is undocumented and can throttle | Offline reading is a stated product priority, and `ar`/`ru` are supported | S82, S83 | M |
| 9 | Paging 3 plus Coil 3 for the discovery feed, with skeleton cards | Hand-rolled offsets and a frozen image loader | Feed quality is the second stated priority after reading | S14, S27, S39 | M |
| 10 | Split the 2,044-line ViewModel per screen and add an `AppContainer` for manual DI | Every screen depends on one state object; repositories are built inside the ViewModel | Makes the rest of the work safe; do it incrementally, feature by feature | S74, S47 | L |

## Waves

Wave 0, foundations (no visible change, unblocks everything)
1. Strings extraction plus locale scaffolding (item 1).
2. Lint baseline with `MissingTranslation`, `RtlHardcoded`, `SetTextI18n`.
3. R8 and resource shrinking, baseline profile, APK size recorded (item 6).
4. Remove the two unused font files.
5. Replace password storage (item 7).

Wave 1, reading experience (the product's core)
6. Compose BOM upgrade in a branch (item 4).
7. Font strategy and per-script typography (item 3).
8. Direction-aware reading surface and bidi isolation (item 2).
9. Tap-to-translate refinement: pressed state, reserved space, word selection into vocabulary.
10. Reading progress anchored to sentence index, not scroll offset.

Wave 2, discovery and feed
11. Paging 3, Coil 3, skeleton cards, explicit image sizes (item 9).
12. Story card redesign per DESIGN_INSPIRATION.md.
13. Onboarding reduced to three screens with language and interest selection.

Wave 3, vocabulary and review
14. Vocabulary capture from long-press, stored in Room.
15. Review sessions with a scheduler. FSRS is MIT (S58, S62); SM-2 is public domain. Start with a fixed-interval queue and add FSRS once the data model is stable.
16. Review reminders through WorkManager (S12), which needs the `POST_NOTIFICATIONS` permission on Android 13+.

Wave 4, architecture
17. Room as source of truth and batched Firestore sync (item 5).
18. Per-screen ViewModels and `AppContainer` (item 10).
19. Module split, namespace cleanup, Moshi to kotlinx.serialization if it pays for itself.

## Rejected, with reasons

| Rejected | Reason |
|----------|--------|
| Accompanist libraries | Last push 2025-08-18 (S46); the APIs the app needs are in Compose or AndroidX now |
| `material-icons-extended` as a long-term dependency | Frozen at 1.7.8 since 2025-02-12 (S7) and heavy |
| Haze blur behind the reading surface | GPU cost and reduced text contrast; optional only for bars |
| A custom rendering pipeline for text | Loses platform Arabic shaping and bidi |
| Self-hosted LibreTranslate or Argos | Needs a server; AGPL for LibreTranslate (S59); no budget for hosting |
| ConstraintLayout for Compose screens | Compose layout primitives are enough; extra dependency for no gain |
| Cloud Translation API | Paid, and he cannot pay |
| A new design system built from scratch | Conflicts with the platform typography and bidi work; his call, but it should sit on Material 3 tokens rather than replace them |

## Costs, stated plainly

- Money: zero for everything above. ML Kit translation, baseline profiles, R8, Room, Paging, Coil, WorkManager, the fonts (OFL) and the icons (Apache-2.0) are free. The only paid options considered (Cloud Translation, paid GitHub minutes, hosting) are excluded.
- APK size: fonts add roughly 300-500 KB after subsetting; R8, resource shrinking and deleting the unused fonts should offset much of it. Measure, do not assume.
- Firebase: the free tier is a hard ceiling (S80). Any sync design must respect 50k reads and 20k writes per day per project, shared by every user.
- Time: items 1, 5, 10 and 17 are the large ones. Items 6, 7 and 8 are small and high impact.

## Open questions that only he can answer

1. Arabic digits: Arabic-Indic (٠١٢٣) or Latin digits in Arabic text?
2. Should the UI language follow the system, the content language, or be chosen independently?
3. Is the app intended for Play distribution, or GitHub APKs only? This changes the release pipeline (AAB, signing, target API policy S88).
4. Vocabulary review: does he want a daily queue with reminders, or passive saved-word lists only?
5. Custom visual identity or Material 3 with app tokens? His 2026-12-07 direction change leaves this open, and it decides how much of DESIGN_INSPIRATION.md applies.

## Conflicts with standing decisions

- 2026-12-03: "plain Material 3, no custom theming" was revoked on 2026-12-07. This document assumes Material 3 as the base and keeps typography, bidi and reading-comfort findings independent of that choice.
- The dev program is running in parallel and owns app code. Everything here is a proposal for it, not a change made by this research task.
