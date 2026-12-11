# Glassy design system (extracted from the June 2026 build)

Source: `mohabals/linguareader` at `8b39fc1` (19 June 2026, "feat: add guest login and support for glassy theme").
Extracted by reading these files: `MainActivity.kt` (432 lines), `ui/DiscoverScreen.kt` (1071), `ui/LibraryScreen.kt` (1031), `ui/ReaderScreen.kt` (464), `ui/SentenceItemView.kt` (396), `ui/theme/GlassyTheme.kt` (408), `ui/theme/Color.kt` (22), `ui/UiExtensions.kt` (61).

This is the reference every screen is built from. Where the current app has drifted, this file wins.

## 1. Palette

Light naturals (`Color.kt`):

| Token | Value | Use |
| --- | --- | --- |
| NaturalBg | `#FCFAF7` | app background |
| NaturalCard | `#F1EDE8` | card fill |
| NaturalBorder | `#E6E1D9` | hairlines |
| NaturalDivider | `#D1C9BC` | dividers |
| NaturalTextPrimary | `#1C1B1F` | body text |
| NaturalTextSecondary | `#7A756D` | secondary text |
| NaturalAccent | `#655D4D` | accent, selected states |
| NaturalOnAccent | `#FCFAF7` | text on accent |

Dark base and glass tokens (`GlassyTheme.kt`):

| Token | Value |
| --- | --- |
| dark base | `#0E0E11` |
| light base | `#F0EFF5` |
| light glass fill | `#B2FFFFFF` (translucent white) |
| light glass clear | `#3DFFFFFF` |
| dark glass fill | `#8D1A1A1E` |
| dark glass clear | `#261A1A1E` |
| light specular highlight | `#E6FFFFFF` |
| light specular shadow | `#1F000000` |
| dark specular highlight | `#66FFFFFF` |
| dark specular shadow | `#40000000` |
| blue tint | `#0A84FF` (glass `#330A84FF`) |
| emerald tint | `#34C759` (glass `#3334C759`) |
| warm gold tint | `#FF9F0A` (glass `#33FF9F0A`) |
| rose tint | `#FF375F` (glass `#33FF375F`) |

The ambient background is three slowly drifting radial colour blobs (indigo, teal, rose) at 15-20% alpha over the base. Dark uses `#333A3075`, `#331F4F54`, `#295C1C30`; light uses `#2B7A75C7`, `#247BC6C1`, `#21E06A83`.

## 2. Depth

Depth is a physical property, not a border:

- `GlassSurface(shape = RoundedCornerShape(16.dp), depth = 1.dp)` maps depth to shadow elevation `(depth * 3).coerceAtMost(48.dp)`, plus a 1dp specular border drawn as a gradient: light `#E6FFFFFF` → transparent → `#33000000`, dark `#33FFFFFF` → tint 10% → `#1A000000`.
- Ambient shadow `#3B000000`, spot shadow `#2D000000` in light; black in dark.
- Deck and sheet cards sit at `tonalElevation = 6.dp`.
- Buttons are 52dp capsules: shadow 6dp when enabled, gradient specular border, 24dp horizontal padding, 8dp icon-to-label gap.

Rule for new work: a raised surface is a filled tone plus a soft shadow. No 1dp outline on reader or feed cards.

## 3. Radii

| Radius | Where |
| --- | --- |
| 6dp | tiny toggles inside the deck |
| 8dp | small badges and source chips |
| 10dp | small inset pills |
| 12dp | segmented controls, small images |
| 16dp | feed chips, inner tiles, feed images, glass surface default |
| 20dp | feed card image, reader card |
| 22dp | dock tiles |
| 24dp | search field, hero image, cards (general) |
| 28dp | deck cards and sheets |

## 4. Spacing

Base step 4dp. Used values: 4, 8, 10, 12, 16, 20, 24, 28.
Screen padding is 16dp horizontally (Discover) to 20dp (sheets). Reader card inner padding is 24dp, with 12dp vertical and 16dp horizontal between cards.

## 5. Type

| Role | Size / line height |
| --- | --- |
| reader card title | 20sp / 28sp |
| reader card body | 15sp / 20sp |
| reader translation | 16sp / 24sp |
| section eyebrow | 11sp, letterSpacing 1.2sp, primary at 70% |
| badge label | 9sp |
| ghosted numeral | 76sp, white at 11% |

The oversized ghosted numeral is the deck signature: 76sp, `Color.White.copy(alpha = 0.11f)`, sitting behind the card content, with the card's own white overlays at 6-25% alpha for the tiles, chips and dividers on top of it.

## 6. Focus effect

`Modifier.centerFocusEffect(itemIndex, listState)` in `UiExtensions.kt`:

- items above the viewport: scale 0.94, alpha 0.45
- the top visible item: `progress = 1 - offset/size`; alpha `0.45 + 0.55 * progress`, scale `0.94 + 0.12 * progress`
- so the resting neighbour reads at 0.94/0.45 and the focused card reaches 1.06/1.0.

Note the divergence: the copy that was deleted from this repo on 3 Dec (`46d9bed^`) used 1.0 / 0.97 scale and 1.0 / 0.7 alpha. The June build uses 0.94 / 1.06 and 0.45 / 1.0. The June numbers are the reference here.

## 7. Dock

- One 52dp tile per destination, `RoundedCornerShape(22.dp)`.
- 1dp border, white at 65% when selected and 35% when not.
- Background blurred with `RenderEffect.createBlurEffect(15f, 15f, CLAMP)` on Android 12+ (`graphicsLayer { renderEffect = ... }`).
- Icons 24dp, filled when selected and outlined otherwise.
- Selected state also raises the item: lift `-10dp`, icon scale 1.18, spring `DampingRatioMediumBouncy` / `StiffnessMediumLow`, plus a 5dp dot below (`#00FFCC` in dark, primary in light).
- The dock floats over the content with `navigationBarsPadding()` and no opaque bar behind it.

## 8. Controls

- Search field: 24dp radius, height driven by content, focused fill `surfaceVariant` at 30% and unfocused at 15%, no visible outline.
- Chips: 16dp radius, fill `surfaceVariant` at 12% when unselected, primary fill when selected, 0.5dp outline at `outlineVariant` 50% (unselected) or transparent (selected).
- Small source badge on cards: 8dp radius, 9sp label, primary container at 25% with a 0.5dp primary 20% border.
- Reader action row: 44dp touch targets, 20-22dp glyphs, secondary text at 70% alpha.

## 9. What changes in this app on purpose

Approved deltas from the June reference, so later screens do not "restore" these by accident:

- Reader and feed cards drop the 1dp outline. Depth comes from a filled surface tone plus a soft shadow, and the focused card is the one raised above the others.
- Nothing is pinned above the Explore feed at rest. The search field and the "For you" heading scroll away with the content, and a compact search pill appears only once they are gone.
