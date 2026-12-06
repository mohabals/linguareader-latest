# Architecture Research

Scope: how this codebase is organised today, what breaks as it grows, and a staged target that fits a one-developer-plus-agents project with no budget.

## Current state (verified, S1)

| Aspect | Today | Evidence |
|--------|-------|----------|
| Module layout | one `:app` module, package `com.example`, applicationId `com.aistudio.storyreader.fklpwq` | S1a |
| UI | single Activity, Compose, screens as top-level composables, navigation held in `MainActivity` state | S1d |
| State | one `ReaderViewModel` with 40+ public flows, 2,044 lines | S1d |
| Auth API | callback style, `fun login(..., onFinished: (Result<UserModel>) -> Unit)` | S1d |
| DI | none; ViewModel constructs `SentenceRepository`, `FirestoreStoryRepository`, `AuthRepositoryImpl` directly | S1d |
| Data sources | Room (`LocalDatabase`), Firestore per-user subcollections, SharedPreferences (`reader_settings`, `wiki_cached_index`), JSON files per article | S1d |
| Secrets | user passwords in EncryptedSharedPreferences, plus Firebase Auth | S1d, AuthRepository.kt 58-72 |
| Strings | 10 strings in `strings.xml`; the rest hardcoded in Kotlin | S1e |
| Errors | ad hoc: nullable strings in flows, `Result` only on auth callbacks, a `FirestoreErrorHelper` for codes | S1d |
| Tests | 5 unit test files, Roborazzi screenshot tests, an emulator e2e script in CI | S1c |

## Problems, ranked by cost of leaving them

1. No single source of truth. Room, Firestore, SharedPreferences and JSON files each hold part of the user's reading state. Progress can disagree with itself after an offline session, and nothing decides which copy wins. Platform guidance is explicit that the data layer is the source of truth and the UI derives from it (S74).
2. Password storage. Storing the user's password locally to implement "remember me" is unnecessary with Firebase Auth and adds a real security liability (S1d). Replace with Firebase persistence plus optional re-authentication.
3. The god ViewModel. 2,044 lines and 40+ flows means every screen depends on the whole state object, and any change risks unrelated regressions. Split per screen with a state holder per destination.
4. Callback auth. `onFinished: (Result<...>) -> Unit` in a Compose screen is how you get state updates after the composition is gone. Replace with suspend functions and a state flow per auth screen.
5. No DI. Constructing repositories inside the ViewModel makes testing and swapping implementations hard, and it hides the Firebase dependency graph.
6. Package and namespace drift: `namespace = "com.example"` while `applicationId = "com.aistudio.storyreader.fklpwq"`. Harmless today, confusing for `BuildConfig`, R class imports and any future module split.
7. i18n debt. Hardcoded English in 15.8k lines is the largest single blocker to the Arabic and Russian experience he asked for (see LOCALIZATION_RESEARCH.md).

## Target architecture (recommendation, not verified fact)

```
:app                 wiring, MainActivity, navigation graph
:core:model          pure Kotlin models (Article, SentencePair, VocabItem, Progress)
:core:data           repositories, Room, Firestore sync, DataStore settings, WorkManager
:core:designsystem   theme, typography per script, spacing, shared components
:core:ui             shared composables (sentence row, progress bar, empty state)
:feature:reader      reading surface, tap-to-translate, progress
:feature:discover    feed, story cards, search, interests
:feature:library     saved items, collections
:feature:review      vocabulary review (FSRS)
:feature:auth        sign in, sign up, guest
:feature:settings    preferences
```

Rules that make it worth the split:
- One direction of data: UI -> ViewModel -> repository -> data sources. UI never touches Firestore or Room.
- Repositories expose `Flow<T>` and `suspend fun` only; no callbacks.
- Room is the source of truth; Firestore sync is a `WorkManager` job that writes into Room.
- Settings live in DataStore, not SharedPreferences.
- Every screen owns a state class (`ReaderUiState`) with loading, content, empty and error variants.
- Errors are typed (`AppError` sealed class) and mapped once, not per screen.

## Migration order (each step is shippable)

1. Extract strings (no behaviour change), add `values-ar` and `values-ru` scaffolding. See LOCALIZATION_RESEARCH.md.
2. Introduce `AppContainer` for manual DI: one object that builds Room, Firebase, OkHttp, repositories. Delete the in-ViewModel construction.
3. Replace auth callbacks with suspend functions and a per-screen state holder.
4. Make Room authoritative for articles, sentences and progress; add a sync worker that pulls Firestore into Room and pushes local changes in batches.
5. Split the ViewModel per feature, starting with Discover (it has the fewest dependencies) and ending with Reader.
6. Only then split modules; moving packages before the state model is fixed multiplies the merge cost.
7. Rename `namespace` to match the applicationId when the module split happens, not before.

## Choices worth stating explicitly

- DI: Hilt 2.61 (S33) or Koin (S57). Hilt is the platform-blessed option and is what Now in Android uses (S47); Koin avoids KSP build cost. For this project, manual `AppContainer` first, then Hilt if the module count grows. Adding Hilt during the current design work is a build-time tax with no user-visible benefit.
- JSON: Moshi 1.15.2 is stable but last published 2024-12-05 (S30); kotlinx.serialization 1.13.0 is current (S31). Migration is mechanical but touches every model. Do it with the module split, not before.
- HTTP: OkHttp 5.5.1 and Retrofit 3.0.0 are current (S29, S28). Upgrade as one unit and re-test the Wikipedia and translation paths, which parse loosely-typed JSON.
- Dates: `java.time` needs API 26 or core library desugaring with minSdk 24 (S1a). Either enable desugaring or use kotlinx-datetime 0.8.0 (S42).
- Reference: Now in Android (S47) is the maintained, official sample for exactly this shape: layered modules, Room as source of truth, Hilt, DataStore, Paging.

## Testing

Keep the current CI shape (unit tests, Roborazzi screenshots, emulator tour, S1c) and add:
- unit tests for sentence splitting and alignment (pure Kotlin, fast),
- Roborazzi renders in RTL and at 200% font scale (see LOCALIZATION_RESEARCH.md),
- one emulator test per critical path: open article offline, tap to translate, save word, resume position.
