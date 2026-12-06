# Design Inspiration

Scope: what "good" looks like for a bilingual reading app, what to borrow, and what to avoid. This document describes direction, not a finished visual design. It does not decide between Material 3 defaults and a custom visual identity; that is his call (see the conflict note at the end).

## The job to be done
A person opens the app to read a short article in a language they are learning, with a translation they can reveal or hide. Everything else in the app exists to get them back into that state quickly. Design decisions should be judged by one question: does this make the next minute of reading calmer and clearer?

## Verified references worth studying

| Reference | What it says | What to take from it |
|-----------|--------------|----------------------|
| Material 3 typography (S90) | 30 type styles: 15 baseline, 15 emphasized; variable fonts; Material tokens define font, line height, size, tracking and weight | Use the type scale instead of hand-picked sizes; define the reader's typography as tokens so font scale and script switching are one change |
| Material 3 Expressive (S91, 2025-05-13) | An evolution of M3 with 14 new or updated components, motion physics and shape/emphasis updates; Google reports research where expressive screens let people spot key elements up to four times faster | Borrow the emphasis and shape system for the feed and progress surfaces. Do not apply it to the reading page, where calm beats expression |
| Google Fonts knowledge: measure (S92) and line height (S93) | Line length and leading are the two biggest readability levers | Cap the reading measure and set leading per script instead of one global value |
| Google Fonts knowledge: language support (S94) | Families differ in script coverage | Pick families by script coverage first, style second (see ASSETS_AND_RESOURCES.md) |
| W3C Arabic layout requirements (S84) | Arabic justification uses kashida and wider glyph forms; diacritics must stay with their letters; bidi lines break differently | Do not apply Latin justification settings to Arabic; leave Arabic unjustified by default, or use kashida-aware justification only if a library provides it |
| Wikipedia licensing (S89) | Wikipedia text is CC BY-SA 4.0 | Attribution is part of the design, not a legal footnote: a visible source line on every article |

## Products worth learning from (public pages, read 2026-12-07)

| Product | Positioning as published | Pattern worth borrowing | What not to copy |
|---------|--------------------------|-------------------------|------------------|
| Beelinguapp (S97) | parallel texts with reading and listening, 23 languages | the side-by-side pair as the primary reading unit | dense chrome around the text |
| LingQ (S96) | learn from podcasts, books and TV; vocabulary grows from what you read | known-word highlighting and a vocabulary that fills from reading | its busier dashboard-first home |
| Readlang (S99) | click a word to translate, flashcards from reading, 100+ languages | one-tap word translation with an inline gloss | toolbars that compete with the text |
| Readwise Reader (S98) | one place to save, search and highlight | a calm reading surface and a strong "continue reading" affordance | the power-user density |
| Lute v3 (S100) | open-source learning-through-texts tool | sentence-level status (new, learning, known) as a quiet signal | the desktop-first information layout |
| Anki (S101) | spaced repetition review | review as a short, bounded daily session | deck management as a core screen |

## Concrete direction (recommendation)

### Reading surface
- Only the article title, the text and a thin progress line. No bottom bar over the text; collapse controls while scrolling and bring them back on tap.
- Measure: about 55-70 Latin characters per line, about 35-45 Arabic characters. On phones this means 20-24dp side margins, not 16dp.
- Leading: 1.5-1.7 for Latin and Cyrillic, 1.7-2.0 for Arabic with diacritics. Set per script, not globally.
- Type size: body 18-20sp default, user-adjustable 14-28sp through the existing font scale setting (the ViewModel already holds `fontSizeScale`, S1d).
- Translation presentation: stacked under each sentence, revealed on tap, with a 150-200 ms fade. Never move the tapped line: reserve the space, or the reader loses their place.
- Sentence pair separation: whitespace and a subtle divider, not boxes. Boxes around every sentence turn an article into a spreadsheet.

### Tap-to-translate
- Tap a sentence toggles its translation; long-press selects a word for the vocabulary list.
- The current implementation makes the whole sentence clickable (S1d, SentenceItemView.kt line 295). Add a pressed state so the tap feels acknowledged, and keep the target at 48dp minimum (S70).
- Show which sentence is active with a background tint, not an outline.

### Progress
- One thin line at the top of the reading page for position within the article, plus a percentage in the library card.
- Resume by sentence index rather than scroll offset, so a font-size change does not lose the place.
- Daily goal shown once, on the library screen, not inside the reader.

### Feed and story cards
- Card = cover thumbnail, target-language title, one line of the source language, language badge, estimated reading time, progress ring if started.
- Three fixed rows: Continue reading, For you, Trending. Infinite scroll only inside "For you".
- Skeleton cards while loading, never a spinner in the middle of an empty page.

### Onboarding
- Three screens maximum: choose what you are learning, choose what you already know, pick interests. Then land in the reader with a first article open.
- Language choice must set both the UI language and the content language, with a "same as system" default.
- The current onboarding is 1,466 lines (S1d) and asks for far more than this.

### Motion and feedback
- 150-250 ms, standard easing, only for state changes the user caused.
- Save-word, streak and completion feedback as a small bottom sheet, not a full-screen celebration.

### Accessibility
- 48dp minimum targets (S70), contrast checked in both themes, TalkBack labels on icon-only buttons, and layouts that survive 200% font scale (S72).

## Anti-patterns already visible in the code

| Pattern | Why it hurts | Evidence |
|---------|--------------|----------|
| Monospace font for translation text | monospace breaks Arabic shaping rhythm and looks like code | S1d, ReaderScreen.kt line 356 and BilingualFeedComponent.kt line 265 |
| Two unused bundled fonts while the theme uses defaults | inconsistent typography, wasted size | S1d, Type.kt |
| Everything in bottom sheets | deep settings become a stack of sheets with no sense of place | current screen inventory, S1d |
| Full-screen celebration dialogs for progress | interrupts reading | S1d (`celebrationMessage`) |

## Conflict to resolve with him

He reversed the "plain Material 3, no custom theming" rule on 2026-12-07 and may now carry a custom design system. This document assumes a Material 3 base with M3 Expressive components and a small set of app-level tokens (spacing, type per script, one accent colour). A fully custom system would change the component choices in UI_LIBRARIES.md but not the typography, bidi, reading-comfort or accessibility findings, which are platform facts.
