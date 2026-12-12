# UX guidelines

The rules for behaviour, structure and words, with the places in this app where they are not yet
met.

## 1. The user and the journeys

The user is a learner reading in a target language (Spanish, Russian, others) with a native language
(English, Arabic) shown underneath. Two journeys matter more than the rest:

**Journey A, open the app and read something now.**
Launch, land on Explore, tap an article, read it sentence by sentence with translations on demand,
leave, come back where they were.

**Journey B, find a word or a sentence again.**
Save a sentence or a word, later open Words, find it, review it.

Everything else (auth, onboarding, interests, settings, import) is support. Support flows must not
be allowed to interrupt Journey A. Today the reading screen carries an import sheet, a clear-story
confirmation and two floating action buttons on top of Journey A.

## 2. Information architecture and navigation

Current shell (`MainActivity.kt`): five bottom destinations, `Explore`, `Home`, `Reading`, `Words`,
`Settings`. `Reading` is the only tab whose bottom bar is hidden (`MainActivity.kt`, the
`if (currentScreen != ReaderScreenType.FEED)` guard), so the reader is a mode, not a tab.

Problems to settle before any visual work:

1. **Two names per destination.** `Home` is the library screen, whose header reads
   `MY STORIES HOME` and `Collections Deck`. `Words` opens a screen titled `STARRED VOCABULARY
   REVIEWS` with the subtitle `Vocabulary`. A user cannot build a map of an app whose places have
   two names each.
2. **Five tabs for a reading app.** Material guidance for bottom navigation is three to five
   destinations, and every extra destination costs a permanent slice of the screen and of attention.
   The plausible reduction is four: `Explore`, `Reading`, `Words`, `Settings`, with the library
   reachable from Reading and from Explore. This is a product decision for the owner, not a design
   tweak.
3. **The reader is entered from Explore, not from the Reading tab.** Tapping an article sets the
   active story and switches to the reading tab, which then hides the dock. The result is a tab that
   appears and immediately takes its own navigation away. Either the reader is a full-screen
   destination with its own back affordance (it has one: the arrow at the top left), or it is a tab
   that behaves like one.
4. **Headers in shout.** Screen headers are set as all-caps eyebrows: `MY STORIES HOME`,
   `BILINGUAL STORY FEED`, `READING: <TITLE>`, `STARRED VOCABULARY REVIEWS`,
   `APPLICATION CONTROL PANEL` (`MainActivity.kt`). `APPLICATION CONTROL PANEL` is machine language.
   Headers should be short, sentence case, and name the place: `Explore`, `Library`, `Reading`,
   `Words`, `Settings`.

**Rules**

- One name per place, used in the tab, the header and the empty states.
- Back always goes one level up, never out of the app, and never to a different section than the one
  the user came from. `BackHandler` in `MainActivity.kt` sends back to `Discover` from every tab,
  which is not "up" from Words.
- A full-screen reading mode has one visible way out, at the top left, in the same place every time.

## 3. Screen anatomy

- **Top:** a header that names the place, one line, no eyebrow label above it.
- **Content:** the primary object (article cards, sentence cards, saved items) starting immediately
  under the header, with a 16dp inset.
- **Primary action:** inside the content or in a docked bar, never floating over the reading column.
- **Nothing above the content that explains the interface.** If a screen needs an instruction
  sentence, the layout has failed.

## 4. States

Every list and every screen that loads something needs all five states designed, not just the happy
one:

| State | Requirement |
| --- | --- |
| Loading | A skeleton that matches the real layout, or a single progress indicator with a label. Never a spinner that can run forever. |
| Empty | One line saying what would appear here, and one action that creates the first item. |
| Error | What failed, in plain words, and one action that retries. Error styling is a distinct colour role, not a colour chosen by string matching. |
| Offline | Say that the content is cached or unavailable, and keep the reading surface usable when the text is already downloaded. |
| Partial | If some sentences translated and some did not, show which, and offer one retry. |

Current gaps:

- Explore decides "is this an error" by looking at the first word of the message
  (`DiscoverScreen.kt:238-245`: `startsWith("No ")`, `startsWith("Failed")`, `startsWith("Unable")`).
  The moment copy changes, or the UI is localized, error styling silently stops working. The state
  should be typed in the view model, not parsed from a string.
- The comment above that code says errors use the error container; the card it renders uses
  `MaterialTheme.colorScheme.surface` (`DiscoverScreen.kt:320`) and only the text turns red.
