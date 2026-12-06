# ARCHITECTURE_OVERVIEW.md

How Bilingual Reader is put together on `main` at `c60f244`, what each layer does, and where the seams are.

---

## 1. Shape of the app

One module (`:app`), one activity, one ViewModel, one Compose tree.

```
MainActivity (ComponentActivity)
  setContent
    MyApplicationTheme(darkTheme)
      MainAppContainer(viewModel)
        auth gate      -> SignInScreen | SignUpScreen | VerificationPendingScreen
        onboarding     -> PremiumOnboardingScreen
        tabs           -> Discover | Library | Feed | Saved | Settings
        overlays       -> ReaderScreen, WikipediaReaderComponent, bottom sheets
```

There is no navigation graph. `currentScreen` is a `ReaderScreenType` enum in `rememberSaveable`, and `MainAppContainer` renders the matching branch. Tabs therefore have no back stack: `BackHandler` collapses anything that is not Discover back to Discover (`MainActivity.kt:127`).

---

## 2. Layers

**UI (`ui/`, ~7,900 lines).** Compose screens and components. They read state from `ReaderViewModel` through `collectAsStateWithLifecycle` and call its functions directly. No screen holds business rules of its own beyond layout decisions, with two exceptions: `LibraryScreen` and `PremiumOnboardingScreen` carry a substantial amount of local state and flow logic, which is why they are the two largest files.

**State (`viewmodel/ReaderViewModel.kt`, 2,044 lines).** One `AndroidViewModel` owning everything: discover search, the story list, the feed, the Wikipedia reader, translation progress, the saved library, settings, auth state, XP and streaks, and the reader's own display state. About 40 `MutableStateFlow` properties are exposed directly (many as public mutable flows rather than `asStateFlow()`), and 63 public functions mutate them.

**Domain (`domain/usecases/`).** Three small classes - `AddXPUseCase`, `UpdateStreakUseCase`, `CompleteOnboardingUseCase`. They are called from the ViewModel but add little beyond a named function; the rest of the business logic lives in the ViewModel.

**Data (`data/`).**
- `LocalDatabase` (Room, version 6) with `SentenceDao` for saved words and `SentenceRepository` as the only accessor.
- `FirestoreStoryRepository` for the story catalogue and user stories.
- `UserCloudRepository` for the per-user document: XP, streak, preferences, saved state.
- `FirebaseManager` wrapping `FirebaseAuth` and `Firestore` construction.
- `AuthRepository` (605 lines) for sign-in, sign-up, guest mode, verification, password reset, account deletion, session persistence and a remembered-password store.

**Network (`api/`).**
- `FeedSourcesService`: Global Voices (WordPress REST per language), Wikisource, Wikipedia, with per-source paging.
- `WikipediaAndTranslationService`: search, article extracts, and chunked translation calls.
- `WikipediaReaderService`: turns an article into bilingual sentences.
- `WikipediaCacheManager`: an `object` that writes articles to internal storage with an index and a revision check for staleness.
- `WikipediaBackgroundSync`: prefetching.
- `GeminiClient`: a second translation path.
- `SentenceSplitter`: sentence segmentation.

All of it talks to public HTTP endpoints with OkHttp and parses with `org.json`. Retrofit and Moshi are declared but unused.

---

## 3. State management

The pattern is a single mutable-state object per concern, held in the ViewModel, collected by whichever screen is visible.

Strengths: one place to look, no event buses, no global singletons for UI state, and Compose recomposition is scoped to the flows a screen actually reads.

Weaknesses, in order of impact:

1. **No single source of truth across layers.** The same user data exists in Room (saved sentences), Firestore (`UserCloudRepository`), SharedPreferences (`isOnboardingCompleted`, `isRememberMeEnabled`, theme) and in-memory flows. Sync direction is decided case by case inside the ViewModel, so a failed write can leave the local and cloud copies disagreeing with no reconciliation pass.
2. **Public mutable flows.** Many `val foo = MutableStateFlow(...)` are exposed as-is, so any screen can write state that another screen owns. There is no compile-time boundary.
3. **Screens that own logic.** `LibraryScreen` (1,316 lines) and `PremiumOnboardingScreen` (1,466 lines) hold flow-level state that belongs in the ViewModel or a dedicated state holder, which makes them hard to test and hard to reuse.
4. **Process-death handling is partial.** Tab selection is `rememberSaveable`, but most ViewModel flows reset on process death and are re-derived from Room or Firestore on next launch. Where that re-derivation is missing, the user sees a flash of empty state.

---

## 4. Data flow, end to end

