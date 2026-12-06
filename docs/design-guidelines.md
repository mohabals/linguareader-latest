# Lab design guidelines

Working document for the Lab build (`lab-apple`). It records what the code actually uses today, so a contributor or an agent can add a screen without inventing values. If you change a token, change this file in the same commit.

## 1. The design system

### Type scale, `LabType`

System sans only, no custom fonts. Four weights at most: Regular, SemiBold, Bold. Hierarchy comes from size and weight before color.

| token | size | line height | weight |
| --- | --- | --- | --- |
| largeTitle | 34sp | 41sp | Bold |
| title1 | 28sp | 34sp | Bold |
| title2 | 22sp | 28sp | Bold |
| title3 | 20sp | 25sp | SemiBold |
| headline | 17sp | 22sp | SemiBold |
| body | 17sp | 22sp | Regular |
| callout | 16sp | 21sp | Regular |
| subheadline | 15sp | 20sp | Regular |
| footnote | 13sp | 18sp | Regular |
| caption1 | 12sp | 16sp | Regular |
| caption2 | 11sp | 13sp | Regular |

### Spacing, `LabSpacing`

Strict 8pt grid: 4, 8, 12, 16, 20, 24, 32, 40 dp. No ad-hoc dp values. If a spacing is not on this list, it is a bug.

### Color roles, `LabColors`

| role | light | dark |
| --- | --- | --- |
| background | #F2F2F7 | #000000 |
| card | #FFFFFF | #1C1C1E |
| label | #3C3C43 | #EBEBF5 |
| secondaryLabel | label at 60% | label at 60% |
| tertiaryLabel | label at 30% | label at 30% |
| separator | #C6C6C8 | #38383A |
| fill | 12% #787880 | 36% #787880 |
| systemBlue | #007AFF | #0A84FF |
| systemGreen | #34C759 | #30D158 |
| systemRed | #FF3B30 | #FF453A |
| systemOrange | #FF9500 | #FF9F0A |

De-emphasis is opacity on the label color, not a separate gray. Color is for accent and status only, never decoration.

### Radii, `LabRadius` (target: 8, 12, 16, 20, 28)

Corners should come from this scale. Inline `RoundedCornerShape(...)` values in a screen are a bug and are being replaced.

### Elevation

Flat, iOS-style. Surfaces are separated by page background versus card contrast, not by borders. No outlines on cards. Separators appear only inside grouped lists. Shadows are reserved for surfaces that genuinely float, such as sheets.

### Motion, `LabSpring`

| use | damping ratio | stiffness |
| --- | --- | --- |
| content (list items, expand/collapse) | 0.80 | 400 |
| sheets | 0.85 | 300 |
| snappy micro-interactions (toggles, chips, star) | 0.90 | 500 |

No plain tweens for content motion. The collapsing large title is driven by scroll offset with a fixed 48dp top bar that always reserves its height, so nothing jumps when the title shrinks.

### Haptics, `LabHaptics`

Light tick (`TextHandleMove`) on selection changes, `LongPress` on commit actions. Nothing on scroll.

## 2. Contrast

WCAG 2.1: 4.5:1 for small text, 3:1 for large text (18pt, or 14pt bold) and UI components. Ratios below were computed from the tokens above.

| pair | light | dark |
| --- | --- | --- |
| label on background | 9.80 pass | 17.73 pass |
| label on card | 10.94 pass | 14.37 pass |
| secondaryLabel on card | 3.44 fail | 5.94 pass |
| secondaryLabel on background | 3.29 fail | pass |
| tertiaryLabel on card | 1.71 fail | 2.48 fail |
| systemBlue as text on card | 4.02 fail small | 4.66 pass |
| white on systemBlue fill | 4.02 fail small | 3.65 fail small |
| systemGreen as text on card | 2.22 fail | pass |
| systemOrange as text on card | 2.20 fail | 8.28 pass |
| systemRed as text on card | 3.55 fail | pass |

Corrections to apply:

- Light-mode `secondaryLabel`: raise to about 0.75 alpha, or a solid #6E6E73, so 13sp metadata reaches 4.5:1 on both the page background and cards.
- Filled primary button: use #0062CC in light and #0A5FD0 in dark with a white label, or keep #007AFF and set the label at 17sp SemiBold and treat it as large text.
- Accent colors (blue, green, orange, red) are for icons, status dots, large or semibold text and links. Never small body text.
- `tertiaryLabel` is decoration only: placeholders, disabled hints. Never information a person needs to act on.

## 3. Mobile UX checklist

Hold every screen to these. Verify in the built app, not in the diff.

1. **Tap targets.** Every tappable element gets at least a 48dp hit area, with 8dp between targets. Icons may look smaller; the hit area may not. Audit chips, the refresh control, card overflow menus, tab bar items and the reader word chips first. Use `minimumInteractiveComponentSize` so this is enforced by the framework rather than by hand.
2. **One main action per screen.** One filled or primary button. Everything else is outlined, text, or lives on the next screen.
3. **Response to every tap.** A pressed state plus a loading state. Nothing may look tappable without being tappable, and nothing tappable may fail silently.
4. **Navigation.** Five or fewer bottom destinations, standard gestures, and Back always goes back: from the reader to where the person was, and out of every sheet.
5. **State survives interruption.** Someone can leave mid-flow and return to the same place. For the reader that means the same article, the same card and the same scroll position after process death, not just after a normal back. Use `rememberSaveable` and `SavedStateHandle`.
6. **Bad connections and errors.** Keep already-loaded content on screen, queue what the person sends, show saved / syncing / offline, and write error text that says what happened and what to do next.
7. **Accessibility.** Text scales to 200% without clipping, so no fixed-height containers around text. Contrast at least 4.5:1 in both modes. Every control has a screen-reader label; word chips are readable by TalkBack. `contentDescription` on icon-only controls, and never let an icon be the only cue.
8. **Speed.** Cold start under 5 seconds on a mid-range phone, and the first feed content visible fast. Report a measured cold start (`adb shell am start -W` after a force-stop), never an estimate.
9. **Show value before asking.** Do not gate first use behind sign-in where it can be avoided. The lab opens straight into Explore with a small "Demo mode" indicator; account controls live in Settings.

### Where the lab stands (audit, lab-apple at the time of writing)

Open: tap targets (no `minimumInteractiveComponentSize` anywhere yet), fixed heights on text containers (reader 15, home 5, feed 4, explore 2), reader state restoration (no `SavedStateHandle`), reader loading and error states, light-mode contrast fixes above, and the radius tokens.

Done: token-based type, spacing, color and springs; flat surfaces with no card borders; honest lab labeling in Settings; no Firebase in the lab build.

## 4. Adding a screen

1. Build it from tokens: `LabType` for text, `LabSpacing` for every gap, `LabColors` for every color, `LabRadius` for every corner, `LabSpring` for motion. A raw `dp` or `Color(0x...)` in a screen is a review failure.
2. Use `LabScaffold` for the collapsing large title, and `LabTabBar` for the bottom bar. Do not build a second variant of either.
3. One primary action. Everything else secondary.
4. Wrap every tappable in a 48dp minimum target and give icon-only controls a `contentDescription`.
5. Persist anything a person would be annoyed to lose with `rememberSaveable` or `SavedStateHandle`.
6. Before sending it for review, check: 200% font scale, both themes, the contrast table above, TalkBack reading order, and Back out of every sheet.
