# PROJECT_AUDIT.md

Bilingual Reader (`com.aistudio.storyreader.fklpwq`) - audit of the repository as it stands on `main` at commit `c60f244`, 7 December 2026.

Everything below was read from the repository or measured from a built artifact. Where a number is a measurement, the method and the conditions are stated. Where something was not measured, it says so.

---

## 1. What the product is

An Android reading app for language learners. You read Wikipedia articles or a feed of real articles in the language you are learning; any word can be tapped for a translation, and words you tap are saved for later review. There is a library of imported stories, a feed of external articles, a saved-words screen, and settings for languages, theme, font size and speech.

Shipped as debug-signed APKs published to GitHub Releases. There is no Play Store presence and no release-signed build in use.

---

## 2. Stack and versions

| Item | Value | Source |
| --- | --- | --- |
| Language | Kotlin 2.2.10 | `gradle/libs.versions.toml` |
| UI | Jetpack Compose, Compose BOM 2024.09.00, Material 3 | `libs.versions.toml`, `app/build.gradle.kts` |
| Build | AGP 9.1.1, Gradle wrapper pinned by CI to 9.3.1, KSP 2.3.5 | `libs.versions.toml`, `.github/workflows/android-ci.yml` |
| SDK | compileSdk 36 (minor 1), targetSdk 36, minSdk 24 | `app/build.gradle.kts` |
| Persistence | Room 2.7.0 (KSP), database version 6 | `data/LocalDatabase.kt` |
| Backend | Firebase Auth + Firestore, Firebase BOM 34.12.0 | `app/build.gradle.kts` |
| Auth | Credential Manager 1.5.0 + googleid 1.1.1 | `AuthRepository.kt`, `SignInScreen.kt` |
| Networking | OkHttp 4.10.0 directly, plus Retrofit 2.12.0 and Moshi 1.15.2 declared | `api/*.kt` |
| Images | Coil 2.7.0 | 3 files |
| HTML | jsoup 1.18.1 | 2 files |
| Crypto | androidx.security:security-crypto 1.1.0-alpha06 | `AuthRepository.kt` |
| Tests | JUnit 4.13.2, Robolectric 4.16.1, Roborazzi 1.59.0, Compose UI test | `app/build.gradle.kts` |

Size of the codebase: 55 Kotlin files, 16,047 lines, 1.5 MB of source. One module (`:app`).

Two version observations:

- Compose BOM 2024.09.00 is from September 2024 while the project builds with Kotlin 2.2.10 and AGP 9.1.1. It compiles, but the Compose libraries are roughly two years behind the toolchain and miss two years of Compose bug fixes and API additions.
- `androidx.security:security-crypto` is pinned to an alpha (`1.1.0-alpha06`). The library has been in alpha for years and is deprecated for new work. It is used only for the encrypted shared preferences that hold the remembered password (see section 8).

---

## 3. Repository layout

```
app/src/main/java/com/example/
  MainActivity.kt            482  single activity, auth gate, tab host
  viewmodel/ReaderViewModel  2044 the whole app state
  ui/                         ~7,900 lines across 19 screen/component files
  api/                        6 files: feed sources, Wikipedia, translation, cache, background sync, Gemini
  data/                       Room database, DAO, repository, Firebase layer, AuthRepository
  domain/usecases/            3 small use cases (XP, streak, onboarding)
  model/                      data classes
  util/                       language mapping, streak maths, wiki text cleaning, interest queries
  ui/theme/                   stock Material 3, no custom palette or type scale
scripts/e2e.sh                1,071 lines of adb-driven end-to-end script
.github/workflows/            android-ci.yml (build, unit tests, emulator, screenshots)
```

The largest files are also the most central: `ReaderViewModel.kt` (2,044), `PremiumOnboardingScreen.kt` (1,466), `LibraryScreen.kt` (1,316), `SettingsScreen.kt` (1,221), `BilingualFeedComponent.kt` (713), `AuthRepository.kt` (605), `ForYouFeed.kt` (583), `UserCloudRepository.kt` (578).

---

## 4. Screens and navigation

