# UI Libraries

Scope: which libraries should this app use for its reading UI, feed, typography and review surfaces, given the stack it actually has on 2026-12-07.

Scoring: Fit /5 (how much this app needs it), Compat /5 (works with today's stack without a forced upgrade), Maintenance /5 (release activity and issue health), Cost /5 (license and money, 5 = free and permissive), Size+risk /5 (APK cost and integration risk). Total /25. Recommended 19+, Optional 13-18, Not recommended 12 or below.

## What the app has today (verified, S1b, S3)

| Area | Current | Note |
|------|---------|------|
| Compose | BOM 2024.09.00: ui/foundation/runtime 1.7.0, material3 1.3.0 | two years behind current stable (1.13.1 / 1.5.0) |
| Kotlin / AGP / KSP | 2.2.10 / 9.1.1 / 2.3.5 | Kotlin 2.5.0 and AGP 9.5.3 are current stable |
| Navigation | navigation-compose 2.8.9 | 2.10.2 current |
| Data | Room 2.7.0, Firebase BOM 34.12.0 (auth 24.0.1, firestore 26.2.0), Moshi 1.15.2, Retrofit 2.12.0, OkHttp 4.10.0 | |
| Images | Coil 2.7.0 | Coil 3.6.3 current |
| Auth | credentials 1.5.0, googleid 1.1.1, security-crypto 1.1.0-alpha06 | Credential Manager 1.6.0 current |

## Candidate table

| Library | Version verified | Problem it solves here | Fit | Compat | Maint | Cost | Size | Total | Verdict |
|---------|------------------|------------------------|-----|--------|-------|------|------|-------|---------|
| androidx.compose.material3:material3 | 1.5.0 (S5, S103) | the app's whole visual language; 1.5.0 adds M3 Text with TextAutoSize and the Expressive component set | 5 | 4 | 5 | 5 | 4 | 23 | Recommended |
| androidx.compose.ui:ui-text (via BOM) | 1.13.1 (S6) | LineBreak presets, TextAutoSize, LineHeightStyle.Mode.PerLine, justification behaviour for Arabic and Russian body text | 5 | 4 | 5 | 5 | 5 | 24 | Recommended |
| androidx.compose.material3:material3-adaptive-navigation-suite | 1.5.0 (S5) | one navigation pattern across phone, tablet, foldable; a reader benefits more than most apps | 4 | 4 | 5 | 5 | 4 | 22 | Recommended |
| androidx.paging:paging-compose | 3.5.3 (S14) | discovery feed with paging, placeholders and load states instead of hand-rolled offsets | 4 | 4 | 5 | 5 | 3 | 21 | Recommended |
| io.coil-kt.coil3:coil-compose | 3.6.3 (S27) | cover and inline images with memory/disk cache; Coil 2 is frozen at 2.7.0 (2024-07-17) | 4 | 5 | 5 | 5 | 3 | 22 | Recommended |
| androidx.work:work-runtime-ktx | 2.12.0 (S12) | background prefetch of articles, sync retries, review reminders | 4 | 5 | 5 | 5 | 4 | 23 | Recommended |
| androidx.datastore:datastore-preferences | 1.3.0 (S13) | replaces SharedPreferences for reader settings (font scale, theme, languages) | 4 | 5 | 5 | 5 | 5 | 24 | Recommended |
| androidx.room:room-runtime | 2.8.5 (S11) | single source of truth for articles, sentences, vocabulary, progress; already a dependency | 5 | 5 | 5 | 5 | 4 | 24 | Recommended |
| androidx.core:core-ktx | 1.19.1 (S17) | LocaleManagerCompat, BidiFormatter, TextUtils helpers | 5 | 5 | 5 | 5 | 5 | 25 | Recommended |
| org.jsoup:jsoup | 1.24.1 (S35) | already used for Wikipedia HTML; current release | 4 | 5 | 5 | 5 | 5 | 24 | Recommended (upgrade only) |
| com.google.mlkit:translate | ML Kit (S82, S83) | offline translation fallback and offline reading when the network is gone; `ar` and `ru` supported | 5 | 4 | 4 | 5 | 3 | 21 | Recommended |
| androidx.baselineprofile (Gradle plugin) | tooling, S68 | start-up and scroll performance, measured not guessed | 5 | 5 | 5 | 5 | 5 | 25 | Recommended |
| io.github.takahirom.roborazzi:roborazzi | 1.81.0 (S37) | screenshot tests for RTL, dark mode and 200% font scale in CI | 5 | 5 | 5 | 5 | 5 | 25 | Recommended |
| org.robolectric:robolectric | 4.18.1 (S36) | JVM tests already in use | 4 | 5 | 5 | 5 | 5 | 24 | Recommended |
| com.valentinilk.shimmer:compose-shimmer | 1.5.0 (S39) | skeleton cards while the feed loads | 3 | 5 | 4 | 5 | 5 | 22 | Optional |
| net.engawapg.lib:zoomable | 2.16.0 (S38) | pinch-zoom on illustrations inside articles | 2 | 5 | 5 | 5 | 5 | 22 | Optional |
| sh.calvin.reorderable:reorderable | 3.1.0 (S40) | reorder saved words or collections | 2 | 5 | 4 | 5 | 5 | 21 | Optional |
| dev.chrisbanes.haze:haze | 2.2.0 (S34) | blurred surfaces behind bars | 2 | 5 | 5 | 5 | 3 | 20 | Optional, with a legibility warning |
| com.google.dagger:hilt-android | 2.61 (S33) | DI if the architecture refactor happens; KSP-based, adds build time | 3 | 4 | 5 | 5 | 3 | 20 | Optional |
| io.insert-koin:koin-android | 4.x (S57 repo) | DI without codegen, smaller build cost than Hilt | 3 | 5 | 5 | 5 | 4 | 22 | Optional |
| org.jetbrains.kotlinx:kotlinx-serialization-json | 1.13.0 (S31) | replace Moshi (1.15.2, last published 2024-12-05) | 3 | 5 | 5 | 5 | 4 | 22 | Optional |
| com.squareup.okhttp3:okhttp | 5.5.1 (S29) | HTTP stack; 4.10.0 is old | 4 | 4 | 5 | 5 | 4 | 22 | Optional (upgrade with care) |
| com.squareup.retrofit2:retrofit | 3.0.0 (S28) | typed API calls | 3 | 4 | 5 | 5 | 5 | 22 | Optional |
| org.jetbrains.kotlinx:kotlinx-datetime | 0.8.0 (S42) | dates only if `java.time` desugaring is not wanted | 2 | 5 | 5 | 5 | 4 | 21 | Optional |
| androidx.webkit:webkit | 1.18.0 (S19) | in-app browser for source attribution | 2 | 5 | 5 | 5 | 4 | 21 | Optional |
| androidx.constraintlayout:constraintlayout-compose | 1.1.2 (S20) | complex layouts | 1 | 5 | 5 | 5 | 4 | 20 | Not recommended |
| androidx.compose.material:material-icons-extended | 1.7.8, last published 2025-02-12 (S7) | icon catalogue | 2 | 4 | 2 | 5 | 1 | 14 | Not recommended (frozen, heavy) |
| androidx.security:security-crypto | 1.1.0 (S16) | encrypted prefs | 2 | 4 | 3 | 5 | 4 | 18 | Not recommended for new work (see note) |
| google/accompanist | last push 2025-08-18 (S46) | permissions and pager helpers | 2 | 3 | 2 | 5 | 4 | 16 | Not recommended |
| LibreTranslate / Argos (self-hosted MT) | AGPL-3.0 / MIT (S59, S60) | server-side translation | 2 | 2 | 4 | 3 | 2 | 13 | Not recommended for this app |

## Notes that change the verdicts

1. Compose BOM upgrade is the gate. material3 1.5.0 and ui-text 1.13.1 assume the 2026 BOM. The app's Kotlin is 2.2.10 with the matching Compose compiler plugin, and no source states that 1.13.x requires a newer compiler, but this pairing is not documented as tested. Verify in a branch build before merging; the CI already builds every push (S1c).
2. `material-icons-extended` is frozen. Last publication 2025-02-12 (S7) while Compose moved to 1.13.1. It also ships thousands of vector icons. Keep the small `material-icons-core` set plus explicit drawables.
3. security-crypto: the app currently stores passwords with EncryptedSharedPreferences (S1d, AuthRepository.kt lines 58-72). That is a product decision to revisit, not a library upgrade. Firebase Auth already keeps the session; storing the password itself adds risk with no user benefit.
4. Coil 3 has a different package name and API (`coil3.*`), so the migration touches the 6 call sites that use Coil today (S1d).
5. Haze blur sits behind bars; over a reading surface it reduces contrast. If it is used at all, keep it off the text area.
6. Paging 3.5.3 and WorkManager 2.12.0 are AndroidX, free, and independent of the Compose version.
7. ML Kit translation is free but adds a dependency and downloads language models on demand; quality is described by Google as suitable for "casual and simple translations" with English as the pivot between non-English pairs (S82). That matters for Arabic to Russian, which is a real path in this app.
