# SplitOne — vision notes

Distribution: personal (APK for his phone, shared with friends/family)

## Original vision (his words)
After learning that a WhatsApp Status video can be at most 90 seconds:
> "How about we build an app around it?"

Confirmed concept (picked from options): a splitter app (not an editor) that cuts a long video into status-length parts with no gaps and helps post them to WhatsApp Status in order. A new standalone app, not part of Saveo.

## Interview (Q&A by area)

### Purpose / users
- Users: him + friends/family (APK shared).
- Video types: phone camera videos, downloaded videos (YouTube/Instagram/Grabbit), long videos (10+ min), screen recordings.
- Success: video → Part 1 posted in 3 taps; a 10-min video splits in seconds; never loses its place (always knows the next part, even after closing); parts play smoothly back to back (no missed or repeated frames).

### Input
- Pick from gallery + Android share sheet ("Share to SplitOne"). No in-app recording.

### Splitting
- Part lengths: 90 / 60 / 30 sec presets + custom. Custom range 5–90 sec.
- Default: remember last choice (90 sec the first time).
- Max source length: no limit (long videos split in the background).
- Original quality, no watermark (cut as-is, no re-encoding).
- Short last part: keep it as is (no evening out, no joining).
- Part number badge ("1/5" in a corner): OFF by default, a switch per split; when on, those parts are re-encoded (slower, slight quality loss).
- Smart cut points: REMOVED (he asked to remove it).
- Background splitting with progress notification.

### Parts storage & cleanup
- Parts kept inside the app only (hidden from the gallery). No gallery save.
- After the last part is posted: ask each time "Delete the parts?".
- Low storage: warn before splitting (space needed vs free), offer to delete old splits.

### Posting
- Targets: WhatsApp, WhatsApp Business, dual/cloned WhatsApp, plus any app via the normal share sheet.
- Guided "Post next part": tap → WhatsApp's status screen opens with that part ready → he sends → comes back for the next.
- Share all parts at once; if too many for WhatsApp, send in batches (Parts 1–10, 11–20…) with a "Next batch" button.
- Preview each part (player).

### Screens / UI
- Home: big "Pick a video" button + the split currently being posted, with its progress.
- Parts view: vertical list with thumbnails (Part N, length, posted tick).
- Posted mark: tick + "Posted" label; tap to un-mark if a post failed.
- Several splits in progress at once (a list; each remembers its posted parts).

### Look & feel
- Name: **SplitOne** (he typed it; matches VidOne / PageOne).
- UI language: English.
- Rotation: yes on phones; tablets get a two-pane layout.
- Style (Warm ledger vs M3 Expressive): to be asked with pictures in Phase 5.

### Android extras / notifications
- Notifications: splitting progress + done; "Post next part" reminder.
- Reminder timing: chosen in Settings (Off / 30 min / 2 hours / next day).

### Security / diagnostics
- Fingerprint app lock option (off by default, like Saveo).
- Diagnostics kept on the phone (hidden Diagnostics, export bug report from About).

## Features picked (v1)
- Original quality, no watermark · Preview each part · Share all parts at once (batches) · Guided "Post next part" · Background splitting · Part number badge (optional per split) · Multiple splits list · Ask-to-delete after posting · Fingerprint lock option · Low-storage warning · Reminders.

## Later (v2 ideas he chose)
- Small overlap between parts (1–2 sec).
- Presets for other apps (Instagram Story, Facebook Story, YouTube Shorts).

## Rejected (don't suggest again)
- Save parts to gallery / album in order (not picked; parts stay in-app only).
- Trim start/end before splitting.
- History of past splits (as a separate feature — the in-progress splits list stays).
- Smart cut points (removed).
- Evening out parts / joining a short last part.
- In-app recording.
- Auto-delete after posting / after 24 hours; always keep.
- Recent-videos grid on home; grid or timeline parts view; fade-out or counter-only posted marks.
- Names: Splito, StatusOne, Slyce, Status Splitter.
- Hindi UI.

## Design picks (Phase 5)
- Style: **Warm ledger** (picked over Material 3 Expressive, teal; board in design/style-board.png).
- Home: no bottom bar (only 2 destinations); Settings is the top-bar gear.
- App icon: **32 · Timeline track + scissors** (cream background, horizontal timeline of 3 parts — indigo / saffron / faded — with a dashed cut line and saffron scissors above). Saved as design/icon/app-icon.svg. He asked for scissors after batch 2, then suggested "timeline and a scissor" himself; picked 32 from the 3 mix versions.
- Rejected icons: 1–31 and 33 (status ring, play cut, film parts, split "1", stack, timeline pills without scissors, status bars, sliced video, chain, clapper, status timer, two-part S, all scissor variants 13–30, timeline pills + scissors, editor timeline + scissors).
- Layouts: Home **B** ("Up next" card for the split being posted + "Pick a video" button bottom-right, "All splits" list below); Split setup **A** (video preview on top, part-length chips, badge switch, Post to, summary + "Split into N parts" button at the bottom); Split detail **A** (card on top with posted count + progress + "Share all" + big "Post part N" button, parts list below).
- Rejected layouts: Home A (pick card on top) and C (list + bottom button); Setup B (big "6 parts" + timeline) and C (bottom sheet); Detail B (big preview + timeline) and C (list + bottom buttons).
- Mockups (17 phone screens light + dark/pure black + tablet two-pane): element review done screen by screen — he marked every screen "All fine" (Home, Setup, Detail, Preview, Guide, Settings, Splitting, sheets, dialogs).
- Prototype published: https://claude.ai/artifact/Et4u71xJ24SQkBUB7a2HCS
- Build gate (Phase 6): he answered "I will instruct you when to build." → NOT approved yet; wait for his "build". Design handoff package (§33) is written only after approval.
