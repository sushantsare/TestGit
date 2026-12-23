# OMR: app spec (draft until approval)
Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
Category: study/content
Dials: expression 5 · motion 4 · density 5 (Balanced)
CardContrast: 5
Package: com.sushant.omr · Security: L1 · Wiring: manual through Application class

**Pitch:** a fast, exam-like answer sheet for paper question papers, ending in a PDF Claude can score.

## v1 features
1. New test: name, set A-D, subject/level, questions (1-300), options (4, 5 or 6: A-D, A-E, A-F; default 5), minutes; prefilled from last test.
2. Sheet: scrolling rows and one-question view with a switch; tap fills, other bubble replaces, same bubble clears; review-later mark; jump to number; light haptic.
3. Timer: countdown from a saved deadline (never a tick counter); survives process death; screen-off keeps running; auto-locks and submits at zero.
4. Pause: button, leaving the app, or a call screen; sheet locked and hidden behind a Resume panel; pauses counted; "Paused" notification.
5. Submit: "Are you sure?"; permanent lock.
6. Finished sheet: read-only view, Share PDF.
7. Past sheets: list, open, share again.
8. PDF: A4, multi-page, real OMR grid with all options, details header (name, set, subject, date, questions, time used, pauses), review-later marks, then a real-text list "1-B, 2-D, 3-blank".
9. First-launch animation + setup guide (notification permission is asked only when a test first starts), Settings (theme, pure black, About).

Out of scope: see "Not picked" in vision-notes.md.

## Screens
Guide > Home (Resume card if a test is unfinished, New test, past sheets) > New test > Sheet (rows / single, jump sheet, paused, submit dialog, time up) > Finished sheet > Settings > About (hidden Diagnostics).

## Data
Room: tests(id, name, set, subject, questions, options, durationMs, startedAt, deadlineAt, pausedRemainingMs, pauseCount, submittedAt, autoSubmitted), answers(testId, q, option), marks(testId, q). Each tap writes one row, so fast taps cannot overwrite each other. Migrations planned; no destructive fallback.

## Technical
Kotlin, Compose, latest stable Material 3 Expressive, MVVM, Room, DataStore; exact alarm not needed while the screen is on; a foreground-safe deadline check on return plus an alarm for screen-off time up. Permission: POST_NOTIFICATIONS only.
Adaptive: compact single column; medium 2 bubble columns; expanded 3 columns with a side panel for timer and jump.
Tests: timer under rapid taps, process death, pause/lock, auto-submit, 200-question PDF text extraction, every screen on Android 16 and 17.
