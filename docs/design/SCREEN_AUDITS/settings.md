# Screen audit: Settings

Audited against `main` at `7337cce`. File: `ui/SettingsScreen.kt` (1180 lines).

## 1. What the screen is for

Everything the user can change: account, backup, reading text size, translation and languages, the
Explore feed, theme, audio, setup, and destructive actions. Reached from the fifth bottom
destination.

This is the best-built screen in the app: a single uniform list, grouped sections, a danger zone at
the bottom, and bottom-sheet confirmations. It should be the reference for the rest of the app.

## 2. What is in the code

- Sections in order (`SettingsSectionHeader` calls): `Account`, `Backup & restore`, `Reading`,
  `Translation & language`, `Explore feed`, `Appearance`, `Audio`, `Setup`, `Danger zone`,
  `Developer` (debug builds only), then a build version line.
- Rows: `SettingsRow` (`:136`), `SettingsSwitchRow` (`:191`), `SettingsSliderRow` (`:212`). Minimum
  heights 56/72/88dp by line count, 22dp icon, 16dp gap, 16dp horizontal padding.
- Text size preview: a `Surface` with a Spanish sentence at `17 * fontSizeScale` and, when the setting
  is on, its English translation at `13 * fontSizeScale` (`:535`, `:544`).
- Theme: three raw `FilterChip`s, `System` / `Light` / `Dark` (`:682-700`).
- Danger zone: a custom `Text` header in `error` colour (`:748`), then Log out, Delete account,
  Revert to classic defaults, the last two in error colour.
- Version line at the bottom, `Version <sha> (build <n>)` (`:806`).

## 3. Findings

### Usability

1. **`Re-enact Premium Onboarding Setup`** (`:730`) is the most obscure label in the app. It resets
   onboarding and shows a toast reading "Redirecting to premium setup wizard...". Rename it
   `Redo language and interests setup`, and drop the word "premium".
2. **`Revert to Classic Defaults`** (`:775`) does not say what it reverts. Its supporting text says
   it erases groups, bookmarks and saved cards and restores the starter library, which is a data
   loss behind a friendly name. Rename it `Reset app and erase saved data`.
3. **Toasts confirm actions that deserve inline state.** `Logged out successfully.` and the redirect
   message are platform toasts (`:739`, `:761`), which are easy to miss and are not announced
   reliably.
4. **The text-size preview only shows Latin text.** A learner who reads Arabic cannot judge the size
   they are choosing, and the preview does not reflect the reader's real card layout.
5. **A debug-only `Design system` row sits inside a user-facing list** (`:786`). It is gated on
   `BuildConfig.DEBUG`, so it is correct in release builds, but it means the Settings list has a
   different shape in debug, which is exactly the build a tester uses.
6. **The theme control is a row of three chips with a check icon.** Material's guidance for a
   three-way choice of this kind is a segmented button; chips read as filters. The pattern is not
   wrong, but it is the only place in the app where a filter control sets a preference.

### Visual

7. **Supporting text has no colour set** in `SettingsRow` (`:176`): it inherits `onSurface`, the same
   colour as the title. Title and description therefore read at the same weight, and the row loses
   its hierarchy. Every other list in the app uses `onSurfaceVariant` for supporting text.
8. **Section headers are primary-coloured `titleSmall`** (`:122`), while Explore uses a bold
   `titleLarge` and Words uses an all-caps eyebrow. Three header styles for the same job.
9. **The danger zone header is a one-off `Text`** duplicating the section header's padding and style,
   with only the colour changed (`:748`). It should be `SettingsSectionHeader(text, color = error)`.
10. **Icons at 22dp** here versus 40dp in `AppListRow`, so the two row components do not match.
11. **The version line sits 24dp below the last row with no divider**, which is fine, but it is the
    only place in the app that uses `bodySmall` for identity information.

### Accessibility

12. **Switch rows are not a single toggleable node.** The `Switch` and the row's text are separate
    semantics nodes, so TalkBack announces a switch with no name and a text row with no state
    (`:191`). Use `Modifier.toggleable(role = Role.Switch)` on the row.
13. **Slider rows**: the slider has no `contentDescription` and no `stateDescription`, so a screen
    reader user hears "slider, 50 percent" with no indication of which setting it belongs to
    (`:212`).
14. **The theme chips have no group semantics**, so the current selection is announced per chip but
    the set is not announced as a choice.
15. **`Danger zone` in error colour at `titleSmall`** is 12sp, which is below the 12sp body minimum
    the app otherwise holds, and it is the only cue that the next three rows are destructive.
16. Contrast in this screen is otherwise fine: `onSurface` and `onSurfaceVariant` on `surface` are
    17.5:1 and 7.4:1 in light, 14.7:1 and 8.3:1 in dark.

### Performance

17. **1180 lines in one file**, all composed in a single scroll. There is no `LazyColumn`, so every
    row is composed and measured on entry. For this number of rows it is acceptable today and it will
    not be once the list grows.
18. **`supportingLines` state per row** (`:158`) triggers a re-measure on first layout. Minor.

### Localization

19. Every label, supporting line and section header is a hardcoded English string, including the
    three theme names and the danger zone copy. This is the screen a translated build is judged by,
    because it is a list of words.
20. `"%.2fx".format(speechPitch)` (`:713`) uses the default locale, which in Arabic produces Eastern
    Arabic digits and a different separator, and in some locales a comma decimal separator. Use a
    locale-aware formatter, or a percentage label.
21. The 56/72/88dp minimum heights assume English line counts; German or Russian supporting text will
    need more lines, which the 88dp cap does not accommodate beyond three.

## 4. Score

| Category | Weight | Score | Evidence |
| --- | --- | --- | --- |
| Visual hierarchy | 15% | 8/10 | Uniform rows, clear sections, danger zone last; supporting text not de-emphasised |
| Typography and readability | 10% | 7/10 | `bodyLarge` titles, `bodyMedium` supporting; header styles inconsistent with the rest of the app |
| Spacing and alignment | 10% | 7/10 | Consistent 16dp row padding, 56/72/88dp heights; section header padding duplicated in the danger zone |
| Navigation and usability | 15% | 8/10 | Predictable order, sheets for confirmation, clear labels except two |
| Interaction and animation | 10% | 7/10 | Switch and slider feedback are Material defaults; toasts for confirmations |
| Accessibility | 10% | 6/10 | Switch and slider labelling gaps, no group semantics, 12sp danger header |
| Consistency | 10% | 7/10 | Best-consistent screen; raw `FilterChip`, custom danger header, `AppListRow` unused |
| Performance | 10% | 8/10 | One scroll of plain rows; acceptable today, not lazy |
| Arabic and Russian | 10% | 2/10 | No resources, no font coverage, locale-unaware number formatting |
| **Weighted total** | | **68.0/100** | Not approved (below 85) |

## 5. Shortest path to a passing score

1. De-emphasise supporting text with `onSurfaceVariant` (one line, improves every row).
2. Make switch and slider rows single accessible nodes with names and state descriptions.
3. Replace the two cryptic labels and remove the toasts in favour of inline confirmation.
4. Use one section header component across the app, with an optional error colour.
5. Make the text-size preview show the user's own languages, including an Arabic line when the
   native language is Arabic.
6. Extract strings and format numbers with the user's locale.
