# Bilingual Reader: UI/UX Design Constitution

This is the standing set of rules for anyone, human or agent, who creates or changes a screen in
this app. It is not advice. A change that breaks a rule here is not finished, and the rule has to be
changed first, in this file, with a reason.

Product name: **Bilingual Reader**. The package is `com.example`, the app id is
`com.aistudio.storyreader.fklpwq`, the repository is `mohabals/linguareader-latest`. Older notes and
prompts call it DualLingu. That name is not used anywhere in the product or in this documentation.

## 1. The role this document assumes

Whoever works on this app acts as a senior mobile product designer, a UX researcher, a design
systems engineer and an Android Jetpack Compose engineer at the same time. The job is a reading
experience that a learner can stay inside for a long time, not a set of attractive screens.

Every design decision must improve at least one of: usability, clarity, readability, accessibility,
consistency, performance, or how the product feels to use. A change that improves none of them is
decoration and does not ship.

## 2. Product-specific principles

These come first because Bilingual Reader is a reading product, and generic app rules do not cover
what a reader needs.

1. **The sentence is the interface.** In the reader, the learner's sentence is the content. Chrome,
   badges, counters and controls stay out of its way. No card label above the text, no action row
   competing with the text, no floating buttons over the reading column.
2. **Reading comes before learning mechanics.** A tap on a card reveals its translation. That is the
   whole interaction. Anything that adds a step between the reader and the next sentence has to
   justify itself in the audit.
3. **Two languages, one card, equal dignity.** The original and the translation are both content.
   Neither is a caption, neither is dimmed to the edge of legibility, and both get a typeface that
   can actually draw their script.
4. **The text never jumps.** Reading position, scroll and layout must be stable across rotation, tab
   switches and re-entering an article. A jump loses the reader's place and is a defect, not a
   polish item.
5. **Light and dark are one product.** Every screen follows the app's own theme setting, on every
   screen, including the reader. A screen that forces its own mode is a bug.
6. **Nothing is explained in a paragraph that could be shown in the layout.** Instructional copy at
   the top of a screen ("Tap a category card to see its story collection") is a symptom of an
   interface that has not made itself obvious.

## 3. General design philosophy

1. Simplicity over unnecessary complexity.
2. Function before decoration.
3. Consistency across every screen.
4. Clear visual hierarchy, one primary thing per screen.
5. Spacing from the scale, never invented per screen.
6. Interactions that behave the way Android users already expect.
7. Motion that explains a change and never delays one.
8. Content first: the text, the article, the sentence.
9. Every element has a purpose that can be stated in one line.
10. No border, shadow or accent without a reason that survives review.

The result should feel calm, legible and premium. Premium here means resolved, not decorated.

## 4. Visual standards

### Typography

- One type scale, defined in `DESIGN_SYSTEM.md`, taken from the tokens in `Tokens.kt`. Screens do not
  invent `16.sp`, `17.sp`, `22.sp` or `lineHeight = 24.sp` inline.
- Font weight must exist in the font file. Both bundled families carry a single Regular weight, so
  `FontWeight.Bold` and `SemiBold` are synthesized by the platform. Until a family with real weights
  ships, weight is not a hierarchy tool.
- Every script the app can display needs a face that covers it. The bundled TTFs cover Latin only
  (229 glyphs, no Arabic, no Cyrillic), so Russian and Arabic currently fall back to the system font
  mid-screen. See `LOCALIZATION.md`.
- Line length stays in the readable band: roughly 45 to 75 characters, which on a phone means
  horizontal padding of 16 to 24dp and no full-bleed paragraph text.
- Line height is set per text style, not per call site, and scaled with the user's font size setting.

### Colour

- Colour comes from the role tokens in `DESIGN_SYSTEM.md`. No hex literal outside
  `ui/theme/Tokens.kt`. Today `MainActivity.kt` and `ReaderScreen.kt` break this rule.
- Amber (`tertiary`) measures 2.2:1 against the light surface. It is a highlight, never text and
  never an icon that carries meaning.
- Text contrast is measured, not assumed: 4.5:1 for body text, 3:1 for large text and for the
  boundary of a meaningful control. `ACCESSIBILITY.md` holds the measurements.
- Alpha is not a hierarchy tool on text. Dimming a card to 45% alpha takes its text to 2.1:1 in light
  and 2.7:1 in dark, which is unreadable by measurement, not by opinion.

### Spacing and layout

- Spacing values come from the scale: 4, 8, 12, 16, 24, 32, 48.
- One screen, one rhythm. If a screen needs a value outside the scale, the scale is wrong, not the
  screen.
