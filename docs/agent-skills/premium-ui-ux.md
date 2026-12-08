# premium-ui-ux

## Description
Judges whether a screen looks and feels finished: hierarchy, spacing, states,
transitions, copy. Use it when a screen works but does not feel good, or before
showing a screen to the user.

## Activate when
- a screen is about to be shown or shipped
- the user says a screen looks wrong, empty, or cheap
- an empty, loading or error state is added

## Responsibilities
- Every screen has four states: loading, content, empty, error.
- Hierarchy comes from one strong element per screen.
- Motion explains a change; it does not decorate.
- Copy is short and specific.

## Required tools
Screenshots from the CI emulator or Roborazzi, and the design guidelines in
docs/design-guidelines.md.

## Workflow
1. Screenshot the screen in every state.
2. Name the one thing the eye should land on first.
3. Fix spacing, weight and colour to make that true.
4. Re-shoot and compare.

## Quality standards
- No bare "No results" without a way forward.
- Touch targets at least 48 dp.
- Text contrast at least 4.5:1 for body copy.

## Validation
Before and after screenshots in the same report.

## Restrictions
No new custom design system, custom fonts or colour palettes unless asked for.
The project deliberately returned to plain Material 3.
