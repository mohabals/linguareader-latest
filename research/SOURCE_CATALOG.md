# Source Catalog

Bilingual Reader research program. Every source below was opened on 2026-12-07 (EET). No URL was typed from memory without being fetched; versions come from Maven metadata or release notes, not recollection.

Legend. Type: `repo` this project's own source, `registry` Maven metadata/POM, `official` vendor or platform docs, `standard` spec body, `repo-meta` GitHub API, `font` Google Fonts repo file, `product` commercial product site. Confidence: `high` primary source read directly, `medium` primary source but a summary page, `low` single marketing page used only for a product description.

## Project sources

| ID | Source | URL / reference | Version | Used for | Conf |
|----|--------|-----------------|---------|----------|------|
| S1 | linguareader-latest, main | https://github.com/mohabals/linguareader-latest | c60f244, 2026-12-07 | All current-state facts | high |
| S1a | `app/build.gradle.kts` | same repo | c60f244 | compileSdk 36.1, minSdk 24, targetSdk 36, isMinifyEnabled=false, signing | high |
| S1b | `gradle/libs.versions.toml` | same repo | c60f244 | Every declared dependency version | high |
| S1c | `.github/workflows/android-ci.yml` | same repo | c60f244 | Gradle 9.3.1, JDK 17, API 34 emulator, unit tests, screenshots | high |
| S1d | `app/src/main/java/**` | same repo | c60f244 | 15,852 Kotlin LOC; ReaderViewModel 2,044 lines; password storage; translation endpoint; JSON file cache | high |
| S1e | `app/src/main/res/values/strings.xml` | same repo | c60f244 | 10 strings, 2 plurals, no locale folders | high |
| S1f | Releases API | https://api.github.com/repos/mohabals/linguareader-latest/releases | 2026-12-06 | APK asset sizes (26.6 MB debug) | high |

## Version registries (Maven), read 2026-12-07

Google: `https://dl.google.com/dl/android/maven2/<path>/maven-metadata.xml`; Central: `https://repo1.maven.org/maven2/<path>/maven-metadata.xml`.

