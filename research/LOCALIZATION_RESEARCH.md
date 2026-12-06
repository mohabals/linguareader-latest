# Localization Research

Scope: making the app work in Arabic (RTL) and Russian (LTR) as a bilingual reader, not just translating labels. This is the highest-leverage work in the whole program because the product is a language-learning reader with Arabic and Russian content.

## Current state (verified, S1)

| Item | Observed |
|------|----------|
| Strings in resources | 10 strings and 2 plurals in `values/strings.xml` (S1e) |
| Locale folders | none; no `values-ar`, no `values-ru` |
| Hardcoded text | the remaining UI text is in Kotlin across 15.8k lines (S1d) |
| RTL flag | `android:supportsRtl="true"` is set in the manifest (S1a) |
| Locale config | no `android:localeConfig`, no generated locale config (S1a) |
| Language model | `LanguageUtils` maps names and codes, detects RTL for ar/he/fa/ur, supports 13 content languages including ar and ru (S1d) |
| Per-screen direction | not applied; the app is LTR everywhere except where the platform mirrors automatically |
| Number and date formats | not localized; formatting is done in Kotlin |

## Three separate problems people usually merge into one

1. **App chrome language.** Menus, buttons, settings, errors. This is ordinary resource localization.
2. **Content direction.** One article may be Arabic (RTL) while the UI is English. The reading surface must flip, and only the reading surface.
3. **Mixed-direction inline text.** A Russian sentence followed by its Arabic translation, or an Arabic sentence containing a Latin brand name. This is where bidi isolation matters and where most readers look broken.

## Verified platform facts to build on

| Fact | Source |
|------|--------|
| Android plurals support `zero, one, two, few, many, other`; use `pluralStringResource` | S71 |
| Russian needs `one`, `few`, `many`, `other`; English needs only `one` and `other` | S71 (categories), CLDR rules applied by the platform |
| Per-app language: generate a `LocaleConfig` so the language appears in system settings; use `AppCompatDelegate.setApplicationLocales` for the in-app picker and pre-13 backport | S66 |
| `LocaleManagerCompat` (core 1.9.0+) reads application locales backwards-compatibly | S67 |
| Android 14 applies non-linear font scaling up to 200%, so large text must not assume linear `sp` growth | S72 |
| The bidi algorithm is Unicode UAX #9 | S85 |
| Arabic layout requirements (justification by kashida, bidi interaction, line height with diacritics) are specified by W3C alreq | S84 |
| Minimum touch target is 48dp | S70 |

## Implementation plan

### Stage 1: strings out of code
Move every user-visible string into `strings.xml`. This is mechanical but large: 15.8k lines of Kotlin. Do it screen by screen, keeping the English text byte-identical so screenshots do not change. Add `values-ar/strings.xml` and `values-ru/strings.xml` with translations. Use `plurals` for every count, with all four Russian forms.

### Stage 2: direction
- Use `TextAlign.Start`/`End` and `padding(start = ...)`, never `Left`/`Right`.
- Use `Icons.AutoMirrored.*` for arrows, back, list and send icons.
- Wrap the reading surface in `CompositionLocalProvider(LocalLayoutDirection provides if (isRtl(article.lang)) LayoutDirection.Rtl else LayoutDirection.Ltr)`. Everything inside flips; the rest of the app keeps the UI direction.
- Do not set `android:supportsRtl` per screen; it is a manifest-level hint.

### Stage 3: bidi-safe sentence rendering
- Wrap every dynamic fragment that could be a different direction in Unicode isolates: FSI (U+2068) and PDI (U+2069), or `androidx.core.text.BidiFormatter.unicodeWrap`.
- Set `TextStyle.textDirection` explicitly on the original and the translation, instead of relying on first-strong-character detection.
- Keep the original and translation in separate `Text` composables. One `Text` with two directions in one paragraph is where bidi breakage becomes visible.
- For sentence pairs in one row, anchor with `Row(horizontalArrangement = ...)` and let each side keep its own direction; do not concatenate strings.

### Stage 4: typography per script
Arabic needs a naskh family with proper line height and diacritic room; Russian needs a Cyrillic-complete family. See ASSETS_AND_RESOURCES.md for the verified coverage table. Line height guidance from W3C alreq and Google Fonts applies: Arabic needs more leading than Latin at the same size.

### Stage 5: formatting
- Numbers: decide whether Arabic uses Arabic-Indic digits (٠١٢٣) or Latin digits. Egyptian Arabic commonly uses Arabic-Indic; learners often prefer Latin. This is a product decision, and it should be a setting with a sane default.
- Dates: format with the article or UI locale, not with a fixed pattern.
- Lists, quotes and punctuation: Arabic uses its own comma and question mark; keep punctuation inside the localized strings rather than appending it in code.

### Stage 6: font scale and layout robustness
Test at 100%, 130% and 200% system font scale (S72). Arabic labels are usually shorter than English; Russian is usually 10-15% longer. No fixed-width buttons, no single-line labels that clip.

## Compose-specific pitfall

A locale change does not automatically recompose a tree that captured `LocalContext` or `LocalConfiguration` values. Provide the new `Configuration` and `Context` explicitly, keyed by locale, when the language changes in-app. This is also what makes the per-app language picker feel instant rather than requiring a restart.

## QA that fits the existing CI

- Roborazzi renders the reader and feed with `LayoutDirection.Rtl` and with a Russian locale, at normal and 200% font scale, in light and dark. The project already runs Roborazzi (S37) and the emulator tour (S1c).
- Lint: enable `MissingTranslation`, `RtlHardcoded`, `SetTextI18n`, `UnusedQuantity`, and fail on new findings.
- Pseudo-locale run: build with a pseudo-locale to catch hardcoded strings that never got extracted.

## Content side

Arabic and Russian Wikipedia editions exist and the app already maps `ar` and `ru` (S1d). Translation quality is the other half: the current engine is an undocumented Google endpoint (S1d), while ML Kit on-device translation supports `ar` and `ru` and works offline, with English as the pivot between non-English pairs (S82, S83). For Arabic to Russian, quality will be visibly worse than English pairs; that is worth telling him plainly.
