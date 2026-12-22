# SaveOne design spec (3.0.0, Material 3 Expressive)

Style: Material 3 Expressive · CardContrast: 1 · Font: Roboto Flex (static instances 400/500/600/700/760, emphasized headlines ExtraBold)

## Colour (light / dark)
- primary #AD3600 · surface/background #FFF8F5 / #1A120F
- surfaceContainer (cards) #FCEAE4 / #271E1A · surfaceContainerHigh (raised controls) #F6E4DD / #322824
- Pure black (Auto/Dark only): page #000000, low #121212, cards #1A1A1A, raised controls #262626, highest #303030, card border #2E2E2E
- success #1B6D35 / #89D896 · controls on photos fixed (white chips, dark glass toolbar)

## Shape
8 / 12 / 16 / 24 / 28 dp scale · tiles 28 dp · viewer card 36 dp · segmented groups 24 dp outer / 6 dp inner corners ·
selection ring inset 8 dp with 36 dp corner · Save button circle → green Cookie9 when saved ·
play/pause Cookie12 ↔ Circle · About icon on Cookie12 · lock on SoftBurst.

## Motion
Tier 1 screens: 250 ms linear fade (Crossfade). Tier 2 gestures: no-bounce MediumLow spring. Tier 3 components: MotionScheme.expressive().
Guide Next button: Pentagon → Cookie6 → Cookie7 → Cookie9 → Cookie12, a full turn per step, Circle on the last page.

## Components
ShortNavigationBar / rail ≥ 600 dp · ButtonGroup ToggleButtons (no segmented buttons) · vibrant HorizontalFloatingToolbar for selection ·
ExtendedFAB "Save all" · Expressive LoadingIndicator pull to refresh (haptic at threshold, silent when nothing new) ·
wavy seek bar and wavy import progress · swipeable snackbars.

## Card contrast results (CIELAB ΔL*, card vs page)
Checked by `ThemeAndFormatsTest` (JVM) and the walkthrough (screen pixels): light ≥ 3.5, dark ≥ 3.5, pure black ≥ 8 with page #000000; raised control vs card ≥ 5 in pure black.
