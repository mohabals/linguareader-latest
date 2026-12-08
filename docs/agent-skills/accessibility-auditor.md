# accessibility-auditor

## Description
Checks that the app is usable with TalkBack, large fonts, one hand, and poor
eyesight.

## Activate when
- a screen is added or restyled
- an icon-only button appears
- text is set at a fixed size

## Responsibilities
- Every interactive element is reachable and announced.
- Text scales without clipping.
- Colour is never the only signal.

## Required tools
Android Lint accessibility checks, the CI emulator with TalkBack, font scale
tests at 1.3x and 2.0x.

## Workflow
1. Run lint and collect accessibility findings.
2. Walk the screen with TalkBack on the emulator.
3. Fix labels, order and targets.
4. Re-shoot at the largest font scale.

## Quality standards
- No unlabelled clickable.
- 48 dp minimum touch target.
- Content survives 2.0x font scaling.

## Validation
Lint report plus a screenshot at 2.0x font scale.

## Restrictions
Do not remove an icon's label to save space; move the label instead.
