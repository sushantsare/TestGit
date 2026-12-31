# Notes: CueOne

Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
Category: utility/tool
Dials: expression 3 · motion 3 · density 5
CardContrast: 2

Camera and teleprompter in one app: half the screen shows the camera, half shows the script. Needs Android 10 or newer.

## Permission table
| Permission | Why it's needed | When it's asked | If denied |
|---|---|---|---|
| CAMERA | To show and record him | Setup guide, page 2 | The camera half shows "Allow"; scripts and settings work |
| RECORD_AUDIO | To record his voice | Setup guide, page 2 | Videos record without sound and the screen says so |
| ACCESS_NOTIFICATION_POLICY | Do Not Disturb while recording | First press of Record, on Android's own page | Records normally; calls and alerts can still sound |
| MODIFY_AUDIO_SETTINGS | Lets a Bluetooth microphone be used | never (normal permission) | – |
| WAKE_LOCK | Added by the video player | never (normal permission) | – |
| DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION | Added by AndroidX, private to the app | never | – |

## Rules he set
- Do Not Disturb goes on the moment Record is pressed, then 3-2-1, then recording and scrolling. It goes back as it was at stop.
- No voice following. Auto = steady speed, Manual = finger. In Auto a swipe moves the text and the steady scroll carries on from there.
- The speed is changed only in Settings (or with a button he assigns). No pause and no retake: he swipes the script back and keeps recording.
- The script is never in the video. Selfie videos are saved unmirrored. Vertical/horizontal is a button, not the sensor.
- The camera starts at the bottom, script on top; both can be swapped and the line between them dragged.

## How it works
- `camera/Cam.kt` CameraX (preview, recording, only sizes and speeds the phone supports) · `camera/CamVm.kt` the whole camera screen state ·
  `camera/Quiet.kt` Do Not Disturb, with a saved flag so it is put back even after a crash · `camera/Mics.kt` microphone and level.
- Microphone: CameraX 1.7.0 has no "use this microphone" call, so the choice is made through the audio source and Android's routing. The one
  really used is written to the log ("recording from …").
- Scroll speed is words a minute, turned into pixels from the real width of the text.
- PDF text needs Android 15 or newer; txt and docx work everywhere.

## Test hooks (debug builds)
`--ez skipSetup true`, `--ei seed <n>` sample scripts, `--es route <route>` (home, edit/1, camera/1, settings, script, colours, keys, theme, about, diagnostics).

## Signing
Permanent key: alias `cueone`, held by Sushant (never in this repo). CI signs with it once the four `CUEONE_*` secrets exist; until then CI
output carries the test key and the delivered APK is signed separately. Certificate SHA-256: see `audit/signing-cert.txt`.
