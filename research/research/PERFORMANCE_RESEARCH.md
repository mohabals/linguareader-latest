# Performance Research

Scope: what limits this app's speed today, what the platform offers for free, and what to measure before and after. Every "current" fact is read from the repo at c60f244 (S1).

## Current state, measured from the source

| Item | Observed | Source |
|------|----------|--------|
| Code size | 15,852 Kotlin lines in one module; ReaderViewModel 2,044 lines; SettingsScreen 1,221; LibraryScreen 1,316; PremiumOnboardingScreen 1,466 | S1d |
| Minification | `isMinifyEnabled = false` on release; no `shrinkResources` | S1a |
| Baseline profile | none in the repo; no macrobenchmark module; no `profileinstaller` dependency | S1b |
| Lint | no `lint {}` block, so no `abortOnError`, no baseline file | S1a |
| Resource config | no `resConfigs` / locale filters, no density or ABI filters | S1a |
| APK size | 26.6 MB debug APK on the latest release (LinguareaderLab-a74e59b.apk) | S1f |
| State | 40+ public `MutableStateFlow`s on one ViewModel, mutated from many screens | S1d |
| Persistence | Room plus per-user Firestore subcollections plus SharedPreferences plus JSON files in internal storage | S1d |
| Translation | `translate.googleapis.com/translate_a/single?client=gtx`, 50-sentence chunks, 250 ms delay between chunks, JSON parsed with `org.json` | S1d |
| Article cache | JSON file per article in internal storage plus a SharedPreferences index, `cacheVersion` 3 | S1d |
| Images | Coil 2.7.0, 6 call sites | S1d |
| Lists | `LazyColumn` in 6 screens | S1d |
| Compose compiler | Kotlin 2.2.10, strong skipping on by default since 2.0.20 (S87) | S87 |

## Findings, in priority order

### 1. Firestore free quota is a hard ceiling, and the data model spends it fast
The project is on Firebase's free tier. Firestore allows one free database per project with 1 GiB stored, 50,000 document reads per day, 20,000 writes per day, 20,000 deletes per day and 10 GiB/month egress (S80). The app stores every story, sentence, activity log and achievement under `users/{uid}/...` (S1d, UserCloudRepository.kt). Reading a library of 40 stories with 60 sentences each is about 2,400 documents per open if nothing is cached locally, which is roughly 20 sessions per day before the quota is gone and every user starts seeing failures. Offline persistence is on by default on Android and the cache answers reads, which helps only if the code asks for cached data first (S81).

Recommendation: Room becomes the source of truth for reading, and Firestore becomes a sync channel. Read with `Source.CACHE` when offline, write in batches, and keep sentence rows in a single document per story instead of one document per sentence. This is an architecture change, not a library choice, and it is the single largest reliability win available at zero cost.

### 2. No baseline profile, no minification, no measured start-up
Baseline Profiles are the supported way to precompile the hot code path; the overview lists AGP 9.1 support, `androidx.profileinstaller:profileinstaller:1.4.1` and macrobenchmark 1.5.0 as current (S68). The app has none of it, and release builds are unminified (S1a), so both start-up and scroll pay for code that could be precompiled and shrunk (S75, S76). With a 26.6 MB debug APK, R8 plus resource shrinking plus font cleanup is likely to remove several megabytes; treat that as an estimate until measured.

### 3. Recomposition surface is wide
One ViewModel exposes 40+ flows that screens collect independently (S1d). Every write to a shared flow can invalidate screens that only needed one field. The platform guidance is to derive values close to use with `derivedStateOf` / `computedStateOf` and to keep state reads inside the smallest composable scope (S69). Strong skipping is already on (S87), so the remaining cost is state shape, not compiler settings.

### 4. Network work is unbounded and uncached at the HTTP layer
The translation call is an undocumented Google endpoint with no key, no SLA and no cache headers the app controls (S1d). Each article re-translation is a fresh set of GETs. OkHttp 4.10.0 is used through Retrofit without a configured disk cache (S1d). Recommendation: keep the existing JSON cache, add an OkHttp `Cache` with a size limit, dedupe in-flight requests per article+language, and add ML Kit on-device translation as the offline fallback (S82). Also treat the unofficial endpoint as a risk: it can throttle or disappear, and Google's terms for it are not published.

### 5. Images and feed
Coil 2.7.0 is frozen (last published 2024-07-17, S26). Coil 3.6.3 is current (S27) with the same caching model and better Compose integration. Feed cards should request explicit sizes so the memory cache holds screen-sized bitmaps rather than originals. Paging 3.5.3 (S14) replaces hand-rolled offsets and gives load states for free.

### 6. Start-up
`enableEdgeToEdge()` is called and the theme resolves before `setContent` (S1d). Firebase initialisation, dynamic colour lookup and font loading all happen on the first frame path. Measure with macrobenchmark `StartupTimingMetric` (S68) rather than guessing; report `reportFullyDrawn()` for the first meaningful content.

### 7. Text layout cost in the reader
A bilingual reader lays out every sentence twice (original and translation) and re-measures on every tap-to-translate state change. Compose 1.13 adds `LineHeightStyle.Mode.PerLine` and a per-composable `LazyLayoutCacheWindow` (S102), both of which help long mixed-size paragraphs. Until the BOM is upgraded, keep translation text in a separate composable so a reveal does not re-measure the whole sentence list.

## Measurement plan (free, uses the existing CI)

1. Add a `benchmark` module with macrobenchmark 1.5.0 (S68) and record start-up and scroll jank on the API 34 emulator already used in CI (S1c). Emulator numbers are indicative, not authoritative; note that in results.
2. Generate a baseline profile with the AGP 9.1 flow (S68) and ship `profileinstaller`.
3. Turn on R8 and resource shrinking for release (S75) and record APK size before and after. Keep `isCrunchPngs = false` only if PNG crunching measurably hurts.
4. Add a lint baseline and fail the build on new `MissingTranslation`, `RtlHardcoded` and `SetTextI18n` findings once localization starts.
5. Track Firestore usage in the console during a scripted session to confirm the read model change actually reduces reads.

## What not to optimize
- Do not chase Compose compiler flags: strong skipping is already default (S87).
- Do not add a blur layer for looks; it costs GPU on mid-range devices and hurts text contrast (see UI_LIBRARIES note on Haze).
- Do not move to a fully custom rendering pipeline for text. The platform text stack already handles Arabic shaping and bidi; custom layout would lose it.
