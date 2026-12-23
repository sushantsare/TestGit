# OMR 1.0.0 audit · 23 Dec 2026

Done in the same session that built the app (not by a separate reviewer). Evidence: the GitHub Actions run of this version
(Android 16 and 17 phones, Android 17 tablet), its screenshots, and the real PDFs opened with other tools.

**Result: grade A. No critical or major failure left. Fixed during the audit: 9.**

## Automated checks
| Check | Result |
|---|---|
| Unit tests (clock, pause, auto submit, restart, saving order, PDF layout, names) | passed |
| Every screen walked by a test: Android 17 phone, Android 16 phone, Android 17 tablet | passed on all three |
| Google accessibility checks, light and dark | passed |
| PDF read back, every answer compared: 1, 150, 200 and 300 questions | passed |
| Real use (16 checks: leaving, notification, killed app, screen off, auto submit, share, call, swipe a message) | passed |
| Crash crawl, 5,000 random events + 2,000 on the release app | 0 crashes, 0 freezes |
| Memory leaks / slow work on the main thread | 0 / 0 |
| Android Lint | 0 errors, 3 harmless warnings (newer Gradle patch, one plural hint, one folder name) |
| Code style, design tokens, known security issues in libraries | 0 |
| Picture comparison (25 screens and states) | matches the stored pictures |
| Cold start of the release app (emulator, median) | about 0.5 s settled, 1.2–1.6 s just after the emulator boots |
| Smooth scrolling | not measurable on the emulator (software drawing): needs a real phone |
| Upgrade from an older version | not applicable, first version |

## Fixed during the audit
1. 🔴 After Submit the app could go Home instead of opening the finished sheet when saving was slow (tablet). Timers replaced by a real check.
2. 🟠 The next test's name (Mock 7 → Mock 8) was saved but Home still showed the old one.
3. 🟠 Some PDF letters ("tt", ":") could not be read back as text; joined letter shapes are now off in the PDF.
4. 🟠 With a Hindi test name Android's own PDF reader stopped before the answers; answers are now written first.
5. 🟠 Sideways phone: Share PDF covered half of the finished sheet. It now sits beside the status.
6. 🟠 Quick-number buttons were invisible against the bottom sheet.
7. 🟢 Titles on raised panels were greyer than designed.
8. 🟢 A PDF heading could stand alone at the foot of a page.
9. 🟢 Preparing a share did a small disk check on the main thread.

## Card contrast (CIELAB, measured on screenshots; his level 5)
Light 6.0 · dark 11.1 · pure black 13.2 with the page at exactly #000000. Minimums: 3.5 / 3.5 / 8.

## Permissions
| Permission | Why | When asked | If denied | Verdict |
|---|---|---|---|---|
| POST_NOTIFICATIONS | paused test, time up | first test start, with the reason first | app works fully | ✅ |

## Data
Tests, answers and marks (Room), settings (DataStore). Nothing leaves the phone except the PDF he shares. No internet permission.
Android's own backup may include tests and settings.

## Not included, by his choice
Search, rename or delete of past sheets; answer key and score; saved patterns; image export.

## Needs a real phone
Vibration feel · a real incoming call (including WhatsApp calls) · auto submit with the screen off for a full 2.5 hours under his phone's battery saver · scrolling smoothness · TalkBack speech.

Category list adapted from the MIT-licensed hamen/material-3-skill.