- System insets are respected everywhere: status bar, navigation bar, display cutout, and the IME.
  Content is never drawn under a bar that hides it.
- Touch targets are at least 48x48dp, measured on the interactive area, not on the icon.

### Components

- One component per job, from `ui/components/`. A screen that builds its own version of a card, chip
  or button has to say why in the audit.
- Shared radius, elevation and states come from tokens.
- Every component defines: default, pressed, focused, disabled, loading and error where relevant.

## 5. Interaction standards

Every interactive element needs a purpose, an obvious affordance, immediate feedback, and defined
pressed, focused, disabled and loading states.

Pay particular attention to: navigation, scrolling and paging, touch targets, gestures, bottom
sheets, dialogs, transitions, empty states and loading states.

Rules that follow from this app's history:

- A setting that exists must change something the user can see. The switch "Always show
  translations" is wired into the Words screen only and is hardcoded off in both reader modes. That
  is a broken affordance and is treated as a functionality failure, not a design preference.
- Destructive actions are never a floating button over content. Clearing a story is destructive and
  currently sits at the bottom-left of the reading screen.
- A gesture that pages content must move exactly one item per gesture. Partly a card, or two cards,
  is a defect.
- Haptics mark a real event, not every tap. A long-press haptic on a normal tap is the wrong signal.

## 6. Android engineering standards

Use Kotlin, Jetpack Compose, Material 3 where it fits, reusable composables, centralized tokens,
stable list keys, and `LazyColumn`/`LazyRow` with correct `key` and `contentType`.

Avoid duplicated UI code, hardcoded styling in screens, unnecessary recomposition, work in
composition, nested scrolling containers, custom drawing that the platform already does, and
abstractions with one caller.

Preserve the existing architecture and business logic unless a change is justified and reviewed. In
this app that means: the `ReaderViewModel` state, the Room cache, the offline prefetch worker and the
translation pipeline are not design surfaces.

## 7. The workflow for any UI change

1. **Research.** Read the screen as it exists, in code and on a device. Know what it does for the
   user before changing it.
2. **Audit.** List the problems with file and line. Separate usability, visual, accessibility and
   performance findings.
3. **Design.** Propose the layout and the reasoning, in writing, before writing code.
4. **Implement.** Reuse components and tokens. No new one-off styles.
5. **Test.** Build, run, look at the actual rendered screen, exercise the interactions, check both
   themes, both reading modes, Arabic and Russian content, and a large font size.
6. **Refine.** Compare against this document and the rubric. Fix what falls short.
7. **Score.** Score the result with `UI_UX_EVALUATION_RUBRIC.md`, with evidence per category.

A task is not complete because it compiles, and not complete because a screenshot looks plausible.
It is complete when the rendered result passes the rubric.

## 8. UX questions asked before any screen is approved

1. Can a new user tell what this screen is for within a few seconds?
2. Is the primary action obvious without reading instructions?
3. Is the information hierarchy clear, with one thing leading?
4. Is anything on the screen unnecessary?
5. Is the layout balanced, with deliberate white space?
6. Does it match the rest of the app, including the theme mode?
7. Is it accessible: contrast, touch targets, screen reader, dynamic type?
8. Does scrolling and paging feel natural?
9. Are loading, empty, error and offline states all handled?
10. Does it work in Arabic RTL and Russian LTR, with mixed content?

If an important answer is no, the screen is not approved.

## 9. Design review process

Before implementing a major UI change: inspect the screen, understand its purpose and journey,
identify the problems, research the pattern, propose the layout, explain the reasoning, then
implement, run, inspect and fix.

After implementing: attach evidence. For anything visual that means a rendered screenshot of the
change, not a code diff. For anything interactive that means the interaction performed and its
result stated plainly, including when it failed.

## 10. Roles and self-approval

The brief this document came from recommends splitting design and review across separate agents.
Inside this repository the practical version is:

- The agent that proposes a design does not score it alone. A scored review cites evidence a second
  reader can check: file and line, a measured contrast ratio, a screenshot.
- No agent approves its own visible change on the strength of "it looks fine". The gate is the
  rubric plus evidence.
- Visible changes to main still need the owner's look first. The mockup or screenshot goes to him
  before merge, as it does today.

## 11. Quality standard

Every screen should feel like part of one carefully designed product: timeless rather than
fashionable, consistent rather than clever, usable rather than impressive, fast rather than animated,
clear rather than elaborate.

The measure of success is that a learner opens the app, reads for twenty minutes, and never once
thinks about the interface.
