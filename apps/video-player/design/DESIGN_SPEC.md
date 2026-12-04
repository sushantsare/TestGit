# Video Player · design spec (Material 3 Expressive)

Source of truth for tokens is the code: `ui/theme/` (Color.kt, Type.kt, Shape.kt, Dimens.kt, Motion.kt, Theme.kt).
Screens use tokens only (checked by `.github/scripts/check_design_tokens.py`, E1–E11 = 0).

- Theme: `MaterialExpressiveTheme` + `MotionScheme.expressive()`; light, dark, pure black (#000000 surfaces, containers #0E0E0E → #242424).
- Font: Manrope (bundled). Numbers in the player use tabular figures (PlayerNumber).
- Shapes: grouped lists (`VpShapes.groupItem`), hero card, cookie (`MaterialShapes.Cookie9Sided`) for the resume FAB, big play, empty states and About icon.
- Progress: `LinearWavyProgressIndicator` (seek bar, continue card), `CircularWavyProgressIndicator` (course ring).
- Choices: connected `ToggleButton` groups (ConnectedChoice); selected state keeps equal side space (VIS8).
- Player: Clean + Tools (default; only Play/Pause in the centre, floating toolbar) or MX style (Lock · Prev · Play · Next · Rotate · Aspect in the bottom row; chips above).
- Seek bar: bookmark dots (tap → jump + note tooltip; TalkBack reads "Bookmark at m:ss"), A-B marks.
- Resume FAB: bottom-right cookie, appears on Library when the Continue card scrolls away; in folders it replaces Play all (Play all → top-bar icon).
- Icon: #6 "Light gold · emerald" — `design/icon/app-icon.svg`, monochrome `app-icon-mono.svg`.
- Mockups: `blueprint/mockups-expressive/`, `blueprint/mockups-mx-format/`.
