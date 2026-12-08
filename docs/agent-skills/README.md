# Agent skills for Bilingual Reader

Ten skills that describe how work on this repository is done. They are plain
Markdown on purpose: any agent or person can read them without extra tooling,
and they live with the code they describe.

Each file has the same shape: what the skill owns, when it should be picked up,
which tools it needs, the workflow, the quality bar, how the work is validated,
and what it must not do.

| Skill | Use it for |
| --- | --- |
| android-architect | structure, state, layering, dependency choices |
| compose-ui-engineer | Compose screens, state hoisting, recomposition |
| premium-ui-ux | visual quality, hierarchy, motion, empty and error states |
| design-system-engineer | theme, colour, type, spacing, component variants |
| android-performance | startup, jank, memory, network and cache work |
| kotlin-code-review | reviewing a diff before it lands |
| android-testing | unit, Robolectric, screenshot and emulator tests |
| accessibility-auditor | TalkBack, touch targets, contrast, font scaling |
| android-security | secrets, data at rest, Firebase rules, dependencies |
| release-engineer | versioning, signing, CI, APK delivery |

Project facts these skills assume: Kotlin 2.2.10, AGP 9.1.1, Gradle 9.3.1,
compileSdk 36, minSdk 24, Jetpack Compose with Material 3, Room, Moshi,
Firebase Auth and Firestore, Robolectric and Roborazzi for tests, and a
GitHub Actions pipeline that builds and tours the app on an api-34 emulator.
