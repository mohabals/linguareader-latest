# Bilingual Reader design documentation

This folder is the app's UI/UX knowledge base, rules and evaluation system. It exists so that
every design decision in this repository is made the same way: grounded in the app's real code,
in official platform documentation, and in a scored review that has to be earned.

Phase 1 (this set) is research and documentation only. No production code changed.

## Read in this order

| File | What it is for |
| --- | --- |
| `DESIGN_CONSTITUTION.md` | The rules that apply to every screen, every time. Start here. |
| `DESIGN_SYSTEM.md` | The tokens that exist today, their measured values, and the rules for using them. |
| `UX_GUIDELINES.md` | Journeys, navigation, states, copy, forms, sheets, error handling. |
| `COMPONENT_LIBRARY.md` | Every reusable composable that exists, its anatomy, states and gaps. |
| `ANIMATION_GUIDELINES.md` | Motion tokens, the animations that exist today, and the limits. |
| `ACCESSIBILITY.md` | Measured contrast, touch targets, semantics, TalkBack, dynamic type. |
| `LOCALIZATION.md` | Arabic RTL and Russian LTR rules, and the gaps that block them today. |
| `DESIGN_REFERENCES.md` | Official sources, what we take from each, platform requirement vs preference. |
| `UI_UX_EVALUATION_RUBRIC.md` | The scoring system, the 85 approval gate, the 95 target, and current honest scores. |
| `SCREEN_AUDITS/` | One audit per screen, with file and line for every finding. |
| `PHASE1_RESEARCH_REPORT.md` | The closing report: sources, principles, recommendations, roadmap. |

## How the documents are kept honest

- Every finding in `SCREEN_AUDITS/` cites a file and line in this repository. If a finding cannot be
  pointed at in the code, it does not belong in an audit.
- Every colour, size and duration quoted here was read out of `app/src/main/java/com/example/ui/theme/Tokens.kt`
  or measured from it, not remembered.
- Platform requirements and design preferences are labelled separately. A preference can be argued
  with; a requirement cannot be waived by taste.

## Status at the time of writing

Written against `main` at commit `7337cce` (the merge of PR #63). The reader paging work in flight on
`reader-paging` is not part of this documentation; the audits describe the reader as it stands on
`main`.
