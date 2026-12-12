# Localization: Arabic RTL and Russian LTR

Bilingual Reader shows two languages at once, so this file covers two different things:

1. **Content direction.** The article's language may be RTL (Arabic, Hebrew, Persian, Urdu) or LTR
   (Russian, Spanish, English), and the translation may be the other one. This already works in
   places and must keep working.
2. **Interface language.** The app's own labels, buttons and messages are English-only today. That
   blocks the Arabic and Russian audiences the product is built for.

## 1. What exists today

- `AndroidManifest.xml` declares `android:supportsRtl="true"`. Good, and required.
- `util/LanguageUtils.kt` maps 13 languages to ISO codes, detects RTL for `ar`, `he`, `iw`, `fa`,
  `pes`, `ur`, and normalizes names like "русский" and "العربية". This is solid work and it is the
  foundation for everything below.
- `SentenceItemView` sets `LocalLayoutDirection` and `TextDirection` per text block based on the
  sentence's own language (`:290`, `:326`, `:340`, `:353`, `:361`, `:395`, `:405`, `:413`). Correct
  in principle: a Russian sentence inside an Arabic interface still reads left to right.
- Interface strings: 3 entries in `res/values/strings.xml`, 0 `stringResource` calls, about 206
  hardcoded literals across `ui/` and `MainActivity.kt`. There is no `res/values-ar`, no
  `res/values-ru`, no locale config, and no per-app language setting.
- Directional icons: 0 uses of `Icons.AutoMirrored.*` against 16 uses of `ArrowBack`, `ArrowForward`
  and `ChevronRight`. None of them mirror in an RTL layout, so in Arabic the search submit arrow and
  every "go deeper" chevron point the wrong way.
- Fonts: the two bundled families have no Arabic and no Cyrillic coverage (229 glyphs each,
  measured). Any Arabic or Russian content renders in the system fallback while Latin renders in the
  app font, so one card can show two typefaces and a heading can change shape.

## 2. Rules for content direction (Arabic content, Russian content)

1. **Direction comes from the text, not from the screen.** Each text block declares its own
   `TextDirection`, as `SentenceItemView` already does. The surrounding layout keeps the interface
   direction.
2. **Use `TextDirection.Content` for mixed strings.** A title like "Война и мир" in an Arabic
   interface, or "Moscow" inside an Arabic sentence, must resolve direction from its first strong
   character, not from the layout. `BilingualFeedComponent.kt:339` already uses `Content` for one
   text; make it the default.
3. **Isolate embedded runs.** Numbers, Latin words and punctuation inside Arabic text need Unicode
   isolation (U+2068 FSI ... U+2069 PDI) or the platform's bidi formatter, otherwise a trailing
   period or a percentage jumps to the wrong end of the line.
4. **Do not centre RTL text.** `textAlign` follows direction: `Start` for LTR, `End` for RTL. The
   code does this in `SentenceItemView`; do not add centred paragraph text anywhere else.
5. **Numbers stay Western Arabic numerals** unless the owner asks for Eastern Arabic numerals, and
   the decision is made once, app-wide.
6. **Word-level UI breaks in RTL.** The per-word pill layout in `SentenceItemView` splits a sentence
   into words and lays them out in a `FlowRow`. Arabic shaping, kashida and letter joining across
   word boundaries are lost, and a `FlowRow` reorders nothing: it relies on the layout direction. Any
   word-selection redesign must treat the sentence as one shaped run.

## 3. Rules for the interface language

1. Every user-visible string moves to `res/values/strings.xml` and is referenced with
   `stringResource`. No literal in a composable. (Counts above show how far this is from true.)
2. Strings that are messages from the view model (34 `getString` calls today) move to string
   resources with format arguments, and their type becomes a sealed state, not a pre-formatted
   sentence. This is what makes the Explore error styling (`DiscoverScreen.kt:270`) stop depending on
   English prefixes.
3. Plurals use `<plurals>`. Arabic needs six plural categories, Russian needs four. The existing
   `story_count` plurals only define `one` and `other`.
4. Layouts must tolerate a 30 to 40% length increase over English. No fixed-width buttons around
   text, no `maxLines = 1` on a translated label, no text inside a fixed 300dp card without wrapping.
5. Numbers, dates and times come from `java.time` formatters with the user's locale, not from
   `"%.2fx".format(...)` (used for the speech sliders in Settings) and not from hardcoded strings.
6. Per-app language: add a locale config (`android:localeConfig`, Android 13+) and a language row in
   Settings, so a learner can run the interface in Arabic while studying Russian. For this product
   that is a feature, not a nicety.

## 4. Fonts

- Ship a Latin and Cyrillic family with real weights (Inter, Noto Sans, or the current Plus Jakarta
  Sans if a Cyrillic build is added) and an Arabic family (Noto Naskh Arabic for reading text,
  Noto Kufi Arabic or IBM Plex Sans Arabic for UI).
- Declare fallbacks in the type styles so a Russian or Arabic run inside a Latin sentence picks up a
  face that can draw it, instead of dropping to the system default mid-word.
- Check line height for Arabic: Arabic needs more leading than Latin at the same size. Use about 1.6x
  font size for Arabic body text.
- Reading text size setting must apply to both faces equally. Test at 100% and 200%.

## 5. RTL layout checklist

- [ ] Directional icons use `Icons.AutoMirrored.*` (16 current violations).
- [ ] Padding uses `start`/`end`, not `left`/`right`. (The code is clean here; keep it that way.)
- [ ] Gestures that mean "forward" are not bound to a physical side. Paging is vertical, which is
      direction-neutral. Good.
- [ ] Progress indicators run in the interface direction.
- [ ] Chevrons and arrows flip; icons that represent a real-world object do not.
- [ ] Mixed Arabic and Russian content renders without a text order bug: test a card whose original
      is Arabic and translation is Russian, and the reverse.
- [ ] TalkBack reads Arabic sentences in the right order, not word by word.
- [ ] Screenshot tests exist for `ar` and `ru` interface, in light and dark.

## 6. What has to be true before Arabic or Russian UI ships

1. Strings extracted (about 206 literals), plurals written, view-model messages typed.
2. Arabic and Cyrillic fonts in the bundle, with fallbacks declared.
3. Auto-mirrored icons.
4. Layout tolerance pass on the four audited screens at +40% text length.
5. Per-app language setting and locale config.
6. Screenshot tests for `ar` and `ru` on those screens, light and dark.
