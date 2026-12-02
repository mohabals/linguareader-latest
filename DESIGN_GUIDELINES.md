# Design Guidelines — Bilingual Reader

Modern Minimalist design system (user-approved 2026-12-02). Premium
iOS-inspired, selective Liquid Glass, Arabic RTL + Russian/English LTR.
Keep the current layout: old bottom nav, full-screen reading (PR #32), old
word-chip reading card.

The single source of truth for values is
`app/src/main/java/com/example/ui/theme/DsTokens.kt` (`DsColors`, `DsGlass`,
`DsType`, `DsSpacing`, `DsShapes`, `DsSizes`, `DsStates`). Do not hard-code
a color, size, radius or spacing in a screen — use the token. DS PR 1 defines
the tokens; DS PR 2–5 apply them screen by screen.

## 1. Colors

Light theme (primary):

| Role | Hex | Token |
|---|---|---|
| Background | `#FFFFFF` | `DsColors.LightBackground` |
| Surface | `#F5F5F7` | `DsColors.LightSurface` |
| Elevated surface (cards) | `#FFFFFF` | `DsColors.LightSurfaceElevated` |
| Primary (text) | `#171717` | `DsColors.LightPrimary` |
| Secondary (secondary text) | `#77777F` | `DsColors.LightSecondary` |
| Accent | `#3478F6` | `DsColors.LightAccent` |
| On accent | `#FFFFFF` | `DsColors.LightOnAccent` |
| Border | `#E8E8ED` | `DsColors.LightBorder` |
| Success | `#30A46C` | `DsColors.LightSuccess` |
| Error | `#E5484D` | `DsColors.LightError` |

Dark theme (matching, same roles, inverted luminance):

| Role | Hex | Token |
|---|---|---|
| Background | `#000000` | `DsColors.DarkBackground` |
| Surface | `#1C1C1E` | `DsColors.DarkSurface` |
| Elevated surface (cards) | `#2C2C2E` | `DsColors.DarkSurfaceElevated` |
| Primary (text) | `#FFFFFF` | `DsColors.DarkPrimary` |
| Secondary (secondary text) | `#98989D` | `DsColors.DarkSecondary` |
| Accent | `#5B9DFF` | `DsColors.DarkAccent` |
| On accent | `#FFFFFF` | `DsColors.DarkOnAccent` |
| Border | `#38383A` | `DsColors.DarkBorder` |
| Success | `#32D583` | `DsColors.DarkSuccess` |
| Error | `#FF453A` | `DsColors.DarkError` |

Rules:

- Opaque surfaces only. No alpha below 1.0 on any surface, except the two
  sanctioned translucent cases below.
- The modal scrim is black at 32% (`DsColors.Scrim`). It is the only
  translucent full-screen element.
- Selective Liquid Glass (`DsGlass`): translucent ONLY for the bottom nav,
  floating controls, reading tools and some overlays. Never for a whole
  screen or a whole app surface. Always paired with a 1dp border, and only
  where text stays readable. Light glass is white at 72%, dark glass is
  black at 60%. DS PR 5 applies glass to the bottom nav and verifies
  readability; do not spread it further without a readability check.

## 2. Typography

- Font: system font (`DsType.FontFamily` = `FontFamily.Default`). It supports
  Arabic + Cyrillic. Noto Sans is the approved bundled alternative if a font
  is ever bundled — license-checked first (see §8).
- Headings Semibold/Bold, body Regular, captions 1–2 steps smaller than body.
- Fixed scale only — pick the nearest step, never an ad-hoc size:

| Style | Size / line height | Weight |
|---|---|---|
| Display | 34 / 40 | Bold |
| Title1 | 28 / 34 | Bold |
| Title2 | 22 / 28 | Semibold |
| Title3 | 20 / 26 | Semibold |
| Headline | 17 / 22 | Semibold |
| Body | 17 / 24 | Regular |
| BodySmall | 16 / 22 | Regular |
| Subheadline | 15 / 20 | Regular |
| Footnote | 13 / 18 | Regular |
| Caption | 12 / 16 | Regular |
| CaptionSmall | 11 / 14 | Regular |
| Reading (reading card) | 20 / 30 | Regular |

- Minimum text size anywhere: 11sp (`DsType.TextFloor`).
- Arabic RTL + Russian/English LTR: rely on Compose RTL support
  (start/end padding, `LayoutDirection`); never hard-code left/right for
  directional layout. Verify Arabic RTL and Russian LTR on the Reading
  screen in DS PR 3.

## 3. Spacing — 4pt grid

4 small, 8 normal, 16 component, 24 section, 32 large. No 12dp step.

| Token | Value | Use |
|---|---|---|
| `DsSpacing.XSmall` | 4dp | tight gaps, chip padding |
| `DsSpacing.Small` | 8dp | normal gaps |
| `DsSpacing.Medium` | 16dp | component padding |
| `DsSpacing.Large` | 24dp | section spacing |
| `DsSpacing.XLarge` | 32dp | large section spacing |

## 4. Shapes

- Card radius 16–20dp (`DsShapes.Card` = 20dp, `DsShapes.CardSmall` = 16dp).
- Button radius 12–16dp (`DsShapes.Button` = 14dp, `DsShapes.ButtonSmall` = 12dp).
- Input radius 12dp (`DsShapes.Input`).
- Bottom sheet radius 28dp (`DsShapes.Sheet`).
- Borders: very light 1dp (`DsShapes.BorderWidth`), using the Border color.
- No strong shadows. Depth comes from surface color + the 1dp border, plus
  ONE shared subtle elevation (DS PR 7, see below) — never a heavy shadow.
  - Subtle elevation (`DsElevation`): a single soft shadow in black at 14%
    (`DsElevation.SubtleShadow`), blur 16dp, offset 4dp down
    (`DsElevation.Blur` / `DsElevation.OffsetY`). Drawn with
    `Modifier.dsShadow(<the card's corner radius>)` — a drawBehind helper
    that paints a rounded rect with a framework shadow layer
    (`setShadowLayer`). NEVER use `Modifier.shadow`: it does not render on
    this device. Applied ONLY to the stat cards, the category card (+ its
    expanded drawer), the word-chip reading card, the Settings grouped cards,
    and the primary accent buttons. Borders stay 1dp on all of them. The
    shadow needs at least 12dp of room around the card (padding / item
    spacing >= 16dp), or the glow is cut off — see the spacing rule below.
    Never set a Card/Button `elevation` as well, or the shadow doubles. Do
    NOT add a shadow to the bottom nav, the word popup sheet, dialogs, the
    Discover search field, skeleton placeholders, or any other surface. The
    old nav, full-screen reading and word-chip card layout are unchanged.
  - Room for the glow: gaps directly around a shadowed card/button are
    16dp (`DsSpacing.Medium`) — the stat-cards Row and the buttons Row use
    16dp vertical padding, the Spacer below the buttons is 16dp, the
    category/spotlight grids use 16dp vertical spacing, the Settings cards
    are spaced 16dp apart, and the reading feed LazyColumn uses 16dp item
    spacing with 16dp top content padding.

## 5. Components

- Fixed shape + three states: Normal / Pressed / Disabled.
  - Disabled content alpha: `DsStates.DisabledAlpha` (0.38).
  - Pressed: scale `DsStates.PressedScale` (0.98) and/or alpha
    `DsStates.PressedAlpha` (0.9). Light micro-interactions only.
- Touch targets >= 48dp (`DsSizes.MinTouchTarget`).
- Icons: 20dp small / 24dp default (`DsSizes.IconSmall` / `DsSizes.IconMedium`).
- Empty states: icon-based (existing `EmptyState` style), one line of text +
  one action button. Simple vector illustrations only if the license allows
  bundling (see §8); otherwise keep icon-based empty states.
- Skeleton loading: static placeholder shapes in the Surface color (no
  shimmer, no animation) while content loads.
- Bottom sheets: consistent shape (`DsShapes.Sheet`), drag handle, scrim
  (`DsColors.Scrim`), dismiss via scrim tap / swipe / back.
- Soft transitions only (Compose built-in: 100–250ms fade / slide /
  crossfade). No heavy motion, no slowdown.
- Haptics only where meaningful (e.g. a confirmed save), never on every tap.

## 6. Motion

Light animations only. Compose built-in animations are enough. Do NOT add
Lottie or Rive unless clearly needed AND license-checked (see §8). Durations
100–250ms. No infinite animations, no blur.

## 7. Iconography — Lucide

- ONE icon library: **Lucide** (license ISC). Adopted in DS PR 6.
- Only the icons the app actually uses are bundled, as Android Vector
  Drawables in `app/src/main/res/drawable/lucide_*.xml` (converted from the
  Lucide 24×24 stroke SVGs; stroke-width 2, round caps/joins). Do not add
  icons that are not used.
- The Compose `lucide-compose` package (`io.github.thelacspace:lucide-compose`)
  was NOT used: it requires Kotlin 2.3.21 and JetBrains Compose 1.10.3,
  while this project uses Kotlin 2.2.10 and AndroidX Compose BOM 2024.09.00
  (Compose 1.7.x). Adopting it would drag in a major Compose upgrade.
- The full Lucide license text (ISC, plus the Feather MIT notice for the
  icons Lucide derives from Feather) lives at `docs/LUCIDE_LICENSE.txt`.
  A `.txt` license file must NOT go in `res/drawable/` — aapt rejects
  non-drawable files there.
- Icon sizes stay as tokens (20/24dp); the bottom nav keeps its 24dp icons
  in 52dp pockets, and the selected/unselected nav states use the SAME
  Lucide icon (Lucide is outline-style only; selection is shown by
  lift/scale/dot/accent colour, not by a filled variant).
- One exception: the Warning icon in SettingsScreen is still a Material
  icon — no Lucide equivalent exists (`triangle-alert` / `alert-triangle` /
  `circle-alert` / `octagon-alert` are all absent from Lucide main), and a
  plain `triangle` would lose the exclamation. Do not force a bad match.

## 8. Assets & licensing — do not bundle without checking

- Do NOT bundle any asset (font, icon, illustration, animation) without
  checking its license first and noting the license + source in this file.
- Apple HIG is a VISUAL REFERENCE ONLY. No copied Apple assets, no Apple
  artwork, no Apple fonts.
- Empty-state illustrations: simple vector art only if the source license
  allows bundling (check unDraw / Storyset terms at the time of use); if
  not, keep icon-based empty states.
- Fonts: system font is used today. If Noto Sans (or any font) is bundled
  later, verify its license (OFL) and note it here.
- Animations: no Lottie/Rive assets unless license-checked and noted here.

## 9. Visual references

Look at these while designing (references only — no copied assets):
Mobbin, Dribbble, Behance, Pinterest, Figma Community, Apple HIG,
Material 3 guidelines.

## 10. Platform

Android / Jetpack Compose, Material 3 compatible. Keep the old bottom nav
layout and the old word-chip reading card. Full-screen reading as in PR #32.
Back never cancels loading (translation/import keeps running in the
background). No billing / accounts work, no keystore in the repo.

## 11. Rollout

- DS PR 1 — centralized tokens (`DsTokens.kt`) + this file. No UI change.
- DS PR 2 — apply tokens to Home / Discover.
- DS PR 3 — Reading screen (keep PR #32 full-screen layout + old word-chip
  card, 48dp targets, Arabic RTL + Russian LTR correct).
- DS PR 4 — Profile / Settings.
- DS PR 5 — bottom nav / sheets / empty states / skeleton + selective glass
  on the bottom nav only if text stays readable.
- DS PR 6 — Lucide icons (vector drawables, ISC) on Home / Discover /
  Settings / bottom nav, same sizes, same nav layout.
- DS PR 7 — subtle depth: one shared elevation (black 14%, blur 16dp, dy 4dp) on the stat
  cards, category card, word-chip card, Settings cards and primary accent
  buttons only; drawn with `Modifier.dsShadow(cornerRadius)` (drawBehind +
  framework setShadowLayer) because `Modifier.shadow` does not render on
  this device; gaps around shadowed cards are 16dp so the glow shows;
  1dp borders kept; no layout changes. Screenshots
  `ds-depth-home.png` / `ds-depth-settings.png` on ci-artifacts.
- Each PR: branched fresh from main, CI green (build + emulator) before
  merge, CI-route screenshot `ds-<screen>.png` on ci-artifacts.
