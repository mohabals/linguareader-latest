# UI_UX_AUDIT.md

The interface as it exists on `main` at `c60f244`: what each screen does, which states it covers, and where the inconsistencies and accessibility defects are. This is a description of the current state, not a proposal; any restyling is gated on the direction decision that is still open.

---

## 1. Foundations

**Theme.** Stock Material 3 only. `Theme.kt` uses the Compose defaults - `lightColorScheme()` and `darkColorScheme()` - with no custom palette, and `Color.kt` / `Type.kt` are deliberately empty (comments dated to the return to stock Material). The only hardcoded colours in the whole UI are two lines on the Google sign-in button (`Color.White` container, `Color.Black` label), which is correct because that is Google's own button spec.

**Typography.** Compose default `Typography()`. Two custom fonts still ship in `res/font/` (`playfair_display.ttf`, `plus_jakarta_sans.ttf`) and are referenced by nothing - dead assets from the pre-Material direction.

**Spacing and shape.** No token layer. Padding and spacing are literals at the call site (`24.dp` page padding is common, `16.dp` and `8.dp` inside cards), and corner radii come from Material defaults with a few local overrides. This is why the same card can look subtly different on two screens.

**Motion.** 41 `animate*`/`Animated*` call sites across the UI, mostly small: content-size changes, crossfades, a scale on the reader card. There are no screen transitions, because there are no screen destinations (see ARCHITECTURE_OVERVIEW section 1).

**Icons.** Material icons extended, plus `ic_google_g` for the Google button and a custom launcher set.

---

## 2. Screen inventory

| Screen | File / lines | Purpose | Loading | Empty | Error |
| --- | --- | --- | --- | --- | --- |
| Discover | `DiscoverScreen.kt` 489 | Search Wikipedia, browse stories | yes | no | yes |
| Library | `LibraryScreen.kt` 1,316 | Imported stories, progress | no | yes | partial |
| Feed (Reading) | `ForYouFeed.kt` 583 + `BilingualFeedComponent.kt` 713 | Article feed from public sources | yes | yes | yes |
| Saved | `SavedScreen.kt` 417 | Saved words and review | no | yes | no |
| Settings | `SettingsScreen.kt` 1,221 | Languages, theme, font, speech, account | partial | - | - |
| Reader | `ReaderScreen.kt` 489 | Bilingual story reader | no | - | partial |
| Wikipedia reader | `WikipediaReaderComponent.kt` 356 | Bilingual article reader | yes | - | no |
| Onboarding | `PremiumOnboardingScreen.kt` 1,466 | Language, goals, interests | yes | - | - |
| Sign in | `SignInScreen.kt` 347 | Google, email, guest, reset | - | - | yes |
| Sign up | `SignUpScreen.kt` 191 | Name, email, password | - | - | yes |
| Verification | `VerificationPendingScreen.kt` 390 | Email verification gate | yes | - | yes |

---

## 3. Consistency problems

1. **State coverage is uneven.** Discover, Feed and the auth screens have loading and error states. Saved has an empty state and no error state. Library has empty states and partial error handling. Reader and the Wikipedia reader have no error state at all: a failed article load leaves the previous content or a blank area.
2. **No shared state components.** Each screen builds its own loading spinner, its own empty block and its own error text. `EmptyState.kt` exists and is used in three places; everything else is bespoke. The result is that the same situation looks different depending on where it happens.
3. **Two feed implementations.** `ForYouFeed.kt` and `BilingualFeedComponent.kt` both render article cards, with different spacing, different metadata lines and different tap behaviour. They are the largest source of visual drift in the app.
4. **Page padding varies by screen** (24 dp on Discover and Settings, 12/16 dp on Feed via a conditional in `MainActivity.kt:312`), so content edges do not line up when switching tabs.
5. **Headers are inconsistent.** Some screens have a large title inside the content, others rely on the app bar, and Feed has no header at all.
6. **Bottom navigation is a hand-rolled row of five `NavigationBarItem`s with a fixed navy offset used by the e2e script** (`NAVY=2155` in `scripts/e2e.sh`), rather than a standard `NavigationBar` with stable test tags. It works, but it is the most brittle part of the automated suite.

---

## 4. Accessibility

**Contrast.** Measured from CI screenshots (1080x2400, sampled with a pixel tool, not judged by eye):

