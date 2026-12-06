# Assets and Resources

Scope: fonts, icons, images, audio and the size budget. Font coverage is verified from each family's `METADATA.pb` and `OFL.txt` in the Google Fonts repository (S95a-S95s); sizes are the actual TTF byte counts read on 2026-12-07.

## What the app ships today

| Asset | File | Bytes | Used? |
|-------|------|-------|-------|
| Playfair Display | `res/font/playfair_display.ttf` | 53,644 | No. No `R.font` reference exists and `Type.kt` is `Typography()` with defaults (S1d) |
| Plus Jakarta Sans | `res/font/plus_jakarta_sans.ttf` | 29,468 | No, same |
| Launcher art | `drawable/ic_launcher_art.png` plus mipmap set | not measured | Yes |

Consequence: 83,112 bytes of dead font weight, and the reading surface renders in the platform default family. Arabic and Russian currently fall back to the device's system fonts, which differ by OEM, so Arabic typography is not under the app's control at all.

## Script coverage: the real constraint

Arabic and Russian need different families. A family that claims both is rare: Rubik is the only one verified here with `arabic`, `cyrillic` and `latin` in one file (S95k). Everything else covers one script family well.

| Need | Candidate | Subsets verified | Variable | Bytes | License | Verdict |
|------|-----------|------------------|----------|-------|---------|---------|
| Arabic body (naskh, reading) | Noto Naskh Arabic | arabic, latin, latin-ext, math, symbols | yes | 307,592 | OFL | Recommended |
| Arabic body (alt, more traditional) | Amiri | arabic, latin, latin-ext | static only | 431,116 | OFL | Optional |
| Arabic UI | Noto Sans Arabic | arabic, latin, latin-ext | yes | 844,676 | OFL | Optional (heavy) |
| Arabic UI (compact) | IBM Plex Sans Arabic | arabic, cyrillic-ext, latin, latin-ext | static weights | 235,924 | OFL | Recommended |
| Arabic + Latin, one family | Readex Pro | arabic, latin, latin-ext, vietnamese | yes | 278,544 | OFL | Optional |
| Arabic display / headings | Cairo | arabic, latin, latin-ext | yes | not measured | OFL | Optional |
| Arabic, Persian-leaning UI | Vazirmatn | arabic, latin, latin-ext | yes | not measured | OFL | Optional |
| Latin + Cyrillic reading serif | Literata | cyrillic, cyrillic-ext, greek, latin, latin-ext | yes (opsz, wght) | 955,132 | OFL | Recommended |
| Latin + Cyrillic reading serif (alt) | Source Serif 4 | cyrillic, cyrillic-ext, greek, latin, latin-ext | yes | not measured | OFL | Optional |
| Latin + Cyrillic reading serif (compact) | PT Serif | cyrillic, cyrillic-ext, latin, latin-ext | static | not measured | OFL | Optional |
| UI sans for all three scripts | Rubik | arabic, cyrillic, cyrillic-ext, hebrew, latin, latin-ext | yes | 359,804 | OFL | Recommended |
| UI sans (Latin/Cyrillic only) | Inter | cyrillic, cyrillic-ext, greek, latin, latin-ext | yes | 876,576 | OFL | Optional |
| Existing but unusable for Arabic | Playfair Display | cyrillic, latin, latin-ext, vietnamese | yes | 300,724 | OFL | Latin/Cyrillic display only |
| Existing but unusable for Arabic | Plus Jakarta Sans | cyrillic-ext, latin, latin-ext, vietnamese | yes | 176,288 | OFL | Latin UI only |

Recommended set, two files plus weights: **Rubik** for UI (Arabic + Cyrillic + Latin in one family) and **Literata** for Latin/Cyrillic reading, with **Noto Naskh Arabic** for Arabic reading. Total raw about 1.62 MB, which is too much to ship whole; subset at build time.

Subsetting notes:
- Variable fonts are supported from API 26 through `FontVariation.Settings` (S78); the app's minSdk is 24 (S1a), so either ship static instances for 24-25 or accept the platform fallback there.
- Arabic needs the full Arabic block plus presentation forms and the diacritic marks. Cutting too aggressively breaks tashkeel, which matters for learners.
- Literata with `opsz` and `wght` can be reduced to a single weight axis to roughly halve the file; verify the result renders identically before shipping.

## Icons

- Material Symbols are Apache-2.0 (S50). `androidx.compose.material:material-icons-extended` is frozen at 1.7.8, last published 2025-02-12 (S7). Keep `material-icons-core`, and add the specific symbols the app uses as vector drawables or as a subset icon font. This also keeps RTL mirroring explicit, which matters for Arabic.
- Launcher art is a single PNG plus adaptive icon XML; no size issue, but the icon is from the AI Studio template, not a designed brand mark. That is a design decision for him, not a research finding.

## Images and covers

- Wikipedia text is CC BY-SA 4.0 (S89). Images from Wikimedia carry their own per-file licenses, which were not verified here; do not treat "from Wikipedia" as one license.
- Unsplash's license page was read (S107); it permits free use but each asset still needs its own check.
- Practical rule for the app: show a source and license line on the article screen and in an About screen, and prefer public-domain or CC0 art for story covers where possible.
- Delivery: request screen-sized bitmaps from Coil, prefer WebP, and keep a placeholder so cards do not jump when images arrive.

## Audio

- `android.speech.tts.TextToSpeech` is part of the platform and free (S79). Voice availability for Arabic and Russian varies by device; check `isLanguageAvailable` at runtime and hide the control when the voice is missing.
- No audio assets are shipped today. Story audio would be a content pipeline problem, not a UI one.

## Size budget

| Item | Today | Realistic target |
|------|-------|------------------|
| Debug APK | 26.6 MB (S1f) | unchanged; debug is not the shipping artifact |
| Release APK | not built (no release artifact published) | measure after R8 + resource shrinking (S75) |
| Unused fonts | 83,112 bytes | 0 (remove) or replaced by subsetted family |
| Fonts to add | 0 | 300-500 KB after subsetting three families |
| Icons | extended set | core set plus used symbols, smaller |

The honest statement: adding Arabic and Russian typography properly costs roughly 300-500 KB after subsetting, while deleting the two unused fonts returns 83 KB and R8 plus resource shrinking should return more than the fonts cost. The net change can be close to neutral, but only if subsetting is done. Without subsetting, the font bill is about 1.6 MB.