- Loading skeletons in Explore are static grey blocks (`DiscoverScreen.kt:265-300`). That is a valid
  choice, but the card that replaces them is a different shape (54dp thumbnail plus two bars versus
  the real card's title, meta, excerpt and actions), so the swap still jumps.
- No offline banner exists in the reader. Offline content is a shipped feature
  (`offline/OfflinePrefetchWorker`, `WikipediaCacheManager`) with no visible state for it.

## 5. Copy and voice

The interface speaks as a calm product, not as a developer, and it speaks English today with a
localization path designed in `LOCALIZATION.md`.

Rules:

- Sentence case for labels, titles, buttons and section headers.
- No developer vocabulary in user copy. Current offenders: `Re-enact Premium Onboarding Setup`,
  `Post / Paste Bilingual Text`, `Import Alignments`, `Revert to Classic Defaults`, `Collections
  Deck`, `APPLICATION CONTROL PANEL`, `MY STORIES HOME`.
- Verbs on buttons, nouns on labels: `Import`, `Save`, `Read`, `Clear story`.
- No exclamation marks in confirmations. `Bilingual file parsed successfully!` and
  `Copied sentence to clipboard!` are both in the reader path.
- Toasts are for transient confirmations only. Anything the user must act on is inline or in a sheet.
  `ui/SettingsScreen.kt` uses toasts for `Logged out successfully.` and `Redirecting to premium setup
  wizard...`.
- Numbers and counts get plurals from resources, not string concatenation.
- Every string that a user can read is in `res/values/strings.xml` and translated. Today there are
  about 206 hardcoded literals in `ui/` and `MainActivity.kt`, 0 `stringResource` calls, and 3 strings
  in the resource file.

## 6. Touch and gesture

- Minimum interactive size 48x48dp. Measured offenders: the Explore card action row
  (`ForYouFeed.kt:866`, 18dp icon with 8dp vertical padding, about 34dp tall) and the compact
  search pill (44dp, `DiscoverScreen.kt:646`).
- One gesture, one result. A vertical drag in the reader pages exactly one card.
- Haptics confirm a state change, not a tap. `SentenceItemView` fires `LongPress` haptics on every
  card tap, star tap and expand tap.
- Long press is reserved for selection or a menu. Today nothing uses it that way, which is fine, but
  do not spend it on a translation toggle.

## 7. Forms and inputs

- One field, one job. Labels above the field, no placeholder used as a label.
- Validation on blur or on submit, never on every keystroke.
- Errors sit under the field that caused them, in `error` colour, and say how to fix the problem.
- The IME action matches the job: `Search` on the search field (it does: `DiscoverScreen.kt`), `Done`
  or `Next` on auth fields.
- Password fields offer a visibility toggle and use `KeyboardType.Password` with autofill hints.

## 8. Sheets and dialogs

- Anything that was a dialog is a bottom sheet in this app, by the owner's standing instruction.
  That holds. A sheet is not a place to put a three-paragraph explanation plus a checkbox.
- Sheets have: a title, the content, and a single clear primary action. Dismiss is always available.
- Destructive confirmation states the object by name and the consequence in one line, and the
  destructive button carries `error` colour. The current clear-story sheet (`ReaderScreen.kt`, the
  `showClearDialog` block) is a title, an apology sentence and two buttons, with the destructive
  button in error colour. It is close; the copy needs work, and the entry point should not be a
  floating button.

## 9. Feedback and progress

- Anything that takes longer than about 400ms shows progress in place, where the result will appear.
- Background work (translation of an article after the reader is closed) shows a persistent but
  quiet indicator, and it must not block the rest of the app. `MainActivity.kt` already renders a
  background-translation banner on non-Explore tabs; that pattern is right.
- Progress that is announced to a screen reader uses a live region. Today there are zero
  `liveRegion` usages in the app.

## 10. Reading-specific rules

These are the product's signature and are not negotiable without the owner:

1. One sentence per card, the translation revealed by a tap on the card.
2. Text size is a user setting and it applies to the reading surface first.
3. The reader never cancels a download because the user left the article.
4. No AI features inside the reading surface unless the owner asks for them. A Gemini "analyze"
   action currently sits in the card action row (`SentenceItemView.kt:444`, `onAnalyze`), which
   contradicts the owner's December instruction that AI features are not wanted for now. Either
   remove it or get an explicit decision to keep it.
5. The reading screen has no instructions, no counters above the text, and no floating buttons over
   the text.