- Sign-in header, before the fix at `c45076d`: title "Bilingual Reader" rendered (0,0,0) on a background of (25,28,30) - contrast **1.08:1**. Subtitle peaked at (73,69,79) - **2.3:1**. Both far below the 4.5:1 WCAG AA threshold for body text and the 3:1 threshold for large text.
- Root cause: the auth screens had a bare `Column` root - no `Surface`, so no background was painted and the title inherited `LocalContentColor`, whose default is black, while the window background behind it was dark.
- Fixed at `c60f244`: both auth screens are wrapped in `Surface(color = colorScheme.background)` and the title sets `onSurface` explicitly. Post-fix measurements are recorded in section 6 of this document once the CI run on the fixed commit completes.

**Touch targets.** Several interactive icons are 20-24 dp (`BilingualFeedComponent.kt:289,304,337`, `DiscoverScreen.kt:388,450,472`, `ForYouFeed.kt:360,406`), below the 48 dp minimum. Whether the surrounding clickable area compensates has not been verified for each one; the icons themselves are undersized.

**Screen reader.** 122 `contentDescription` call sites, 45 of them explicitly `null` (decorative). The pattern is reasonable on cards and lists; the gaps are icon-only buttons in the feed and reader toolbars.

**Text scaling.** The reader has its own `fontSizeScale` (26 references) and there are 24 fixed `.sp` literals elsewhere. Large system font settings will therefore scale some text and not others, which is the classic recipe for clipped layouts.

**RTL and Arabic.** `SentenceItemView` and `BilingualFeedComponent` detect RTL per language and set `LayoutDirection` for the original and translated lines - the reading experience handles Arabic properly. The rest of the app does not: `supportsRtl="true"` is set in the manifest but no other screen adapts, and mixed Arabic/Latin strings (for example the onboarding language list) are laid out assuming LTR.

**Localisation.** `strings.xml` contains only the app name, the forgot-password flow and two plurals. There are 82 hardcoded `Text("...")` literals in the UI code. Any future translation work starts by moving those into resources.

---

## 5. Design inconsistencies worth naming

- The onboarding flow is 1,466 lines and carries its own visual language (custom progress dots, its own card treatment, emoji flags as language icons), which does not match the rest of the app.
- Settings mixes three patterns in one scroll: plain rows, switch rows, and expandable sections, with different vertical rhythm for each.
- The reader has its own toolbar, its own word-popup sheet, and its own text sizing, so its chrome looks unrelated to the tabs.
- Emoji are used as language icons in onboarding while the rest of the app uses Material icons.

---

## 6. Post-fix measurements

Recorded from the CI run whose head is `89af50b` (the app code is identical to `c60f244`; the commits after it only add research documents). Pixel values were sampled from the published PNGs (1080x2400) with PIL: the dominant background colour of the screen and the dominant glyph colour of each text band, then the WCAG 2.1 contrast formula. No value here is judged by eye.

| Element | Light: fg / bg | Light contrast | Dark: fg / bg | Dark contrast |
| --- | --- | --- | --- | --- |
| Title "Bilingual Reader" | #1D1B20 on #FEF7FF | 16.23:1 | #E6E0E9 on #141218 | 14.35:1 |
| Subtitle "Read in two languages, side by side." | #49454F on #FEF7FF | 8.88:1 | #CAC4D0 on #141218 | 10.91:1 |
| "Log in" primary button label | #FFFFFF on #6750A4 | 6.44:1 | #381E72 on #D0BCFF | 7.71:1 |
| "Continue with Google" label on its fixed white container | #000000 on #FFFFFF | 21.00:1 | #000000 on #FFFFFF | 21.00:1 |

Every pair clears WCAG AA for normal text (4.5:1). All of them clear AAA (7:1) except the light "Log in" label at 6.44:1, which still clears AA comfortably. The `c45076d` failure (title 1.08:1, subtitle 2.3:1) is fixed.

Only the elements above were sampled. The email/password field labels, the "or" divider and the secondary links were not measured, and neither were the sign-up screen's own bands.

---

## 7. What is not covered here

- No screen-reader walkthrough on a device (TalkBack), only static inspection.
- No large-font or display-size test.
- No tablet or foldable layout review.
- Contrast is measured on the screens that have CI screenshots; the rest of the app has not been sampled pixel by pixel.
