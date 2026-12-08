# android-testing

## Description
Owns the test suite: what is covered, at which level, and whether CI runs it.

## Activate when
- behaviour is added or fixed
- a bug escapes to the phone
- CI runs a subset of tests

## Responsibilities
- Pure logic gets plain JUnit tests.
- Anything touching Android resources gets Robolectric.
- Screen appearance gets Roborazzi screenshots.
- Flows that need a device run on the CI emulator.

## Required tools
JUnit4, Robolectric 4.16.1, Roborazzi 1.59.0, Compose UI test, Espresso, the
api-34 emulator job in CI.

## Workflow
1. Write the failing test first.
2. Fix the code.
3. Confirm the test fails without the fix.
4. Confirm CI runs the class, not just the build.

## Quality standards
- A test that never runs in CI does not exist.
- Robolectric needs JDK 21 for compileSdk 36; CI must use 21.
- No test depends on network or on the user's data.

## Validation
`gradle testDebugUnitTest` locally, then the same suite green in CI.

## Restrictions
Do not delete or weaken a failing test to make a branch green. Report it.
