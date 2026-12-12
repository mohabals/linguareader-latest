# Accessibility

Accessibility here is treated as a hard requirement, not a category that can be traded against
looks. The rubric in `UI_UX_EVALUATION_RUBRIC.md` blocks approval outright on a critical
accessibility failure, and the reader currently has two.

## 1. Contrast, measured

Computed with the WCAG 2.2 relative luminance formula from the values in `ui/theme/Tokens.kt`.

| Pair | Ratio | Requirement | Result |
| --- | --- | --- | --- |
| Light onSurface on surface | 17.5:1 | 4.5:1 | pass |
| Light onSurfaceVariant on surface | 7.4:1 | 4.5:1 | pass |
| Light primary on surface | 6.3:1 | 4.5:1 | pass |
| Light outline on surface (borders, secondary text) | 4.4:1 | 4.5:1 text / 3:1 UI | pass as UI, fail as small text |
| Light tertiary amber on surface | 2.2:1 | 4.5:1 / 3:1 | **fail** |
| Dark onSurface on surface | 14.7:1 | 4.5:1 | pass |
| Dark onSurfaceVariant on surface | 8.3:1 | 4.5:1 | pass |
| Dark primary on surface | 9.7:1 | 4.5:1 | pass |
| Neighbour card text at 45% alpha, light | **2.1:1** | 4.5:1 | **fail** |
| Neighbour card body at 45% alpha, dark | **3.9:1** | 4.5:1 | **fail** |
| Neighbour card secondary text at 45% alpha, dark | **2.7:1** | 4.5:1 | **fail** |

The focus effect (`ui/UiExtensions.kt:116`, `centerFocusEffect`) sets `alpha = 0.45f + focus * 0.55f`
on every card, so every card that is not on the focus line renders its text at 45% opacity. On a
phone, at rest, that is usually two of the three visible cards. This is the app's core reading
surface and it is below the contrast floor by a wide margin.

This is a **critical accessibility failure** under the rubric. It also has a plain usability cost: a
reader who glances up to re-read the previous sentence cannot read it.

**Required fix:** drop alpha from text entirely. Use scale plus a surface tone change to express
focus, keep the focused card's text at full opacity, and keep neighbours at no less than 80% (which
still measures about 4.9:1 in light, 6.4:1 in dark for onSurface). If a dim is wanted for the card
that just left, dim its background, not its glyphs.

## 2. Touch targets

Requirement: 48x48dp minimum interactive area.

| Element | Measured | Status |
| --- | --- | --- |
| Reader card action icons (`SentenceItemView`) | 48dp buttons | pass |
| Star and expand chevron | 48dp | pass |
| Bottom navigation items | Material default (>=48dp) | pass |
| Reader FABs | 64dp and 52dp | pass in size, fail in placement (they cover text) |
| **Explore card actions (`ForYouFeed.kt:866`)** | 18dp icon, 8dp vertical padding, about **34dp tall** | **fail** |
| **Explore compact search pill (`DiscoverScreen.kt:650`)** | 44dp tall | **fail** |
| Settings rows | 56/72/88dp | pass |
| Empty state button | `heightIn(min = 48.dp)` | pass |
| Word pills in a sentence card | text height plus 4dp padding, about 26dp | **fail** |

The two Explore failures are the ones a reader hits first, because the Like, Download and Save
actions are on every card.

## 3. Screen reader and semantics

Measured in `app/src/main/java`:

- 117 `Icon(` calls, 62 with `contentDescription = null`. Most of those are decorative and correct,
  but the pattern is applied without a rule, so it needs a rule now: an icon that is the only content
  of a control needs a description, an icon next to a text label needs `null`.
- 2 uses of `Modifier.semantics` in the whole app, both on chips in Explore (`ForYouFeed.kt:519`,
  `:534`), where `contentDescription` **replaces** the chip's own label with "Topic $topic" and
  "Saved filter". Overriding a label that already reads correctly makes it worse, not better.
- 0 `heading()` usages, so TalkBack cannot navigate the app by heading. Every screen's title should
  be a heading.
- 0 `liveRegion` usages, so the background-translation banner and the search status are silent to a
  screen reader.
- 0 accessibility tests. `app/src/test/java/com/example/` has 8 test classes and none asserts a
  semantics node.

### The word pills

`SentenceItemView` turns every word of the original sentence into its own clickable `Box` with
`role = Role.Button`. A 20-word sentence becomes 20 focusable buttons. Consequences:

- Swiping through a sentence in TalkBack takes 20 swipes, and each announces a single word with no
  sentence context.
- The sentence cannot be read as a unit by a screen reader, copied as text, or selected.
- It also multiplies composables per card by the word count, which is a performance cost on the
  reading list.

**Required:** the card is one semantics node that reads the sentence (with its translation when
expanded), plus a custom accessibility action for word lookup. Sighted users keep a fast path to the
word sheet; screen reader users get a sentence that reads like a sentence.

### Controls that carry state

- `SettingsSwitchRow` renders a `Switch` beside a text row. TalkBack announces the switch and the
  label separately, and the label is not the switch's label. Use a single toggleable row
  (`Modifier.toggleable(role = Role.Switch)`) so one node announces "Load article images, off,
  switch".
- The disabled "Download" action in the Explore card signals unavailability only by 38% alpha. Add a
  state description or a spoken reason.

## 4. Dynamic type

The app has its own text-size setting (`fontSizeScale`, 0.8 to 1.6) **and** inherits the system font
scale. Both multiply, and there are zero reads of the system `fontScale` anywhere in the code. The
practical result at large sizes:

- Fixed heights clip: the Words deck card (`174.dp` collapsed, `380.dp` expanded,
  `SavedScreen.kt:188`), the 180dp feed image, the 54dp search thumbnail, `maxLines` caps of 3 and 4
  on titles and excerpts.
- Inline `sp` values inside `SentenceItemView` scale twice (system scale times the app scale).
- Nothing is tested at 200% font size. There is no screenshot test at a large font scale.

**Rules:** no fixed heights around text; `maxLines` only where an ellipsis is acceptable and the full
text is reachable elsewhere; the app's own text size setting multiplies the type scale centrally
instead of being applied per call site; one screenshot test per audited screen at 200% font scale.

## 5. Motion and vestibular safety

No reduced-motion handling exists. The reader's focus effect, the bouncy card expansion and the
medium-bouncy deck expansion all animate continuously or with overshoot. Read the system animator
duration scale and reduce to zero when animations are disabled.

## 6. Colour independence

- Star and bookmark states change both icon shape and tint. Good.
- Error state changes text colour and, in some places, nothing else. Error needs an icon or a
  different container, not colour alone.
- The amber accent is below 3:1 on the light surface, so it can never be the only signal.

## 7. Arabic and Russian

Covered in `LOCALIZATION.md`. The accessibility-relevant part: TalkBack reads mixed-direction text in
the order the text engine gives it, so per-word bidi and per-block `LocalLayoutDirection` overrides
need testing with a screen reader in Arabic, not only visually.

## 8. Checklist for every pull request that touches UI

1. Contrast measured for every text colour and meaningful icon in both themes.
2. Every interactive area at least 48dp.
3. Every control reachable and understandable with TalkBack, in reading order.
4. Screen title exposed as a heading.
5. Async status and errors announced (live region or an explicit announcement).
6. No information carried by colour alone.
7. Rendered at 100% and 200% font scale, in light and dark.
8. Rendered with Arabic content in an RTL layout, and Russian content in LTR.
9. Reduced motion honoured.
10. A screenshot of the rendered result attached to the change.
