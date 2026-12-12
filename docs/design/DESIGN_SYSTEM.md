# Design system

Source of truth for tokens: `app/src/main/java/com/example/ui/theme/Tokens.kt`. Everything quoted in
this document was read from that file or measured from its values.

## 1. How the theme reaches a screen today

`MainActivity.kt:71` wraps the whole app in `DesignSystemTheme(darkTheme = ...)`, where the dark
value comes from the stored setting (`System`, `Light`, `Dark`). Then almost every screen wraps
itself in `DesignSystemTheme` a second time:

- `ui/DiscoverScreen.kt:103`, `ui/ForYouFeed.kt:94`, `ui/SavedScreen.kt:66`, `ui/SettingsScreen.kt:105`,
  `ui/LibraryScreen.kt:69`, `ui/SignInScreen.kt:77`, `ui/SignUpScreen.kt:60`,
  `ui/PremiumOnboardingScreen.kt:83`, `ui/VerificationPendingScreen.kt:43`, `ui/InterestsSheet.kt:51`,
  `ui/BilingualFeedComponent.kt:86`.

That nesting is redundant, and in one place it is wrong: `ui/ReaderScreen.kt:65` wraps the reading
screen in `DesignSystemTheme(darkTheme = true)`, so the reader is always dark whatever the app
setting says, while its child `BilingualFeedComponent` reads the real mode from `LocalIsDarkTheme`.
The reading screen is the one screen a learner sits in longest, and it is the one screen that ignores
their theme choice.

Two leftover themes sit beside the live one:

- `ui/theme/Theme.kt` (`MyApplicationTheme`) still builds a stock Material 3 scheme and the stock
  type scale. Only two unit tests use it (`GreetingScreenshotTest`, `SettingsZeroWidthTest`).
- `ui/theme/Color.kt` and `ui/theme/Type.kt` are deliberate stubs. Their comments say the app went
  back to stock Material 3 in "DS PR 9". That is no longer true: the app runs on `Tokens.kt`.

**Rule:** one theme, applied once, at the root. Screens read `MaterialTheme` and
`MaterialTheme.designTokens`. A screen never constructs its own theme, and no screen overrides the
dark/light decision.

## 2. Colour

### Light scheme (`LightDesignColorScheme`, Tokens.kt:37)

| Role | Value | Role | Value |
| --- | --- | --- | --- |
| primary | `#6750A4` | onPrimary | `#FFFFFF` |
| primaryContainer | `#EADDFF` | onPrimaryContainer | `#21005D` |
| secondary | `#625B71` | secondaryContainer | `#E8DEF8` |
| tertiary (amber) | `#E0A100` | onTertiary | `#2E2000` |
| background | `#FBF7F2` | onBackground | `#17161A` |
| surface | `#FFFBF7` | onSurface | `#17161A` |
| surfaceVariant | `#E9E1E6` | onSurfaceVariant | `#57525C` |
| surfaceContainerLow | `#F9F4EF` | surfaceContainer | `#F3EDE7` |
| surfaceContainerHigh | `#EDE5DE` | surfaceContainerHighest | `#E7DED5` |
| outline | `#7A757F` | outlineVariant | `#CAC4D0` |
| error | `#B3261E` | onError | `#FFFFFF` |

### Dark scheme (`DarkDesignColorScheme`, Tokens.kt:76)

| Role | Value | Role | Value |
| --- | --- | --- | --- |
| primary | `#C7B6FF` | onPrimary | `#2A1B57` |
| primaryContainer | `#46337E` | onPrimaryContainer | `#EADDFF` |
| secondary | `#CCC2DC` | secondaryContainer | `#4A4458` |
| tertiary (amber) | `#F2C14E` | onTertiary | `#2E2000` |
| background | `#12100F` | onBackground | `#EDE8F0` |
| surface | `#1A1817` | onSurface | `#EDE8F0` |
| surfaceVariant | `#2B282B` | onSurfaceVariant | `#B6AFBD` |
| surfaceContainerLow | `#1F1C1B` | surfaceContainer | `#242120` |
| surfaceContainerHigh | `#2E2A29` | surfaceContainerHighest | `#393433` |
| outline | `#8C8691` | outlineVariant | `#49454F` |
| error | `#F2B8B5` | onError | `#601410` |