| ID | Artifact | Newest | Newest stable | Note |
|----|----------|--------|---------------|------|
| S2 | androidx.compose:compose-bom | 2026.12.00 | 2026.12.00 | candidate BOM |
| S3 | compose-bom POM 2024.09.00 | ui 1.7.0, foundation 1.7.0, material3 1.3.0, icons 1.7.0 | - | what the app resolves today |
| S4 | compose-bom POM 2026.12.00 | ui 1.13.1, foundation 1.13.1, material3 1.5.0, icons 1.7.8 | - | what an upgrade resolves |
| S5 | androidx.compose.material3:material3 | 1.6.0-alpha02 | 1.5.0 | Material 3 |
| S6 | androidx.compose.ui:ui, ui-text, foundation, runtime | 1.14.0-alpha02 | 1.13.1 | Compose |
| S7 | androidx.compose.material:material-icons-extended | 1.7.8 | 1.7.8 (last published 2025-02-12) | frozen |
| S8 | androidx.activity:activity-compose | 1.14.0-alpha03 | 1.13.0 | |
| S9 | androidx.lifecycle:lifecycle-runtime-compose | 2.12.0-alpha07 | 2.11.1 | |
| S10 | androidx.navigation:navigation-compose | 2.10.2 | 2.10.2 | |
| S11 | androidx.room:room-runtime | 2.8.5 | 2.8.5 | |
| S12 | androidx.work:work-runtime-ktx | 2.12.0 | 2.12.0 | |
| S13 | androidx.datastore:datastore-preferences | 1.3.0 | 1.3.0 | |
| S14 | androidx.paging:paging-compose | 3.6.0-alpha01 | 3.5.3 | |
| S15 | androidx.credentials:credentials | 1.7.0-alpha03 | 1.6.0 | |
| S16 | androidx.security:security-crypto | 1.1.0 | 1.1.0 | app is on 1.1.0-alpha06 |
| S17 | androidx.core:core-ktx | 1.20.0-rc01 | 1.19.1 | |
| S18 | androidx.appcompat:appcompat | 1.8.0 | 1.8.0 | per-app language backport |
| S19 | androidx.webkit:webkit | 1.19.0-alpha03 | 1.18.0 | |
| S20 | androidx.constraintlayout:constraintlayout-compose | 1.1.2 | 1.1.2 | |
| S21 | androidx.startup:startup-runtime | 1.2.0 | 1.2.0 | |
| S22 | com.android.tools.build:gradle (AGP) | 9.6.0-alpha08 | 9.5.3 | app is on 9.1.1 |
| S23 | com.google.firebase:firebase-bom | 35.2.0 | 35.2.0 | |
| S24 | firebase-bom 34.12.0 POM | auth 24.0.1, firestore 26.2.0, common 22.0.1 | - | today |
| S25 | firebase-bom 35.2.0 POM | auth 25.0.0, firestore 27.2.0, common 23.0.0 | - | upgrade |
| S26 | io.coil-kt:coil-compose | 2.7.0 | 2.7.0 (last published 2024-07-17) | today |
| S27 | io.coil-kt.coil3:coil-compose | 3.6.3 | 3.6.3 | |
| S28 | com.squareup.retrofit2:retrofit | 3.0.0 | 3.0.0 | app is on 2.12.0 |
| S29 | com.squareup.okhttp3:okhttp | 5.5.1 | 5.5.1 | app is on 4.10.0 |
| S30 | com.squareup.moshi:moshi | 1.15.2 | 1.15.2 (last published 2024-12-05) | today |
| S31 | org.jetbrains.kotlinx:kotlinx-serialization-json | 1.13.0 | 1.13.0 | |
| S32 | org.jetbrains.kotlinx:kotlinx-coroutines-android | 1.11.0 | 1.11.0 | app is on 1.10.2 |
| S33 | com.google.dagger:hilt-android | 2.61 | 2.61 | |
| S34 | dev.chrisbanes.haze:haze | 2.2.0 | 2.2.0 | |
| S35 | org.jsoup:jsoup | 1.24.1 | 1.24.1 | app is on 1.18.1 |
| S36 | org.robolectric:robolectric | 4.19-beta-1 | 4.18.1 | app is on 4.16.1 |
| S37 | io.github.takahirom.roborazzi:roborazzi | 1.81.0 | 1.81.0 | app is on 1.59.0 |
| S38 | net.engawapg.lib:zoomable | 2.16.0 | 2.16.0 | |
| S39 | com.valentinilk.shimmer:compose-shimmer | 1.5.0 | 1.5.0 | |
| S40 | sh.calvin.reorderable:reorderable | 3.1.0 | 3.1.0 | |
| S41 | org.jetbrains.kotlin:kotlin-gradle-plugin | 2.5.0 | 2.5.0 | app is on 2.2.10 |
| S42 | org.jetbrains.kotlinx:kotlinx-datetime | 0.8.0 | 0.8.0 | |

## Repository metadata (GitHub API, read 2026-12-07)

