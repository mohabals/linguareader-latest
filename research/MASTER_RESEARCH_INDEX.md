# Master Research Index

Bilingual Reader research program, prepared 2026-12-07 (EET) for Mohab. Research only: no application source code was changed. The only addition to the repository is this `/research` directory.

## What this is

Nine documents that answer one question: what should this app adopt, from free and open-source options, to become a genuinely good Arabic and Russian reading app, without breaking what already works.

Method, applied to every claim:
1. Read the actual repository at `main` (commit c60f244, 2026-12-07) before researching anything: build files, dependency versions, source layout, manifest, CI.
2. Open every candidate resource rather than listing links: Maven metadata and POMs for versions, GitHub repository metadata for maintenance and licenses, Google Fonts `METADATA.pb` and `OFL.txt` for script coverage, official Android and Firebase docs for platform behaviour.
3. Record an access date (2026-12-07) and a source ID for every fact. Source IDs resolve in SOURCE_CATALOG.md.
4. Separate verified facts from recommendations. Tables say which is which.
5. Check every recommendation against the app's real versions before proposing it, and say when an upgrade is a precondition.

## Stack, verified from the repository (not assumed)

| Item | Value | Source |
|------|-------|--------|
| App | Kotlin, Jetpack Compose, single `:app` module, 15,852 Kotlin LOC | S1 |
| Package | `namespace com.example`, `applicationId com.aistudio.storyreader.fklpwq` | S1a |
| SDK | compileSdk 36.1, targetSdk 36, minSdk 24, Java 11 target | S1a |
| Kotlin / AGP / KSP | 2.2.10 / 9.1.1 / 2.3.5 | S1b |
| Compose | BOM 2024.09.00, so ui 1.7.0 and material3 1.3.0 | S3 |
| Firebase | BOM 34.12.0, so auth 24.0.1 and firestore 26.2.0, project `duallingu` | S24 |
| Data | Room 2.7.0, Moshi 1.15.2, Retrofit 2.12.0, OkHttp 4.10.0, Coil 2.7.0 | S1b |
| Auth | credentials 1.5.0, googleid 1.1.1, security-crypto 1.1.0-alpha06 | S1b |
| Distribution | debug-signed APKs on GitHub releases, about 26.6 MB each | S1f |
| CI | Gradle 9.3.1, JDK 17, unit tests, API 34 emulator tour, screenshots | S1c |

Current stable for comparison: Compose BOM 2026.12.00 (ui 1.13.1, material3 1.5.0), Kotlin 2.5.0, AGP 9.5.3, Firebase BOM 35.2.0, Room 2.8.5, Coil 3.6.3, OkHttp 5.5.1 (S2-S29).

## Documents

| Document | Question it answers | Start here if |
|----------|--------------------|----------------|
| [DESIGN_INSPIRATION.md](DESIGN_INSPIRATION.md) | What should the reading, feed and onboarding surfaces look and feel like, and what do comparable products do? | You want direction and screen-level decisions |
| [UI_LIBRARIES.md](UI_LIBRARIES.md) | Which libraries to adopt, which to leave, with versions, licenses, maintenance and compatibility scores | You are choosing dependencies |
| [PERFORMANCE_RESEARCH.md](PERFORMANCE_RESEARCH.md) | What limits speed and reliability today, and what to measure | You want the cheapest wins first |
| [ARCHITECTURE_RESEARCH.md](ARCHITECTURE_RESEARCH.md) | How the code is organised, what breaks as it grows, and a staged target | You are planning refactors |
| [ASSETS_AND_RESOURCES.md](ASSETS_AND_RESOURCES.md) | Fonts per script, icons, images, audio, size budget, licensing | You are fixing typography or app size |
| [LOCALIZATION_RESEARCH.md](LOCALIZATION_RESEARCH.md) | How to make Arabic and Russian real: strings, RTL, bidi, plurals, font scale | You are starting the Arabic/Russian work |
| [IMPLEMENTATION_RECOMMENDATIONS.md](IMPLEMENTATION_RECOMMENDATIONS.md) | What to do, in what order, at what cost, and what was rejected | You want the plan |
| [SOURCE_CATALOG.md](SOURCE_CATALOG.md) | Every source, its URL, date, type and confidence | You are checking a claim |

## The ten recommendations, one line each

1. Extract all strings and add Arabic and Russian resources (S71, S1e).
2. Make the reading surface direction-aware per article and bidi-safe (S84, S85).
3. Adopt script-complete fonts, subset at build time (S95a, S95k, S95l).
4. Upgrade the Compose BOM to 2026.12.00 in a branch and verify (S2, S4).
5. Make Room the single source of truth and Firestore a batched sync channel (S74, S80).
6. Turn on R8, resource shrinking and a baseline profile (S75, S68).
7. Remove local password storage in favour of Firebase persistence (S1d).
8. Add ML Kit offline translation as a fallback (S82, S83).
9. Use Paging 3 and Coil 3 for the feed (S14, S27).
10. Split the 2,044-line ViewModel and add a manual DI container (S74, S47).

## What was rejected

Accompanist (frozen since 2025-08-18), `material-icons-extended` (frozen at 1.7.8), Haze over text, custom text rendering, self-hosted translation servers, ConstraintLayout for Compose, paid translation APIs, and a design system built from scratch. Reasons in IMPLEMENTATION_RECOMMENDATIONS.md.

## Conflicts with standing decisions

- The 2026-12-03 rule "plain Material 3, remove all custom theming" was revoked on 2026-12-07. These documents keep typography, bidi, reading-comfort and accessibility findings independent of the visual-identity choice, and flag where a custom system would change the component recommendations.
- The parallel development program owns application code. This directory is a proposal set, not a change log.

## Open decisions needed from Mohab

1. Arabic-Indic or Latin digits in Arabic text.
2. Whether UI language follows the system, the content, or the user.
3. Play Store distribution or GitHub APKs only.
4. Vocabulary review with reminders, or passive saved-word lists.
5. Custom visual identity, or Material 3 with app-level tokens.

## Keeping this current

Every version in these documents is a point-in-time observation with a date. Before acting on any table, re-read the Maven metadata URL or release notes listed in SOURCE_CATALOG.md; AndroidX releases monthly and Compose moved from 1.7.0 to 1.13.1 in the two years this app sat still. Re-run the repository inspection (build files, dependency catalogue, strings) before starting a new wave, because the parallel development program changes them.
