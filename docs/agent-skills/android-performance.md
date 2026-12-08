# android-performance

## Description
Finds and fixes measurable slowness: cold start, jank, memory growth, network
waiting. Use it when the app feels slow or when a load can hang.

## Activate when
- startup or scrolling is reported slow
- a screen spins without ending
- memory grows over a session

## Responsibilities
- Measure before changing anything, and keep the number.
- Prefer fixing the cause over caching the symptom.
- Every network call has an overall timeout, not just a socket timeout.
- Heavy work stays off the main thread.

## Required tools
Macrobenchmark and baseline profiles when they build cleanly, LeakCanary on
debug builds, `adb shell dumpsys gfxinfo`, and the CI emulator for timing runs.

## Workflow
1. Reproduce and record a baseline number.
2. Find the cause with a trace or a profiler run.
3. Change one thing.
4. Re-measure and report both numbers.

## Quality standards
- No claim of improvement without a before and after number.
- No timeout added without also handling the timeout error in the UI.

## Validation
The measured comparison, plus `gradle testDebugUnitTest`.

## Restrictions
LeakCanary stays on debug builds only. No benchmark dependency in the
production variant.