| ID | Repo | Stars | Last push | License | Used for |
|----|------|-------|-----------|---------|----------|
| S43 | coil-kt/coil | 11,975 | 2026-12-06 | Apache-2.0 | Coil maintenance |
| S44 | chrisbanes/haze | 2,719 | 2026-12-06 | Apache-2.0 | Haze |
| S45 | takahirom/roborazzi | 1,098 | 2026-12-05 | Apache-2.0 | Roborazzi |
| S46 | google/accompanist | 7,859 | 2025-08-18 | Apache-2.0 | frozen library |
| S47 | android/nowinandroid | 22,172 | 2026-12-06 | Apache-2.0 | reference architecture |
| S48 | google/fonts | 20,858 | 2026-12-06 | per-family OFL.txt | fonts |
| S49 | notofonts/notofonts.github.io | 329 | 2026-12-06 | Apache-2.0 | Noto distribution |
| S50 | google/material-design-icons | 54,439 | 2026-10-23 | Apache-2.0 | Material Symbols |
| S51 | square/moshi | 10,164 | 2026-12-04 | Apache-2.0 | Moshi |
| S52 | Kotlin/kotlinx.serialization | 5,954 | 2026-12-04 | Apache-2.0 | serialization |
| S53 | google/dagger | 17,690 | 2026-12-06 | Apache-2.0 | Hilt |
| S54 | Calvin-LL/Reorderable | 1,391 | 2026-04-20 | Apache-2.0 | reorder |
| S55 | usuiat/Zoomable | 758 | 2026-12-06 | Apache-2.0 | zoom |
| S56 | valentinilk/compose-shimmer | 1,085 | 2026-07-09 | Apache-2.0 | shimmer |
| S57 | InsertKoinIO/koin | 10,027 | 2026-11-06 | Apache-2.0 | Koin |
| S58 | open-spaced-repetition/fsrs4anki | 4,157 | 2026-08-14 | MIT | FSRS |
| S59 | LibreTranslate/LibreTranslate | 17,929 | 2026-12-01 | AGPL-3.0 | self-hosted MT |
| S60 | argosopentech/argos-translate | 6,715 | 2026-11-28 | MIT | offline MT |
| S61 | LuteOrg/lute-v3 | 1,653 | 2026-09-05 | MIT | reading-based learning |
| S62 | open-spaced-repetition/free-spaced-repetition-scheduler | 745 | 2026-04-21 | MIT | FSRS reference |

## Platform and standards documentation