One activity, one `setContent`. Navigation is a `ReaderScreenType` enum held in `rememberSaveable` and a `when` in `MainAppContainer` (`MainActivity.kt:120` onward). Five tabs: Discover, Library, Feed, Saved, Settings. Reader and the Wikipedia reader are overlay states inside the same composition, not separate destinations.

`androidx.navigation:navigation-compose` is declared as a dependency and imported by zero files. There is no back stack for tabs; `BackHandler` sends every non-Discover tab back to Discover (`MainActivity.kt:127`).

Gate order before the tabs render: sign-in (`SignInScreen` / `SignUpScreen`), then email verification (`VerificationPendingScreen`), then onboarding (`PremiumOnboardingScreen`).

---

## 5. Data and state

- Room holds saved sentences (`SentenceDao`, `SentenceRepository`), version 6, with one explicit migration (5 -> 6) and `fallbackToDestructiveMigration()`.
- Firestore holds users, stories and per-user progress through `FirestoreStoryRepository` and `UserCloudRepository`.
- Wikipedia articles are cached to disk by `WikipediaCacheManager` (an `object` singleton) with an index file and a revision check.
- All UI state lives in `ReaderViewModel`: roughly 40 `MutableStateFlow` properties plus a handful of `mutableStateOf`. The ViewModel constructs its own dependencies in its constructor (`LocalDatabase.getDatabase(application)`, `SentenceRepository`, `FirestoreStoryRepository`), so nothing is injected and nothing is swappable in a test.

---

## 6. Dependencies: declared versus used

Declared and used: Compose, Material 3, Room, Firebase Auth, Firestore, Credential Manager, googleid, OkHttp, Coil, jsoup, security-crypto, coroutines, lifecycle.

Declared and **not used anywhere in the source** (zero imports):

- `retrofit` and `converter-moshi` - the network layer uses OkHttp plus `org.json` directly.
- `moshi-kotlin` and the Moshi KSP codegen - same reason.
- `androidx.navigation:navigation-compose` - navigation is the enum switch described above.

Declared but commented out in `app/build.gradle.kts` and still carrying version entries in `libs.versions.toml`: Accompanist permissions, all four CameraX artifacts, DataStore preferences, play-services-location, play-services-auth, firebase-ai.

Two font files ship in `app/src/main/res/font/` (`playfair_display.ttf`, `plus_jakarta_sans.ttf`) and are referenced by nothing since the return to stock Material typography.

Effect: a few hundred kilobytes of APK and a longer dependency graph for no behaviour, plus a maintenance trap - anyone bumping versions has to keep dead entries compiling.

---

## 7. Build, signing and release

- Two build types. `release` has `isMinifyEnabled = false`, no shrinking, no resource crunching, and points at `my-upload-key.jks` (absent locally; provided by environment variables in CI). The shipped artifacts are **debug** builds.
- `debug` signs with `debug.keystore`, restored in CI from the repository secret `DEBUG_KEYSTORE_B64`. The committed copy of that keystore was deleted from `main` on 6 December (commit `09f9df7`).
- Version identity is `versionCode = 1`, `versionName = "1.0"` and has never changed. Every APK installs as an upgrade of the same version, and nothing in the app or the release notes distinguishes builds except the commit hash in the file name.
- APK publishing: `release-apk.yml` on the `apk-release` branch checks out `main`, builds `assembleDebug` and publishes a GitHub release named `apk-<sha>`.
- The release build path has never been exercised end to end: no release-signed artifact, no minification, no baseline profile, no Play upload.

---

## 8. Security and secrets

- No credentials are committed. Firebase configuration arrives through `google-services.json` in CI and `.env` / `.env.example` through the Secrets Gradle plugin.
- `AuthRepository` keeps a remembered password in encrypted shared preferences (`androidx.security:security-crypto`), with a one-time migration from a legacy plaintext copy (`AuthRepository.kt:90`). Storing a password at all is a liability; the library that protects it is alpha and deprecated.
- Firestore rules and a small `firestore.test.js` exist at the repo root; there is no CI job that runs them.
- `allowBackup="true"` in the manifest, with backup rules present. A debug app that holds a remembered password is backed up unless the rules exclude it; worth confirming the rules do.