The dark base is warm-neutral (`#12100F`, `#1A1817`), not blue-grey. Keep it that way: it is the
app's identity and it reads well for long sessions.

### Measured contrast (WCAG 2.2 formula, computed from the values above)

| Pair | Ratio | Verdict |
| --- | --- | --- |
| Light onSurface on surface | 17.5:1 | passes |
| Light onSurfaceVariant on surface | 7.4:1 | passes |
| Light primary on surface | 6.3:1 | passes |
| Light outline on surface | 4.4:1 | passes for large text and UI, fails 4.5 for small text |
| Light tertiary (amber) on surface | **2.2:1** | **fails everything. Never text, never a meaningful icon** |
| Dark onSurface on surface | 14.7:1 | passes |
| Dark onSurfaceVariant on surface | 8.3:1 | passes |
| Dark primary on surface | 9.7:1 | passes |
| Reader header `#E6E1E5` on `#0E0E11` | 14.9:1 | passes |
| Reader header eyebrow at 72% alpha | 8.0:1 | passes |
| **Neighbour card text at 45% alpha, light** | **2.1:1** | **fails. This is the reader's focus effect** |
| **Neighbour card text at 45% alpha, dark** | **2.7:1** | **fails** |
| **Neighbour card body at 45% alpha, dark** | **3.9:1** | **fails 4.5:1** |

Two conclusions follow, and they are requirements, not preferences:

1. Amber is a highlight only. The token file already says so in a comment; the rule needs to be
   enforced in review.
2. Alpha below about 70% on text is not available as a hierarchy tool. The reader currently uses 45%
   for every card that is not on the focus line, which is most of the visible screen.

### Proposed change (needs the owner's approval before any code)

- Replace the alpha dim on neighbour cards with a *surface* change plus a small scale change, and keep
  text at full opacity in the focused card and at no less than 80% in neighbours. Target: neighbour
  text at 4.5:1 or better in both modes.
- Move the reader header colours (`#0E0E11`, `#E6E1E5`, used in `MainActivity.kt` and
  `ReaderScreen.kt:154`) into tokens as `readerSurface` / `onReaderSurface`, or delete the special
  case and use `surface` / `onSurface` from the active scheme.

## 3. Typography

`DesignTypography` (Tokens.kt) is a full Material 3 scale with two families:

| Style | Family | Size / line | Weight declared |
| --- | --- | --- | --- |
| displayLarge | Playfair Display | 57 / 64 | Normal |
| displayMedium | Playfair Display | 45 / 52 | Normal |
| displaySmall | Playfair Display | 36 / 44 | Normal |
| headlineLarge | Playfair Display | 32 / 40 | Normal |
| headlineMedium | Playfair Display | 28 / 36 | Normal |
| headlineSmall | Playfair Display | 24 / 32 | Normal |
| titleLarge | Plus Jakarta Sans | 22 / 28 | Normal |
| titleMedium | Plus Jakarta Sans | 16 / 24 | Medium |
| titleSmall | Plus Jakarta Sans | 14 / 20 | Medium |
| bodyLarge | Plus Jakarta Sans | 16 / 24 | Normal |
| bodyMedium | Plus Jakarta Sans | 14 / 20 | Normal |
| bodySmall | Plus Jakarta Sans | 12 / 16 | Normal |
| labelLarge | Plus Jakarta Sans | 14 / 20 | Medium |
| labelMedium | Plus Jakarta Sans | 12 / 16 | Medium |
| labelSmall | Plus Jakarta Sans | 11 / 16 | Medium |

Two measured problems with this scale as it stands:

1. **One weight per family.** `res/font/playfair_display.ttf` and `res/font/plus_jakarta_sans.ttf`
   are single files with a single weight (no variable axis). Every `FontWeight.Bold` or `SemiBold`
   in the app is synthesized. Synthetic bold smears letterforms at small sizes, and it is why titles
   and body text can look almost the same weight. Until a real family ships, hierarchy has to come
   from size, colour and spacing, not weight.
2. **Neither family can draw the app's own content.** Measured with fontTools: each file has 229
   glyphs, 0 Arabic, 0 Cyrillic. A Russian sentence and an Arabic translation render in the system
   fallback font, so one card can show two typefaces and a headline can change shape mid-screen.
   This is the single largest typography defect in the product.