| ID | Source | URL | Date shown | Used for | Conf |
|----|--------|-----|-----------|----------|------|
| S63 | Compose text: style and paragraph | https://developer.android.com/develop/ui/compose/text/style-paragraph | current | LineBreak in TextStyle | high |
| S64 | `LineBreak` reference | https://developer.android.com/reference/kotlin/androidx/compose/ui/text/style/LineBreak | Added in 1.3.0 | presets; present in app's 1.7.0 | high |
| S65 | `TextAlign` reference | https://developer.android.com/reference/kotlin/androidx/compose/ui/text/style/TextAlign | Justify added 1.0.0 | justify support | high |
| S66 | App languages | https://developer.android.com/guide/topics/resources/app-languages | current | localeConfig, AppCompatDelegate, Android 13 corner cases | high |
| S67 | `LocaleManagerCompat` | https://developer.android.com/reference/kotlin/androidx/core/app/LocaleManagerCompat | Added in 1.9.0 | backport access | high |
| S68 | Baseline Profiles overview | https://developer.android.com/topic/performance/baselineprofiles/overview | current | AGP 9.1 support, macrobenchmark 1.5.0, profileinstaller 1.4.1 | high |
| S69 | Compose performance best practices | https://developer.android.com/develop/ui/compose/performance/bestpractices | current | derivedStateOf, LazyLayoutCacheWindow | high |
| S70 | Accessibility API defaults | https://developer.android.com/develop/ui/compose/accessibility/api-defaults | current | 48dp touch targets | high |
| S71 | String resources / plurals | https://developer.android.com/guide/topics/resources/string-resource | current | zero/one/two/few/many/other, pluralStringResource | high |
| S72 | Android 14 features | https://developer.android.com/about/versions/14/features | current | non-linear font scaling to 200% | high |
| S73 | `android.icu.text.BreakIterator` | https://developer.android.com/reference/android/icu/text/BreakIterator | current | sentence/word segmentation | high |
| S74 | Architecture recommendations | https://developer.android.com/topic/architecture/recommendations | current | layered, SSOT, UDF | high |
| S75 | Shrink code (R8) | https://developer.android.com/build/shrink-code | current | minify + resource shrinking | high |
| S76 | Reduce app size | https://developer.android.com/topic/performance/reduce-apk-size | current | size techniques | high |
| S77 | Fonts in Compose | https://developer.android.com/develop/ui/compose/text/fonts | current | res/font, FontFamily | high |
| S78 | `FontVariation` | https://developer.android.com/reference/kotlin/androidx/compose/ui/text/font/FontVariation | current | variable axes (API 26+) | high |
| S79 | `TextToSpeech` | https://developer.android.com/reference/android/speech/tts/TextToSpeech | current | pronunciation | high |
| S80 | Firestore quotas | https://firebase.google.com/docs/firestore/quotas | current | 1 GiB, 50k reads/day, 20k writes/day, 20k deletes/day, 10 GiB/month | high |
| S81 | Firestore offline persistence | https://firebase.google.com/docs/firestore/manage-data/enable-offline | current | on by default on Android; last write wins | high |
| S82 | ML Kit translation | https://developers.google.com/ml-kit/language/translation | updated 2026-11-19 | 50+ languages, offline, English pivot, attribution required | high |
| S83 | ML Kit language list | https://developers.google.com/ml-kit/language/translation/translation-language-support | current | `ar` and `ru` supported | high |
| S84 | W3C alreq (Arabic Layout Requirements) | https://www.w3.org/TR/alreq/ | W3C Note | kashida justification, bidi, line height, diacritics | high |
| S85 | Unicode UAX #9 | https://www.unicode.org/reports/tr9/ | current | bidi algorithm | high |
| S86 | Gale and Church 1993 | https://aclanthology.org/J93-1004/ | 1993 | length-based sentence alignment | high |
| S87 | Kotlin 2.0.20 notes | https://kotlinlang.org/docs/whatsnew2020.html | current | strong skipping on by default | high |
| S88 | Play target API levels | https://support.google.com/googleplay/android-developer/answer/11926878 | current | API 36 required from 2026-08-31 | high |
| S89 | Wikipedia:Copyrights | https://en.wikipedia.org/wiki/Wikipedia:Copyrights | current | text is CC BY-SA 4.0 | high |
| S90 | M3 typography | https://m3.material.io/styles/typography/overview | current | 30 styles, variable fonts | high |
| S91 | M3 Expressive announcement | https://m3.material.io/blog/building-with-m3-expressive | 2025-05-13 | 14 new/updated components, motion, emphasis | high |
| S92 | Fonts knowledge: measure | https://fonts.google.com/knowledge/using_type/understanding_measure_line_length | current | line length | medium |
| S93 | Fonts knowledge: line height | https://fonts.google.com/knowledge/using_type/choosing_a_suitable_line_height | current | line height | medium |
| S94 | Fonts knowledge: language support | https://fonts.google.com/knowledge/using_type/language_support_in_fonts | current | per-family script coverage | medium |
| S102 | Compose UI release notes | https://developer.android.com/jetpack/androidx/releases/compose-ui | 1.13.1 on 2026-12-02 | version dates; LineHeightStyle.Mode.PerLine, LazyLayoutCacheWindow | high |
| S103 | Material3 release notes | https://developer.android.com/jetpack/androidx/releases/compose-material3 | 1.5.0 on 2026-11-18 | 1.5.0 changes; Text supports TextAutoSize | high |
| S104 | Security release notes | https://developer.android.com/jetpack/androidx/releases/security | current | security-crypto history | medium |

## Font sources (Google Fonts repo, read 2026-12-07)

Verified by fetching `METADATA.pb` (subsets, category, file names) and confirming `OFL.txt` returns 200. Base: `https://raw.githubusercontent.com/google/fonts/main/ofl/<family>/`.

