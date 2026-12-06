# PERFORMANCE_AUDIT.md

What is known about performance on `main` at `c60f244`, how each number was obtained, and what to measure next. Nothing in this document is estimated: where a measurement has not been taken, it says so.

---

## 1. Measurements taken

| Metric | Value | Method | Conditions |
| --- | --- | --- | --- |
| Cold start | median 3,957 ms | `adb shell am start -W`, 7 launches, median of the reported `TotalTime` | debug build, CI-class x86_64 emulator, no baseline profile, no release optimisation |
| APK size (debug) | 27,892,941 bytes | release asset `apk-c60f244` | includes all debug symbols, no shrinking |
| CI build+test wall time | ~35-40 min | Actions run durations | build job ~8 min, emulator job ~30 min |

The cold start figure is the most useful number in this document and also the most limited one: a debug build on an emulator measures the worst case, not the phone. It is a regression baseline - the same measurement repeated on the same emulator profile tells us whether a change made startup better or worse - and it is not a claim about what a user feels on a real device.

---

## 2. Startup path

`MainActivity.onCreate` does four things before the first frame: `enableEdgeToEdge()`, `FirebaseApp.initializeApp(this)`, creates the `ReaderViewModel` (which constructs the Room database, `SentenceRepository` and `FirestoreStoryRepository`), and starts collecting `currentUserFlow`.

Costs on that path:

1. **Firebase initialisation is on the main thread** and happens unconditionally, including for a guest who never signs in. Firebase Auth and Firestore together are the largest single contributor to cold start in apps of this shape.
2. **The ViewModel builds its dependencies synchronously.** Room's builder is lazy until first query, but `FirestoreStoryRepository` construction and the initial preference reads happen immediately.
3. **No baseline profile and no startup profile.** The app ships neither, so the first launch pays full JIT cost for Compose and Firebase. Baseline profiles are the single highest-leverage startup change available and cost no money.
4. **No splash API usage.** The default window background shows until Compose draws, so part of the perceived start is an unstyled blank.

---

## 3. Rendering and recomposition

- The ViewModel exposes ~40 state flows, and screens collect the ones they use with `collectAsStateWithLifecycle`, which is the correct pattern and limits recomposition scope.
- The two largest composables (`LibraryScreen` 1,316 lines, `PremiumOnboardingScreen` 1,466 lines) hold significant local state, so their recomposition scope is wide: a change to one piece of state can recompose large subtrees.
- Lists use `LazyColumn` / `LazyVerticalGrid` throughout, with keys in the main lists. The feed builds its cards in `ForYouFeed` and `BilingualFeedComponent` with different item composables, so the same data can be rendered two ways.
- 41 `animate*` call sites; the ones inside list items are the ones to watch for frame drops.
- No frame-timing measurement has been taken. `Macrobenchmark` with `FrameTimingMetric` on the feed scroll is the first thing to add.

---

## 4. Network

| Service | connect | read | write | overall call timeout | retry |
| --- | --- | --- | --- | --- | --- |
| `FeedSourcesService` | 30 s | 45 s | 30 s | none | none |
| `WikipediaAndTranslationService` | 20 s | 30 s | - | none | none |

Consequences:

- A single stalled host can hold a feed load for up to 45 s per source, sequentially per source. That is the mechanism behind the retry defect found on the infinite-scroll branch: offline, the footer spun for over a minute instead of failing.
- There is no HTTP cache. Every screen visit re-fetches. The Wikipedia path has a hand-rolled disk cache (`WikipediaCacheManager`) with a revision check, which is good, but the feed has no cache at all, so re-entering the Feed tab re-requests every source.
- Two clients, no shared connection pool configuration, no logging interceptor installed (the dependency is on the classpath).
- `withTimeout` is not used anywhere in `main`; the fix that adds a 20 s page timeout plus 6 s per source lives on `feat/infinite-scroll` and is not merged.

---

## 5. Storage and data

- Room holds saved words; queries go through `SentenceDao`. No query has been profiled; the DAO is small enough that this is unlikely to be a bottleneck at current data sizes.
- `fallbackToDestructiveMigration()` is a data-loss risk rather than a performance one, but it belongs in this list because the cheap fix (write the migration) also keeps the database small and predictable.
- `WikipediaCacheManager` writes full articles to internal storage with an index file; the index is read on every access to the offline list. Fine at tens of articles, linear scan at hundreds.
- Firestore reads happen per user document and per story list; there is no explicit source/cache policy, so behaviour depends on Firestore's defaults.

---

## 6. Memory

Not measured. No heap dump, no leak detection run, no `LeakCanary` in debug. The two risks visible in the code without a profiler:

1. `WikipediaCacheManager` is an `object` holding cached article metadata and an index - process-lifetime state that grows with use.
2. The reader holds full article text plus per-sentence translations in memory (`wikiTranslatedCount` of `wikiTotalSentences`), and the translation path builds chunk strings; long articles are the case to test.

---

## 7. Battery and background work

- `WikipediaBackgroundSync` prefetches articles. Its scheduling and its cost are not documented in code and have not been measured; whether it runs on a schedule or on demand matters for battery.
- No `WorkManager`; background work is coroutine-based inside the process, so it dies with the app rather than deferring.
- No wake locks, no location, no camera in use (the manifest requests only INTERNET and ACCESS_NETWORK_STATE, which is a good sign).

---

## 8. Build and artifact

- `isMinifyEnabled = false` and `isCrunchPngs = false` on the release type, which is unused anyway; the shipped APKs are debug builds at 26.6 MiB.
- Unused dependencies (Retrofit, Moshi and its codegen, navigation-compose) plus unused fonts and unused vector assets add to the artifact for no behaviour.
- No `android.enableR8.fullMode` configuration, no resource shrinking, no ABI splits - irrelevant while only debug builds ship, but all of it is required work before any Play release.

---

## 9. What to measure next, in order

1. **Macrobenchmark startup** on a release-like build: `StartupTimingMetric`, 10 iterations, report median and P90. This turns the 3,957 ms emulator number into something that means what a user feels.
2. **Baseline profile generation** and a before/after startup comparison with the same harness.
3. **Frame timing on the feed scroll** (`FrameTimingMetric`) - the feed is the heaviest screen and the one users sit on.
4. **Heap and leaks** with `LeakCanary` in debug plus one long reading session, then a heap dump comparing before and after.
5. **Firestore and network call counts** per session, to confirm the "no HTTP cache, re-fetch on tab switch" claim with numbers.