**Feed.** `ForYouFeed` observes `feedArticles`, `feedIsLoading`, `feedHasMore`. A snapshot listener in the ViewModel fires `loadMoreFeed()` near the end of the list; that calls `FeedSourcesService` per source with per-source offsets, maps results into `FeedArticle`, and appends. Marking as seen is written by the caller so a retry cannot duplicate it.

**Wikipedia read.** Search -> `WikipediaAndTranslationService.searchArticles` -> selection -> `fetchArticleExtract` -> `WikipediaReaderService` splits and translates -> sentences shown by `WikipediaReaderComponent`, with progress in `wikiTranslationProgress`. The finished article is written by `WikipediaCacheManager` for offline reading.

**Word tap.** Tapping a word opens the popup sheet, requests a translation (Gemini path or the chunked translation path depending on the caller), and on save writes a `SentenceCard` through `SentenceRepository` into Room. The same save also updates XP and streak through the use cases and, when signed in, syncs to Firestore.

**Auth.** `AuthRepository` is the only writer of session state. It exposes `currentUserFlow`, which the activity uses to decide between the auth gate and the tabs. Google sign-in goes through Credential Manager (`signInWithGoogle`), email through `createUserWithEmailAndPassword` / `signInWithEmailAndPassword`, guest through `loginGuest` with uid `guest_user_uid`. Guest adoption: local Room data is not keyed by uid, so it survives account creation, and XP/streak take the maximum of local and cloud (`ReaderViewModel.kt`, guest adoption block).

---

## 5. Database

Room, version 6, one DAO (`SentenceDao`). One explicit migration (5 -> 6, `LocalDatabase.kt:31`) and `fallbackToDestructiveMigration()` enabled.

The destructive fallback is the single most dangerous line in the data layer: the database holds the user's saved words and their review history, and any future schema change shipped without a hand-written migration silently wipes it.

---

## 6. Network layer

Two OkHttp clients, both created inline in the service that uses them:

| Client | connect | read | write | call timeout |
| --- | --- | --- | --- | --- |
| `FeedSourcesService` | 30 s | 45 s | 30 s | none |
| `WikipediaAndTranslationService` | 20 s | 30 s | - | none |

There is no shared client, no interceptor for retries or auth, no caching policy at the HTTP layer (the Wikipedia cache is a hand-rolled disk cache), and no overall call timeout, so a stalled source can hold a request for the full socket timeout. The logging interceptor is on the classpath but not installed on either client.

The infinite-scroll work on `feat/infinite-scroll` adds a 20 s `withTimeoutOrNull` per page plus 6 s per source, which is the right shape; that fix is not on `main`.

---

## 7. Auth and session

- Session: Firebase `currentUser` plus a `UserModel` in memory and in SharedPreferences for guest and offline cases.
- Guest is a first-class session (`guest_user_uid`), counts as logged in, and is verified by construction, so it passes the verification gate.
- Email accounts land on `VerificationPendingScreen` until the address is verified; that screen is pre-existing behaviour, not new.
- A remembered password is stored in encrypted preferences. This is a liability worth removing in favour of Credential Manager, which already covers the Google path.
- `AuthRepository` also owns account deletion, including a recent-login re-auth path for Firebase.

---

## 8. Error handling

The dominant pattern is `try { ... } catch (e: Exception) { Log.e(...) }`, 87 sites. Consequences:

- Failures are frequently invisible to the user, or surface as an empty list rather than an error state.
- `CancellationException` is caught by the same blocks, which breaks structured concurrency: a cancelled coroutine continues instead of unwinding. This is exactly the class of bug that hid the feed retry failure until it was traced.
- There is no typed error model. A screen cannot distinguish "offline" from "server returned 500" from "parsing failed".

---

## 9. Testability and seams

What exists: pure helpers in `util/` are tested (`LanguageUtils`, `StreakCalculator`, `WikiTextCleaner`), plus one Roborazzi screenshot of a greeting.

What blocks more: the ViewModel builds its own dependencies, screens reach into the ViewModel directly, and the network clients are constructed inside services. Introducing constructor injection for the ViewModel's four collaborators (database/DAO, `SentenceRepository`, `FirestoreStoryRepository`, `AuthRepository`) is the smallest change that unlocks real unit tests, and it does not require a DI framework.

---

## 10. Seams worth preserving

These are load-bearing and should not be disturbed by a redesign:

- The single `AuthRepository` session source and the `currentUserFlow` contract that the activity gate reads.
- `ReaderScreenType` tab identity and `rememberSaveable` restore across rotation and process death.
- The `SentenceCard` schema and `SentenceDao` contract, since saved words are the user's data.
- `WikipediaCacheManager`'s on-disk format and index, since cached articles are readable offline.
- The public endpoints and their per-source paging offsets in `FeedSourcesService`.
