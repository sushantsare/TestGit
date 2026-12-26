# VidOne · design spec (Material 3 Expressive)

Source of truth for tokens is the code: `ui/theme/` (Color.kt, Type.kt, Shape.kt, Dimens.kt, Motion.kt, Theme.kt).
Screens use tokens only (checked by `.github/scripts/check_design_tokens.py`, errors = 0). Mockups: `design/mockups-1.3/`
(drawn with a rounded-square play button; his final choice is the circle).

CardContrast: 5

- Theme: `MaterialExpressiveTheme` + `MotionScheme.expressive()`; light (cards #F6FAF6 on a tinted page #E2EAE4), dark, pure black (page #000000). Modes: System / Light / Dark.
- Font: Google Sans Flex. Player times use tabular figures.
- Lists: Google's Expressive segmented list spec (ListTokens): 16/16 dp insets, 10 dp top and bottom, 12 dp between parts, 2 dp gaps, first/last corners rounder; leading image 56, leading video 114 × 64, 8 dp thumbnail corners.
- Home: "VidOne" left, lens and gear right, connected Folders / All videos / Recent, count line with total size (40 dp). No tabs, no bottom bar, no rail.
- Play button: 64 dp circle, 32 dp symbol, colours of the selected pill; hides down the list, returns going up (12 dp slop); switch in Settings → Home screen.
- Player: plain white icons with a soft shadow, no circles. Top right: bookmark then Tools. Seek line 4 dp straight with a 12 dp dot, never grows. Previous · Play · Next centred under it (own row in windows under 480 dp). Bottom left: lock. Bottom right: screen size, rotation, PiP. System bars show with the controls, content keeps clear of them.
- End of a video: next one plays; after the last the player closes.
- Icon: white play symbol on #111111; inside the app the bare symbol (black in light, white in dark).
- Sort: name, A to Z, everywhere by default; per-folder sort in the folder's top bar (tablet: beside the folder name).
- Zoom number: centre of the screen, no bar, fades 0.9 s after the fingers lift; 100 % = Fit.
- Volume and brightness bars: one flat colour per level, `Warmth` in Color.kt (light blue, then yellow, amber, orange, red).
