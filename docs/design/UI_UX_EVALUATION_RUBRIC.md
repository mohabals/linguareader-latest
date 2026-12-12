# UI/UX evaluation rubric

This is the gate. Nothing visual ships without a score, and a score without evidence does not count.

## 1. The categories and their weights

The weights are the owner's, taken from the brief he set on 12 December 2026. They do not change
without him.

| Category | Weight | What it measures |
| --- | --- | --- |
| Visual hierarchy | 15% | One thing leads. The eye lands on the content, then on the primary action, then on support. Nothing competes with the content. |
| Typography and readability | 10% | Type scale respected, line length and leading comfortable, weights real, scripts rendered in a face that covers them. |
| Spacing and alignment | 10% | Values from the scale, one rhythm per screen, optical alignment, deliberate white space, insets respected. |
| Navigation and usability | 15% | Places have one name, back is predictable, the primary action is obvious, a new user can act without instructions. |
| Interaction and animation | 10% | Feedback on every action, correct states, gestures that move exactly one step, motion that explains and never delays. |
| Accessibility | 10% | Contrast measured, 48dp targets, semantics, headings, live regions, dynamic type, colour independence, reduced motion. |
| Consistency | 10% | One component per job, one theme, one set of names, one set of patterns across screens. |
| Performance | 10% | No work in composition, stable keys, correct list behaviour, images sized, motion off the layout thread, no jank on a release build. |
| Arabic and Russian support | 10% | Content direction correct, interface translatable, fonts cover the scripts, mirrored icons, layout survives +40% text. |

## 2. Scoring each category

Score 0 to 10 per category, in whole numbers, against the anchors:

| Score | Meaning |
| --- | --- |
| 10 | Could be published as an example of the pattern. Nothing to fix. |
| 9 | Excellent. At most a nit that no user would notice. |
| 8 | Good. Passes every rule in the constitution; minor polish left. |
| 7 | Solid with one visible weakness. |
| 6 | Works, but the weakness is visible to a user. |
| 5 | Half right. A user would notice and would be slowed down. |
| 4 | Clear defect in a main path. |
| 3 | Broken for a real use case. |
| 2 | Mostly broken. |
| 1 | Present but unusable. |
| 0 | Absent. |

Weighted total: sum of (category score x weight) / 10, out of 100.

## 3. Rules of the gate

1. **85/100 minimum to approve.**
2. **95/100 is the target.** Anything below 95 has a named next step.
3. **No critical accessibility failure.** Critical means: text below 4.5:1, a target below 48dp on a
   primary action, a control unusable with a screen reader, or content unreachable at a large font
   size. One critical failure means not approved, whatever the total.
4. **No critical functionality failure.** A setting that does nothing, an action that loses data, a
   primary flow that dead-ends. Also not approved.
5. **Every score carries evidence.** File and line for a code finding; a measured ratio for contrast;
   a screenshot for a visual claim; a performed interaction and its result for behaviour.
6. **Never inflate.** If the honest score is 45, the score is 45 and the roadmap says what raises it.
   A high score on work nobody has looked at is worse than a low one.

## 4. Current honest scores

Scored against `main` at `7337cce`, from the audits in `SCREEN_AUDITS/`. Category scores with the
evidence behind each are in the individual audits; the weighted totals:

| Screen | Score | Gate |
| --- | --- | --- |
| Explore feed | **56.5 / 100** | Not approved (below 85, one critical accessibility failure) |
| Reader, Bilingual Feed | **45.0 / 100** | Not approved (critical accessibility failure, critical functionality failure) |
| Reader, Single Cards | **49.5 / 100** | Not approved (critical accessibility failure, critical functionality failure) |
| Words (saved) | **49.0 / 100** | Not approved (below 85, accessibility failures) |
| Settings | **68.0 / 100** | Not approved (below 85) |
| App shell (navigation and theme) | **51.5 / 100** | Not approved (critical: reader ignores the theme setting) |

These numbers are low because the app has never been scored before, and because two of its core
surfaces (the reading cards and the shell) break rules that a first review would catch. They are not
a judgement of the effort that went into the app; they are the distance to the standard in
`DESIGN_CONSTITUTION.md`.

The two critical failures that block approval of the reading screens regardless of score:

1. Every non-focused card renders its text at 45% alpha: 2.1:1 in light, 2.7:1 to 3.9:1 in dark
   (`ui/UiExtensions.kt:116`).
2. The "Always show translations" setting is wired only into the Words screen; both reader modes
   hardcode it off (`ReaderScreen.kt:298`, `BilingualFeedComponent.kt:269`), and the view model
   default is `true` (`ReaderViewModel.kt:104`).

## 5. What a passing screen looks like

For a screen to reach 85, all of these have to be true, and each maps to a category above:

- One clear entry point, one primary action, no competing chrome.
- Type from the scale, at least `bodyLarge` for reading text, real weights, scripts covered.
- Spacing from the scale, 16dp list inset, 24dp form inset, insets respected.
- One name per place, back behaves, no instruction paragraphs.
- Feedback on every action, correct pressed and disabled states, one gesture one step.
- Contrast measured, 48dp targets, TalkBack usable, 200% font scale usable.
- One component per job, one theme, no per-screen overrides.
- Stable keys, no work in composition, images sized, motion off the layout thread.
- Arabic and Russian content correct in both directions, interface extractable.

## 6. Evidence format

Every scored review ends with this block, filled in:

```
Screen: <name>
Commit: <sha>
Theme(s) checked: light, dark
Font scale checked: 100%, 200%
Languages checked: <target language>, <native language>

| Category | Score | Evidence |
| --- | --- | --- |
| Visual hierarchy | x/10 | <file:line, screenshot, or measurement> |
| ... | | |

Weighted total: xx.x / 100
Critical accessibility failure: yes/no, and what
Critical functionality failure: yes/no, and what
Gate: approved / not approved
Next step: <the one change that raises the score most>
```

A review without screenshots of the rendered result is incomplete, whatever the score says.
