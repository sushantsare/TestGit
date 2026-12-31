# CueOne: app spec (confirmed by him 31 Dec 2026)
Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
Category: utility / tool (camera)
Dials: expression 3 · motion 3 · density 5 (his pick: Calm)
CardContrast: 2

Pitch: a camera that shows your script beside the preview, so you read and record in one app.
User: Sushant, recording Hinglish talking-head videos on his phone. Success: open, tap a script, tap record; eyes stay near the lens; video lands in the gallery with clear sound.

## v1
- Scripts: saved list; type/paste; open file (txt, docx, pdf); edit; delete with Undo. Hindi, Hinglish, English text.
- Camera: front (default) and back; zoom; grid; focus + exposure lock; stabilisation toggle; resolution + fps from what the device supports; 9:16 default with 3:4 button (horizontal 16:9 / 4:3). 3:4 button only if the device can record it.
- Layout: half/half with draggable divider; vertical = camera top or bottom; horizontal = camera left or right; button switches vertical/horizontal (no auto turning).
- Script view: all text one look; size, width, line spacing; ready colour pairs + custom text/background; reading line at the edge nearest the lens.
- Scroll: Auto = constant speed; Manual = finger. Set in Settings, speed only in Settings (or an assigned key). Swipe in Auto moves the text, then steady scroll continues. Stops at last line; recording continues.
- Record: DND on at tap (restored at stop), 3-2-1, record + scroll. Swipe back on mistakes. Forced stop still saves. Low-storage warning before recording.
- After: saved to gallery, small preview (watch, share, delete). Selfie video saved unmirrored, preview mirrored. Script never in video.
- Sound: mic choice remembered, live level.
- Keys: each volume key / Bluetooth remote button assigned to an action.
## Out of scope (rejected)
Voice following, overlay, lit word/line, mirrored text, auto-stop at script end, time left, folders, share-sheet import, pause/resume, restart take, record in parts, speed buttons on camera screen, auto turning.
## Screens
Scripts (home) -> Editor; Scripts -> Camera -> Saved video viewer; Settings (Script, Video, Sound, Keys, Appearance, About); custom colour picker; first-launch animation + setup guide.
## Permissions
Camera + microphone (core, in guide); Do Not Disturb access (asked at first Record, app works without it). Saving uses MediaStore, no storage permission.
## Technical
com.sushant.cueone; Kotlin, Compose, Material 3 Expressive, CameraX video; Room for scripts, DataStore for settings; manual DI; security L1; min SDK 29, target 36+; tested on Android 16 and 17. Adaptive: phone, tablet, landscape.
Crash log local; hidden Diagnostics. About: Sushant Kumar, sushant.sare@gmail.com. Pure black option. No privacy claim lines, no clipboard features.