**Rules**

- Use the scale. No inline `fontSize`, no inline `lineHeight`, no `copy(fontSize = ...)` in a screen.
  Today `ui/SentenceItemView.kt:322` (16/22), `:336` (16/24), `:409` (body large scaled), and
  `ui/SettingsScreen.kt:535` (17sp) and `:544` (13sp) all bypass the scale.
- The user's text-size setting multiplies the scale once, at the theme level, not per call site.
  `fontSizeScale` (0.8 to 1.6) is applied ad hoc in `SentenceItemView` and the Settings preview.
- Reading text uses `bodyLarge` at minimum. A card's original sentence is the content of the product
  and should not be set in a 16sp overridden title style.
- Display and headline styles are for the auth and onboarding screens only. A reading card is not a
  headline.

**Proposed change (needs approval):** ship a family with real weights and full Cyrillic and Arabic
coverage (for example Inter or Noto Sans with Noto Naskh Arabic for Arabic), declare the fallback in
the type styles, and keep Playfair Display for the Latin display sizes only.

## 4. Spacing

`Spacing` (Tokens.kt): `xs 4`, `sm 8`, `md 12`, `lg 16`, `xl 24`, `xxl 32`, `xxxl 48`.

Adoption is the problem, not the scale. Across `app/src/main/java/com/example/ui/` the token object is
referenced in six files (`DesignSpecimenScreen` 7 times, `DiscoverScreen` 3, `InterestsSheet` 3,
`LibraryScreen` 2, `SignInScreen` 2, `SignUpScreen` 2). Raw dp literals appear 170 times as `8.dp`,
160 times as `16.dp`, plus 92 `12.dp`, 76 `24.dp`, and a long tail including `2.dp`, `3.dp`, `5.dp`,
`6.dp`, `10.dp`, `18.dp`, `20.dp`, `22.dp`, `52.dp`, `54.dp`, `170.dp`, `300.dp`, `320.dp`.

**Rule:** screens use `MaterialTheme.designTokens.spacing.*`. The tail values are migrated as each
screen is touched, not in a big-bang sweep.

Screen padding standard: 16dp horizontal for lists and cards, 24dp for form and auth screens, 24dp
top gap under the status bar for non-reading screens.

## 5. Shape

`Radii` (Tokens.kt): `sm 8`, `md 12`, `lg 20`, `pill 999`.

Observed in the code: 12dp for small surfaces and text fields, 16dp for feed and library cards
(`ForYouFeed.kt:716`, `SavedScreen.kt:188`), 20dp for reader cards (`SentenceItemView.kt:182`),
12dp for the search field and skeletons.

**Rule:** cards are 16dp, reader cards are 20dp, fields and small surfaces are 12dp, chips are pill.
No other radius without a reason in the audit.

## 6. Elevation

`Elevations`: `level0 0`, `level1 1`, `level2 2`.

Observed: reader cards animate a shadow from 2dp to 10dp with focus (`ReaderScreen.kt:290`,
`BilingualFeedComponent.kt:241`), the compact search pill uses 3dp, and most cards carry a 1dp
`outlineVariant` border instead of any elevation.

**Rule:** depth is a filled tone plus, at most, a soft shadow at `level2`. A card does not get both a
1dp border and a shadow. The reader's focus shadow is the one place a larger shadow is allowed, and
it must stay under 8dp so cards do not collide visually.

## 7. Motion

`Motion`: `stateMs 120`, `enterMs 200`, `screenMs 320`, easing `FastOutSlowIn`.

See `ANIMATION_GUIDELINES.md` for the inventory and limits.

## 8. What the design system still needs

1. One theme, applied once, no per-screen wrapper, no forced mode.
2. A typeface set that can draw Arabic and Russian, with real weights.
3. Reader-specific colour tokens instead of hex literals in `MainActivity` and `ReaderScreen`.
4. A `TextScale` that multiplies the type scale centrally.
5. Token adoption in screens (spacing and radius), file by file.
6. Delete `MyApplicationTheme`, `Color.kt` and `Type.kt`, or move the two tests onto the live theme.