| ID | Family | Subsets in METADATA.pb | Variable file | TTF bytes | License |
|----|--------|------------------------|---------------|-----------|---------|
| S95a | Noto Naskh Arabic | arabic, latin, latin-ext, math, menu, symbols | NotoNaskhArabic[wght].ttf | 307,592 | OFL.txt |
| S95b | Noto Sans Arabic | arabic, latin, latin-ext, math, menu, symbols | NotoSansArabic[wdth,wght].ttf | 844,676 | OFL.txt |
| S95c | Noto Kufi Arabic | arabic, latin, latin-ext, math, menu, symbols | NotoKufiArabic[wght].ttf | not measured | OFL.txt |
| S95d | Amiri | arabic, latin, latin-ext, menu | static | 431,116 (Regular) | OFL.txt |
| S95e | Cairo | arabic, latin, latin-ext, menu | Cairo[slnt,wght].ttf | not measured | OFL.txt |
| S95f | IBM Plex Sans Arabic | arabic, cyrillic-ext, latin, latin-ext, menu | static weights | 235,924 (Regular) | OFL.txt |
| S95g | Readex Pro | arabic, latin, latin-ext, menu, vietnamese | ReadexPro[HEXP,wght].ttf | 278,544 | OFL.txt |
| S95h | Vazirmatn | arabic, latin, latin-ext, menu | Vazirmatn[wght].ttf | not measured | OFL.txt |
| S95i | Tajawal | arabic, latin, menu | static | not measured | OFL.txt |
| S95j | Scheherazade New | arabic, latin, latin-ext, menu | static | not measured | OFL.txt |
| S95k | Rubik | arabic, cyrillic, cyrillic-ext, hebrew, latin, latin-ext, menu | Rubik[wght].ttf | 359,804 | OFL.txt |
| S95l | Literata | cyrillic, cyrillic-ext, greek, greek-ext, latin, latin-ext, menu, vietnamese | Literata[opsz,wght].ttf | 955,132 | OFL.txt |
| S95m | Source Serif 4 | cyrillic, cyrillic-ext, greek, latin, latin-ext, menu, vietnamese | SourceSerif4[opsz,wght].ttf | not measured | OFL.txt |
| S95n | PT Serif | cyrillic, cyrillic-ext, latin, latin-ext, menu | static | not measured | OFL.txt |
| S95o | Merriweather | cyrillic, cyrillic-ext, latin, latin-ext, menu, vietnamese | Merriweather[opsz,wdth,wght].ttf | not measured | OFL.txt |
| S95p | Noto Serif | cyrillic, cyrillic-ext, greek, greek-ext, latin, latin-ext, math, menu, vietnamese | NotoSerif[wdth,wght].ttf | not measured | OFL.txt |
| S95q | Inter | cyrillic, cyrillic-ext, greek, greek-ext, latin, latin-ext, menu, vietnamese | Inter[opsz,wght].ttf | 876,576 | OFL.txt |
| S95r | Playfair Display | cyrillic, latin, latin-ext, menu, vietnamese | PlayfairDisplay[wght].ttf | 300,724 | OFL.txt |
| S95s | Plus Jakarta Sans | cyrillic-ext, latin, latin-ext, menu, vietnamese | PlusJakartaSans[wght].ttf | 176,288 | OFL.txt |

`ofl/notoserifarabic` returns HTTP 404: the Arabic serif family in the repo is Noto Naskh Arabic (S95a).

## Product references

| ID | Product | URL | Used for | Conf |
|----|---------|-----|----------|------|
| S96 | LingQ | https://www.lingq.com/ | vocabulary built from real content | low |
| S97 | Beelinguapp | https://beelinguapp.com/ | parallel texts with reading and listening | low |
| S98 | Readwise Reader | https://readwise.io/read | save-and-read with highlights | low |
| S99 | Readlang | https://readlang.com/ | tap a word to translate, flashcards from reading | low |
| S100 | Lute v3 manual | https://luteorg.github.io/lute-manual/ | reading-first learning model | medium |
| S101 | Anki | https://apps.ankiweb.net/ | spaced repetition review | low |
| S107 | Unsplash license | https://unsplash.com/license | cover image licensing | medium |

## Checked and rejected

| Source | Why not used |
|--------|--------------|
| https://openverse.org/ | HTTP 403 to direct fetch; nothing claimed. |
| fonts.google.com Arabic type lesson | Redirects to the "Using type" index; Arabic typography claims come from W3C alreq (S84). |
| developer.android.com RTL guide URLs | HTTP 404; direction facts come from API references and platform behavior. |
| `TextAutoSize` reference path | HTTP 404; TextAutoSize confirmed via S103 and the package index. |
| Play AAB requirement, Wikimedia Commons per-file licensing, Firebase Auth free-tier limits | Not fetched on 2026-12-07; no claim depends on them. Listed as open verification items. |