---

## 9. Testing and CI

- Unit tests: five files (`ExampleRobolectricTest`, `GreetingScreenshotTest`, `LanguageUtilsTest`, `StreakCalculatorTest`, `WikiTextCleanerTest`). They cover pure helpers plus one Roborazzi screenshot.
- Instrumented tests: none.
- CI (`.github/workflows/android-ci.yml`): unit tests, `assembleDebug`, publish compile errors to `ci-logs`, then a KVM-accelerated emulator that installs the APK and runs `scripts/e2e.sh`, uploading screenshots and publishing them to `ci-artifacts`. A run takes roughly 35-40 minutes.
- The e2e script is the real regression suite: 1,071 lines of `adb shell input tap` and `uiautomator dump`, driving 60+ screenshots. It is effective but brittle - it depends on fixed pixel coordinates for tab navigation and on exact button labels, and it fails silently by writing `NO ELEMENT` to `shots/notes.log` rather than failing the job.
- Consequence observed on 6 December: at commit `c45076d` the script still tapped the old "Continue as Guest" label, never got past the sign-in screen, and every later screenshot in that run was the same screen while CI reported success.

---

## 10. Measured numbers

| Measurement | Value | How |
| --- | --- | --- |
| Debug APK size | 27,892,941 bytes (26.6 MiB) | `apk-c60f244` release asset |
| Kotlin source | 55 files, 16,047 lines | `find`/`wc -l` over the tree |
| Cold start, debug build | median 3,957 ms over 7 launches | `adb shell am start -W` on the CI-class emulator, 6 December |
| CI wall time | ~35-40 min per run | run durations in Actions |
| `catch (e: Exception)` sites | 87 | grep over `app/src/main/java` |
| Hardcoded colour literals | 2, both the Google button | grep for `Color(0x`, `Color.Black/White` |

The cold start number is a debug build on an emulator with no baseline profile and no release optimisation; it is a floor for how bad the release build could be, not a measurement of a phone. It has not been compared against a release build because no release build exists.

---

## 11. Technical debt, ranked by risk

1. **One 2,044-line ViewModel owns the app.** 63 public functions, ~40 state flows, database, network, auth and preferences all in one class constructed by hand. Every screen depends on it, so no screen can be tested or changed in isolation, and merge conflicts concentrate in one file.
2. **No dependency injection.** Dependencies are built inside the ViewModel and inside screens. This is the root cause of the test gap: nothing can be substituted.
3. **Silent error handling.** 87 `catch (e: Exception)` blocks; several swallow failures into a log line. This class of bug produced a real defect on the infinite-scroll branch where a timeout was swallowed and the retry state never appeared.
4. **No request timeouts above the socket.** `FeedSourcesService` sets connect 30 s / read 45 s and `WikipediaAndTranslationService` sets 20 s / 30 s, and neither sets an overall call timeout or wraps calls in `withTimeout`. One slow source can hold a screen in loading for the sum of its socket timeouts.
5. **Destructive migration fallback.** `fallbackToDestructiveMigration()` is enabled on a database that holds the user's saved words. A schema change without a migration deletes their library silently.
6. **Version identity is frozen at 1 / "1.0"**, so no build can be told apart inside the app, and no upgrade path is exercised.
7. **Unused dependencies and dead assets** (section 6) inflate the APK and the dependency surface.
8. **The e2e suite can pass while proving nothing** (section 9). It is the only regression net and it fails open.
9. **No instrumentation tests and no benchmark module**, so performance claims rest on ad-hoc `am start -W` runs.
10. **Auth screens had no Surface** - fixed on 6 December (`c60f244`) after the dark-mode header rendered black-on-black at 1.08:1. The pattern (a screen that paints no background and relies on inherited content colour) is worth grepping for in other screens.

---

## 12. What this audit did not do

- No profiling: no CPU, memory, or frame-timing capture. The performance document lists what to measure first and how, not measured profiles.
- No release-build measurements, because the release build type is unused and unminified.
- No device matrix. All screenshots and timings come from a single emulator profile.
- No Firestore rules test run.
