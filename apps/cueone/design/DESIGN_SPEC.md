# CueOne: design spec

Style: Material 3 Expressive · Category: utility/tool · Dials: expression 3 · motion 3 · density 5 (Calm) · CardContrast: 2
Seed: #0B86A8 (tonal_spot, spec 2025) · Font: Google Sans Flex / Google Sans (OFL) · Icons: Material Symbols Rounded · App icon: "Glowing half"
Mood: calm, clear, out of the way. All values live in `app/src/main/java/com/sushant/cueone/ui/theme/`.
Approved pictures: `../blueprint/mockups/`, clickable version `../blueprint/prototype.html`.

## Screens and the one thing that stands out
| Screen | Standout | Main components |
|---|---|---|
| Scripts (home) | + button | grouped list, FAB menu (2 items), row menu |
| Edit | none | two plain text fields, bottom bar with word count and Open camera |
| Camera | **Record button** | script pane, camera preview, level meter, small icon buttons, options sheet |
| Last video | none | player, share and delete |
| Settings, Script, Colours, Keys, Theme, About | none | grouped lists, connected group (Auto/Manual), sliders, bottom sheets for choices |
| Guide | Next button that changes shape | Pentagon, Cookie6, Cookie7, Sunny, Circle with tick |

## What every control does (no two end in the same place)
- Scripts: row → camera with that script · ⋮ → Edit, Delete · + → Type or paste, Open a file · gear → Settings.
- Edit: back → list (saves by itself) · Open camera → camera with this script.
- Camera: back → list · Record → start/stop · thumbnail → last video · zoom → next zoom step · flip → front/back · sliders icon → options.
  Options: Shape · Horizontal/Vertical · Swap sides · Grid · Steady · Lock focus · Settings.
  Recording: only Stop, time and sound level. Countdown: only Cancel.
- Last video: play/pause · share · delete (asks first) · back.
- Settings: Script look and scrolling · Resolution · Frames per second · Microphone · Silence calls (only while not allowed) · Buttons · Theme · About.

## Rules for this app
- The camera screen is always dark and has its own colours (`CamColors`), in every theme.
- Text on the camera screen that has fixed room (time, zoom, option labels) is capped: 1.0× / 1.0× / 1.3×. The script has its own size setting.
- Snackbars can be swiped sideways and sit clear of the Record and + buttons.
- English only. Script text can be in any language; Devanagari has room above and below the line.
- Experimental components used: FloatingActionButtonMenu, ToggleFloatingActionButton, MaterialShapes morph, LoadingIndicator (opt-in in one place each).

## Fit sums (360 dp)
- Options: 4 in a row, 360 − 32 = 328 → 82 dp each; "Horizontal" at 1.3× needs ≈ 74 dp.
- Auto/Manual: (360 − 32 − 24 − 2) ÷ 2 = 151 dp each; "Manual" at 2.0× needs ≈ 92 dp. No tick when selected, so both sides stay equal.
- Camera bottom row, horizontal: 6 controls in half of 800 dp = 5 × 48 + 72 + gaps = 376 of 400 dp.

## Contrast
| Theme | Foreground | Background | Ratio | Result |
|---|---|---|---|---|
| light | onPrimary | primary | 6.07:1 | PASS |
| light | onPrimaryContainer | primaryContainer | 6.14:1 | PASS |
| light | onSecondaryContainer | secondaryContainer | 6.07:1 | PASS |
| light | onError | error | 6.06:1 | PASS |
| light | onErrorContainer | errorContainer | 4.54:1 | PASS |
| light | onSurface | surface | 12.13:1 | PASS |
| light | onSurface | surfaceContainer | 10.79:1 | PASS |
| light | onSurface | surfaceContainerHigh | 10.20:1 | PASS |
| light | onSurfaceVariant | surface | 6.12:1 | PASS |
| light | onSurfaceVariant | surfaceContainer | 5.44:1 | PASS |
| light | onSurfaceVariant | surfaceContainerHigh | 5.14:1 | PASS |
| light | primary | surface | 6.11:1 | PASS |
| light | primary | surfaceContainer | 5.43:1 | PASS |
| light | primary | surfaceContainerHigh | 5.14:1 | PASS |
| dark | onPrimary | primary | 6.11:1 | PASS |
| dark | onPrimaryContainer | primaryContainer | 6.05:1 | PASS |
| dark | onSecondaryContainer | secondaryContainer | 6.11:1 | PASS |
| dark | onError | error | 6.06:1 | PASS |
| dark | onErrorContainer | errorContainer | 4.55:1 | PASS |
| dark | onSurface | surface | 15.36:1 | PASS |
| dark | onSurface | surfaceContainer | 13.61:1 | PASS |
| dark | onSurface | surfaceContainerHigh | 12.70:1 | PASS |
| dark | onSurfaceVariant | surface | 8.36:1 | PASS |
| dark | onSurfaceVariant | surfaceContainer | 7.41:1 | PASS |
| dark | onSurfaceVariant | surfaceContainerHigh | 6.91:1 | PASS |
| dark | primary | surface | 11.31:1 | PASS |
| dark | primary | surfaceContainer | 10.02:1 | PASS |
| dark | primary | surfaceContainerHigh | 9.35:1 | PASS |
| pure black | onPrimary | primary | 6.11:1 | PASS |
| pure black | onPrimaryContainer | primaryContainer | 6.05:1 | PASS |
| pure black | onSecondaryContainer | secondaryContainer | 6.11:1 | PASS |
| pure black | onError | error | 6.06:1 | PASS |
| pure black | onErrorContainer | errorContainer | 4.55:1 | PASS |
| pure black | onSurface | surface | 16.75:1 | PASS |
| pure black | onSurface | surfaceContainer | 13.44:1 | PASS |
| pure black | onSurface | surfaceContainerHigh | 11.60:1 | PASS |
| pure black | onSurfaceVariant | surface | 9.11:1 | PASS |
| pure black | onSurfaceVariant | surfaceContainer | 7.32:1 | PASS |
| pure black | onSurfaceVariant | surfaceContainerHigh | 6.31:1 | PASS |
| pure black | primary | surface | 12.34:1 | PASS |
| pure black | primary | surfaceContainer | 9.90:1 | PASS |
| pure black | primary | surfaceContainerHigh | 8.55:1 | PASS |
