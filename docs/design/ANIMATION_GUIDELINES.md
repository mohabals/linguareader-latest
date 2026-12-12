# Animation and motion guidelines

Motion in this app has one job: explain what changed. It never delays a reader, never runs for its
own sake, and never moves text while the user is reading it.

## 1. Tokens

`Motion` in `ui/theme/Tokens.kt`:

| Token | Value | Intended use |
| --- | --- | --- |
| `stateMs` | 120 | colour, icon and selection changes |
| `enterMs` | 200 | entering and exiting a small element |
| `screenMs` | 320 | a full screen or a sheet |
| `easing` | `FastOutSlowIn` | everything unless a spring is justified |

The tokens are declared but almost nothing uses them. The app's real durations are written inline,
and they do not agree with the tokens: 150ms, 180ms, 200ms, 250ms and 320ms all appear, plus three
different spring configurations. The first motion task is to make the tokens the only source.

## 2. What exists today

| Where | What it does | Values in code | Verdict |
| --- | --- | --- | --- |
| `MainActivity.kt` tab switch | `Crossfade` between tabs | 200ms | Fine, matches `enterMs` |
| `MainActivity.kt` dock | slide + fade in and out | 250ms slide, 150ms fade | Two durations for one movement; use one |
| `MainActivity.kt` nav icon | scale 0.84 to 1.0 on select | spring, medium bouncy, medium-low stiffness | Slightly playful; acceptable, but the bounce is the only playful motion in the app, so it reads as accidental |
| `ui/UiExtensions.kt` focus effect | scale 0.94 to 1.06 and alpha 0.45 to 1.0 driven by scroll | continuous, in the draw phase | Right technique (no recomposition), wrong extremes (see below) |
| `ReaderScreen.kt:293`, `BilingualFeedComponent.kt:254` | card shadow with focus | 2dp to 10dp | Too large a range; collides with the next card |
| `SentenceItemView.kt:174` | card expand | `animateContentSize`, low-bounce spring, medium-low stiffness | Bouncy height animation while text reflows. Use a plain tween at `enterMs` |
| `SentenceItemView.kt:372` | translation reveal | 180ms fade + slide (quarter height) | Reasonable, but it runs on top of the height animation, so two motions fight |
| `SentenceItemView.kt:136` | save star pop | 150ms scale to 1.2 | Fine, and it pairs with a haptic |
| `DiscoverScreen.kt` | compact search pill | 180ms inset, fade + slide | Fine |
| `SavedScreen.kt:188` | deck card expansion | `animateDpAsState` 174dp to 380dp, medium-bouncy spring | Animated fixed heights; breaks with large fonts and with Arabic |

## 3. Rules

1. **Duration from the token.** `stateMs` for a colour or icon change, `enterMs` for an element
   appearing, `screenMs` for a whole surface. Nothing longer than 320ms.
2. **One motion per change.** If a height animates, its content does not also fade and slide. If a
   card scales, its shadow does not also grow by 8dp.
3. **Scroll-driven effects are allowed only when they do not touch the text's legibility.** Scale is
   acceptable. Alpha on text is not: it is a contrast change, and `ACCESSIBILITY.md` measures it.
4. **No springs on layout size.** Springs on size cause overshoot, which means text jumps twice.
   Springs are for small scale and position accents.
5. **Motion respects the system's reduced-motion preference.** Android exposes animator duration
   scale; when it is off, transitions become instant. Nothing in the app reads it today. Add a
   `LocalReducedMotion` that reads `Settings.Global.ANIMATOR_DURATION_SCALE` and short-circuits to
   zero duration.
6. **Nothing animates while the user is reading.** The reader's only motion is the paging step and the
   translation reveal.
7. **Loading states use progress, not decorative loops.** Skeletons in Explore are static by design;
   keep it that way, and do not add shimmer.

## 4. Paging in the reader

The reader's paging is a gesture contract, not decoration:

- One vertical drag moves exactly one card.
- The next card's top lands on the focus line.
- The gesture is not handed to `LazyColumn`'s own scroll, because that lets the finger drag content
  past a card boundary.

The focus line is `170.dp`, hardcoded in `ui/UiExtensions.kt:46`. That is a magic number that happens
to match one card's height. It has to become a measured value: the height of the focused card, or a
fraction of the viewport, so it survives a text-size change and an Arabic layout.

The paging work in flight on branch `reader-paging` implements the gesture contract. Whatever lands
must keep the focus line a computed value and must not reintroduce alpha dimming below the contrast
floor.

## 5. Performance rules for motion

- Animate with `graphicsLayer` (scale, alpha, translation) rather than recomposing layout where
  possible. `UiExtensions.centerFocusEffect` already does this correctly.
- Read animation state inside the layer block, not in composition.
- Never animate a `LazyColumn`'s item heights inside a scrolling list.
- Use `AnimatedVisibility` rather than animating `alpha` on a permanently composed subtree.
- Baseline Profiles are not configured in this project. Before adding any new motion, profile it on
  a release build with Macrobenchmark; a janky animation is worse than no animation.
