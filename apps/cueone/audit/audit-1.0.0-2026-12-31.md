# CueOne 1.0.0 audit · 31 Dec 2026

Done in the same session that built the app (not by a separate reviewer). Evidence: the GitHub Actions run of this version
(Android 17 and 16 phones, Android 17 tablet), its screenshots, and the recorded videos opened and measured by a test.

**Result: grade A. No critical or major failure left. Fixed during the audit: 11.**
What only a real phone can show is listed at the end; those points are not counted as passed.

## Automated checks
| Check | Result |
|---|---|
| Unit tests (scroll speed, text files, settings, space, sliders) | passed |
| Every screen walked by a test: Android 17 phone, Android 16 phone, Android 17 tablet | passed on all three |
| Google accessibility checks, light and dark (9 pages; not the live camera, last video and guide) | passed |
| Videos really recorded and measured: 9:16, 3:4, 16:9, with sound | right shape and sound |
| Real use (13 checks: Do Not Disturb on and back, Home, power button, a call, the app killed while recording, turning the phone) | passed |
| Crash crawl, 5,000 random events + 2,000 on the release app | 0 crashes, 0 freezes |
| Memory leaks / slow work on the main thread | 0 / 0 |
| Android Lint | 0 errors, 4 harmless warnings (newer Gradle patch, two plural hints, one folder name) |
| Code style, design tokens, known security issues in libraries | 0 |
| Picture comparison (55 screens and states) | matches the stored pictures |
| Cold start of the release app (emulator, median) | 1.0–1.9 s in different runs; target 1.5 s |
| Smooth scrolling | not measurable on the emulator (software drawing): needs a real phone |
| Upgrade from an older version | not applicable, first version |

## Fixed during the audit
1. 🔴 Many Bluetooth remotes send Enter; Android swallowed the first one after a touch, and the "Press a button" pop-up never saw any.
2. 🟠 The script could start to move before the camera was really writing. Recording and scrolling now begin with the first saved moment.
3. 🟠 A press meant for Cancel just as the countdown ended saved a tiny video. Within 0.6 s it now counts as Cancel.
4. 🟠 On tablets "Swap sides" changed the wrong setting and did nothing.
5. 🟠 Clock and battery were black on black in horizontal and on the last video.
6. 🟠 A library with a known weakness (guava, brought in by the camera library) replaced by a safe version.
7. 🟠 At the largest letters the recording time was cut and "Speed" broke into single letters.
8. 🟢 Free space was read on the main thread when Record was pressed.
9. 🟢 The zoom button showed when there was no camera.
10. 🟢 A Settings line was cut at the largest letters.
11. 🟢 The guide's small preview cut a line in half; "Allowed" was too faint.

## Card contrast (CIELAB, measured on screenshots; his level 2)
Light 4.6 · dark 6.1 · pure black 10.8 with the page at exactly #000000. Minimums: 3.5 / 3.5 / 8.

## Permissions
| Permission | Why | When asked | If denied | Verdict |
|---|---|---|---|---|
| CAMERA | shows and records him | guide, page 2, with the reason | scripts and settings work; camera half shows Allow | ✅ |
| RECORD_AUDIO | his voice | guide, page 2, with the reason | records without sound and says so | ✅ |
| ACCESS_NOTIFICATION_POLICY | Do Not Disturb while recording | first Record, with the reason | records normally | ✅ |
| MODIFY_AUDIO_SETTINGS | Bluetooth microphone | never | – | ✅ |
| WAKE_LOCK | added by the video player | never | – | ✅ |

## Data
Scripts (Room) and settings (DataStore) in the app, videos in Movies/CueOne in the gallery. Nothing is sent anywhere; the app has no
internet permission. Android's own backup may include scripts and settings.

## Not included, by his choice
Voice following, folders, pause or retake while recording, sharing text into the app.

## Suggestions for later
Search in the script list once it grows · backup of all scripts to one file.

## Needs a real phone
Front camera and the flip button (the emulator has one camera) · selfie video saved unmirrored · 1080p, 4K and 60 fps (the emulator only
offers 720p at 30) · wired and Bluetooth microphones · a real Bluetooth remote · how long recording takes to start · heat and battery in
long recordings · focus lock and steadying · Do Not Disturb with WhatsApp calls · vibration feel · TalkBack speech. On a tablet the preview may crop the
picture if its camera is mounted upright.

Category list adapted from the MIT-licensed hamen/material-3-skill.
