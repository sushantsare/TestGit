# OMR: design spec

Style: Material 3 Expressive · Category: study/content · Dials: expression 5 · motion 4 · density 5 (Balanced) · CardContrast: 5
Seed: deep teal, HCT hue 188 · Font: Google Sans Flex (OFL) · Icons: Material Symbols Rounded · App icon: option 4 "Pencil and bubble"
Mood: calm, exact, quick. All values live in `app/src/main/java/com/sushant/omr/ui/theme/`.

**Card contrast level 5:** in light mode cards stay white and the page is darkened instead (#EAEFED); dark #262B2A on #0F1414; pure black #222222 on #000000.

## Screens and the one thing that stands out
| Screen | Standout | Main components (catalog numbers) |
|---|---|---|
| Home, new test | Start test button | G4 cards as tiles, G2 button L, G4 bottom sheet, G2.3 connected group (quick numbers) |
| Home, paused test | Paused card with the time left | G4 filled card, G2 button |
| Answer sheet, rows | **A–E letter keys** | bubble rows (custom), G2 icon buttons, key buttons (rounded square, squarer while pressed) |
| Answer sheet, one question | Five stacked answers | G4 selectable cards, floating toolbar |
| Paused | Cookie9 shape with the time left | G1 shape, G2 button L |
| Finished sheet | Lock banner | G4 card, G2 button L |
| Settings / About / Diagnostics | none, plain | grouped list, G2.3 connected group, switch |
| Guide | Next button that changes shape | Pentagon, Cookie6, Cookie7, Sunny, Circle with tick |

## Bubble
Ring 36 dp (outline, 1.5 dp) → filled 40 dp rounded square, 14 dp corners, primary. Fast spatial spring; colour never overshoots. Touch area 48 dp high.

## Fit sums (360 dp phone, worst case)
- Bubble row, 5 options: 360 − 16 margins − 8 inset − 12 − 36 number − 48 flag = 240 → 48 dp each. 6 options: 40 dp each (floor 38). 320 dp phone: 40 dp each.
- Bubble and row text is capped at 1.3×, letter keys at 1.6×, clock and big numbers at 1.15× (fixed-size controls).
- Letter keys, 5: (360 − 24 − 4×6) ÷ 5 = 62 dp. 6: 51 dp.
- Theme group: (360 − 64 − 4) ÷ 3 = 97 dp, minus 16 padding = 81 dp; "System" at 2.0× needs ≈ 78 dp. No tick is added when selected, so side space is the same in both states.
- Quick numbers, 4: 74 dp each; "150" at 2.0× needs ≈ 42 dp.

## Choices worth knowing
- English only: he asked for no Hindi in this app's screens; test names and subjects may be typed in any script.
- Submit is a quiet tonal button because it is used once; the keys are used 150 times.
- No warning before time runs out, no count of blanks in the submit dialog (his choices).
- Destructive "Discard test" always asks first; submitting asks once.
- The sheet sits in the safe area; the letter panel's colour runs behind the gesture bar, its keys do not.

## Contrast
| Theme | Foreground | Background | Kind | Ratio | Result |
|---|---|---|---|---|---|
| light | onPrimary | primary | text | 6.95:1 | PASS |
| light | onPrimaryContainer | primaryContainer | text | 12.31:1 | PASS |
| light | onSecondary | secondary | text | 6.61:1 | PASS |
| light | onSecondaryContainer | secondaryContainer | text | 12.11:1 | PASS |
| light | onTertiary | tertiary | text | 6.01:1 | PASS |
| light | onTertiaryContainer | tertiaryContainer | text | 11.46:1 | PASS |
| light | onError | error | text | 6.46:1 | PASS |
| light | onErrorContainer | errorContainer | text | 13.26:1 | PASS |
| light | onBackground | background | text | 14.67:1 | PASS |
| light | onSurface | surface | text | 14.67:1 | PASS |
| light | onSurfaceVariant | surfaceVariant | text | 6.36:1 | PASS |
| light | onSurface | background | text | 14.67:1 | PASS |
| light | onSurface | surfaceDim | text | 11.57:1 | PASS |
| light | onSurface | surfaceBright | text | 17.05:1 | PASS |
| light | onSurface | surfaceVariant | text | 12.53:1 | PASS |
| light | onSurface | surfaceContainerLowest | text | 17.05:1 | PASS |
| light | onSurface | surfaceContainerLow | text | 15.96:1 | PASS |
| light | onSurface | surfaceContainer | text | 17.05:1 | PASS |
| light | onSurface | surfaceContainerHigh | text | 12.53:1 | PASS |
| light | onSurface | surfaceContainerHighest | text | 11.35:1 | PASS |
| light | onSurfaceVariant | background | text | 7.45:1 | PASS |
| light | onSurfaceVariant | surface | text | 7.45:1 | PASS |
| light | onSurfaceVariant | surfaceDim | text | 5.87:1 | PASS |
| light | onSurfaceVariant | surfaceBright | text | 8.66:1 | PASS |
| light | onSurfaceVariant | surfaceContainerLowest | text | 8.66:1 | PASS |
| light | onSurfaceVariant | surfaceContainerLow | text | 8.10:1 | PASS |
| light | onSurfaceVariant | surfaceContainer | text | 8.66:1 | PASS |
| light | onSurfaceVariant | surfaceContainerHigh | text | 6.36:1 | PASS |
| light | onSurfaceVariant | surfaceContainerHighest | text | 5.76:1 | PASS |
| light | onBackground | surface | text | 14.67:1 | PASS |
| light | onBackground | surfaceDim | text | 11.57:1 | PASS |
| light | onBackground | surfaceBright | text | 17.05:1 | PASS |
| light | onBackground | surfaceVariant | text | 12.53:1 | PASS |
| light | onBackground | surfaceContainerLowest | text | 17.05:1 | PASS |
| light | onBackground | surfaceContainerLow | text | 15.96:1 | PASS |
| light | onBackground | surfaceContainer | text | 17.05:1 | PASS |
| light | onBackground | surfaceContainerHigh | text | 12.53:1 | PASS |
| light | onBackground | surfaceContainerHighest | text | 11.35:1 | PASS |
| light | outline | background | ui | 3.57:1 | PASS |
| light | outline | surface | ui | 3.57:1 | PASS |
| light | onSurface | key | text | 17.05:1 | PASS |
| light | primary | surfaceContainer | text | 6.95:1 | PASS |
| light | primary | background | text | 5.98:1 | PASS |
| light | tertiary | surfaceContainer | ui | 6.01:1 | PASS |
| light | tertiary | primaryContainer | ui | 4.53:1 | PASS |
| light | outline | surfaceContainer | ui | 4.15:1 | PASS |
| light | primary | primaryContainer | ui | 5.25:1 | PASS |
| dark | onPrimary | primary | text | 8.28:1 | PASS |
| dark | onPrimaryContainer | primaryContainer | text | 8.22:1 | PASS |
| dark | onSecondary | secondary | text | 7.68:1 | PASS |
| dark | onSecondaryContainer | secondaryContainer | text | 8.23:1 | PASS |
| dark | onTertiary | tertiary | text | 7.75:1 | PASS |
| dark | onTertiaryContainer | tertiaryContainer | text | 8.20:1 | PASS |
| dark | onError | error | text | 7.72:1 | PASS |
| dark | onErrorContainer | errorContainer | text | 7.24:1 | PASS |
| dark | onBackground | background | text | 15.16:1 | PASS |
| dark | onSurface | surface | text | 15.16:1 | PASS |
| dark | onSurfaceVariant | surfaceVariant | text | 6.79:1 | PASS |
| dark | onSurface | background | text | 15.16:1 | PASS |
| dark | onSurface | surfaceDim | text | 15.16:1 | PASS |
| dark | onSurface | surfaceBright | text | 7.48:1 | PASS |
| dark | onSurface | surfaceVariant | text | 9.44:1 | PASS |
| dark | onSurface | surfaceContainerLowest | text | 15.76:1 | PASS |
| dark | onSurface | surfaceContainerLow | text | 13.62:1 | PASS |
| dark | onSurface | surfaceContainer | text | 11.73:1 | PASS |
| dark | onSurface | surfaceContainerHigh | text | 9.44:1 | PASS |
| dark | onSurface | surfaceContainerHighest | text | 7.48:1 | PASS |
| dark | onSurfaceVariant | background | text | 10.91:1 | PASS |
| dark | onSurfaceVariant | surface | text | 10.91:1 | PASS |
| dark | onSurfaceVariant | surfaceDim | text | 10.91:1 | PASS |
| dark | onSurfaceVariant | surfaceBright | text | 5.38:1 | PASS |
| dark | onSurfaceVariant | surfaceContainerLowest | text | 11.34:1 | PASS |
| dark | onSurfaceVariant | surfaceContainerLow | text | 9.80:1 | PASS |
| dark | onSurfaceVariant | surfaceContainer | text | 8.44:1 | PASS |
| dark | onSurfaceVariant | surfaceContainerHigh | text | 6.79:1 | PASS |
| dark | onSurfaceVariant | surfaceContainerHighest | text | 5.38:1 | PASS |
| dark | onBackground | surface | text | 15.16:1 | PASS |
| dark | onBackground | surfaceDim | text | 15.16:1 | PASS |
| dark | onBackground | surfaceBright | text | 7.48:1 | PASS |
| dark | onBackground | surfaceVariant | text | 9.44:1 | PASS |
| dark | onBackground | surfaceContainerLowest | text | 15.76:1 | PASS |
| dark | onBackground | surfaceContainerLow | text | 13.62:1 | PASS |
| dark | onBackground | surfaceContainer | text | 11.73:1 | PASS |
| dark | onBackground | surfaceContainerHigh | text | 9.44:1 | PASS |
| dark | onBackground | surfaceContainerHighest | text | 7.48:1 | PASS |
| dark | outline | background | ui | 5.85:1 | PASS |
| dark | outline | surface | ui | 5.85:1 | PASS |
| dark | onSurface | key | text | 6.61:1 | PASS |
| dark | primary | surfaceContainer | text | 8.47:1 | PASS |
| dark | primary | background | text | 10.96:1 | PASS |
| dark | tertiary | surfaceContainer | ui | 8.46:1 | PASS |
| dark | tertiary | primaryContainer | ui | 5.91:1 | PASS |
| dark | outline | surfaceContainer | ui | 4.52:1 | PASS |
| dark | primary | primaryContainer | ui | 5.92:1 | PASS |
| amoled | onPrimary | primary | text | 8.28:1 | PASS |
| amoled | onPrimaryContainer | primaryContainer | text | 8.22:1 | PASS |
| amoled | onSecondary | secondary | text | 7.68:1 | PASS |
| amoled | onSecondaryContainer | secondaryContainer | text | 8.23:1 | PASS |
| amoled | onTertiary | tertiary | text | 7.75:1 | PASS |
| amoled | onTertiaryContainer | tertiaryContainer | text | 8.20:1 | PASS |
| amoled | onError | error | text | 7.72:1 | PASS |
| amoled | onErrorContainer | errorContainer | text | 7.24:1 | PASS |
| amoled | onBackground | background | text | 17.14:1 | PASS |
| amoled | onSurface | surface | text | 17.14:1 | PASS |
| amoled | onSurfaceVariant | surfaceVariant | text | 7.86:1 | PASS |
| amoled | onSurface | background | text | 17.14:1 | PASS |
| amoled | onSurface | surfaceDim | text | 17.14:1 | PASS |
| amoled | onSurface | surfaceBright | text | 8.87:1 | PASS |
| amoled | onSurface | surfaceVariant | text | 10.93:1 | PASS |
| amoled | onSurface | surfaceContainerLowest | text | 17.14:1 | PASS |
| amoled | onSurface | surfaceContainerLow | text | 14.77:1 | PASS |
| amoled | onSurface | surfaceContainer | text | 12.99:1 | PASS |
| amoled | onSurface | surfaceContainerHigh | text | 10.93:1 | PASS |
| amoled | onSurface | surfaceContainerHighest | text | 8.87:1 | PASS |
| amoled | onSurfaceVariant | background | text | 12.33:1 | PASS |
| amoled | onSurfaceVariant | surface | text | 12.33:1 | PASS |
| amoled | onSurfaceVariant | surfaceDim | text | 12.33:1 | PASS |
| amoled | onSurfaceVariant | surfaceBright | text | 6.38:1 | PASS |
| amoled | onSurfaceVariant | surfaceContainerLowest | text | 12.33:1 | PASS |
| amoled | onSurfaceVariant | surfaceContainerLow | text | 10.63:1 | PASS |
| amoled | onSurfaceVariant | surfaceContainer | text | 9.34:1 | PASS |
| amoled | onSurfaceVariant | surfaceContainerHigh | text | 7.86:1 | PASS |
| amoled | onSurfaceVariant | surfaceContainerHighest | text | 6.38:1 | PASS |
| amoled | onBackground | surface | text | 17.14:1 | PASS |
| amoled | onBackground | surfaceDim | text | 17.14:1 | PASS |
| amoled | onBackground | surfaceBright | text | 8.87:1 | PASS |
| amoled | onBackground | surfaceVariant | text | 10.93:1 | PASS |
| amoled | onBackground | surfaceContainerLowest | text | 17.14:1 | PASS |
| amoled | onBackground | surfaceContainerLow | text | 14.77:1 | PASS |
| amoled | onBackground | surfaceContainer | text | 12.99:1 | PASS |
| amoled | onBackground | surfaceContainerHigh | text | 10.93:1 | PASS |
| amoled | onBackground | surfaceContainerHighest | text | 8.87:1 | PASS |
| amoled | outline | background | ui | 6.61:1 | PASS |
| amoled | outline | surface | ui | 6.61:1 | PASS |
| amoled | onSurface | key | text | 7.83:1 | PASS |
| amoled | primary | surfaceContainer | text | 9.38:1 | PASS |
| amoled | primary | background | text | 12.39:1 | PASS |
| amoled | tertiary | surfaceContainer | ui | 9.37:1 | PASS |
| amoled | tertiary | primaryContainer | ui | 5.91:1 | PASS |
| amoled | outline | surfaceContainer | ui | 5.01:1 | PASS |
| amoled | primary | primaryContainer | ui | 5.92:1 | PASS |
