# SplitOne — app spec

## 1. Vision brief
- **Name:** SplitOne
- **Pitch:** Cut any long video into WhatsApp-Status-length parts at original quality and post them in order, one tap per part.
- **Target user:** Sushant, plus friends/family he shares the APK with.
- **Success goals:** video → Part 1 posted in 3 taps; a 10-min video splits in seconds; never loses its place; parts play back to back with no missing or repeated frames.

Distribution: personal
AppArchetype: standard
Style: Warm ledger

## 2. Features
### v1
1. **Video input:** system Photo Picker (videos only) + share-sheet target (ACTION_SEND, video/*).
2. **Split settings:** presets 90 / 60 / 30 s, custom 5–90 s (slider + number field); remembers last choice (first run: 90 s). Shows "N parts" live before splitting.
3. **Lossless split:** Media3 Transformer/MediaExtractor+MediaMuxer remux, cuts at the last keyframe ≤ the limit; parts never exceed the chosen length; no frame lost/repeated; short last part kept as is. Any source length.
4. **Part number badge (optional per split, off by default):** draws "1/N" in a corner; those parts are re-encoded (Media3 Transformer overlay) — UI says "slower".
5. **Background splitting:** WorkManager foreground worker with progress notification + "Done" notification; resumable after app close/kill.
6. **Low-storage check:** estimate needed space vs free before splitting; warning sheet offering to delete old splits.
7. **Parts list:** vertical list with thumbnail, "Part N", length, posted tick.
8. **Preview player:** play any part (Media3 ExoPlayer), swipe to next/previous part.
9. **Guided "Post next part":** big button; opens the chosen WhatsApp with the part via ACTION_SEND; marks it posted when he returns (with "Did it post? Yes / Not yet" fallback); remembers progress per split.
10. **Share all:** ACTION_SEND_MULTIPLE in batches (Parts 1–10, 11–20…), "Next batch" button.
11. **Targets:** WhatsApp, WhatsApp Business, dual/cloned WhatsApp (system chooser for the clone), and any app via the share sheet. Target picked once per split (remembered).
12. **Posted marks:** tick + "Posted" label; tap to un-mark.
13. **Multiple splits:** list of splits in progress on Home; each keeps its own progress.
14. **Cleanup:** after last part posted → dialog "Delete the parts?" (Delete / Keep). Manual delete of any split.
15. **Reminders:** "Post next part" notification; Settings: Off / 30 min / 2 hours / next day.
16. **App lock:** fingerprint/device credential (BiometricPrompt), off by default.
17. **Settings:** theme (System/Light/Dark + Pure black), default part length, reminder timing, app lock, default WhatsApp target, storage used + "Delete all splits".
18. **About:** app name, version, Sushant Kumar · sushant.sare@gmail.com; hidden Diagnostics (tap version 5×).
19. **First launch:** launch animation + setup guide (what SplitOne does, the 3-step flow, notification permission as the one core permission).

### Later
- 1–2 s overlap between parts. Presets for Instagram Story, Facebook Story, YouTube Shorts.

### Out of scope
- Gallery saving, trimming, editing, smart cut points, in-app recording, history of past splits (beyond in-progress list), Hindi UI, clipboard features, accounts, ads.

## 3. Screen map
```
Launch animation → Setup guide (first install only) → Home
Home ─┬─ Pick video / Share-in → Split setup → Splitting (progress) → Split detail (parts list)
      ├─ Split card → Split detail ─┬─ Part preview (player)
      │                             ├─ Post next part → WhatsApp → back
      │                             └─ Share all (batches)
      └─ Settings ── About ── (Diagnostics, hidden)
```
Top-level destinations: Home, Settings (2) → NavigationSuiteScaffold (bottom bar on compact, rail on medium/expanded).

## 4. Screen specs
- **Home:** top bar (title, settings). Big "Pick a video" card (thumb zone). "In progress" list of split cards (thumbnail, video name, "3 of 7 posted", progress bar, "Post next" button). States: empty (illustration + "Pick a video to split"), splitting (live progress on card), error (failed split card with Retry).
- **Split setup:** video preview + name + duration; part length chips 90/60/30/Custom; custom slider 5–90 s; "Part number badge" switch (with "slower" note); "Post to" target selector; summary "7 parts · about 90 sec each"; primary "Split" button. States: unsupported file error, low storage sheet.
- **Splitting:** progress ring/bar, "Part 3 of 7", "Keep splitting in background" note; Cancel.
- **Split detail:** header (video name, N parts, posted count, progress); large "Post Part N" button; "Share all" button; parts list (thumbnail, Part N, mm:ss, posted tick toggle); overflow: delete split, change target. States: all posted (done banner + delete prompt).
- **Part preview:** full-screen player, part indicator "Part 2 of 7", next/prev, "Post this part".
- **Settings / About / Diagnostics:** as above.
- Permission denied (notifications): splitting still works; banner explains progress won't show.

## 5. Design system
Filled in by android-ui-designer → `design/DESIGN_SPEC.md`. Style: Warm ledger. App icon: `design/icon/app-icon.svg` (#32 timeline track + scissors). Pure black option required.

## 6. Adaptive layout plan
- Compact: bottom bar, single pane; landscape phone: setup screen two columns (preview | settings).
- Medium: nav rail; split detail with wider list.
- Expanded: rail; Home list-detail (splits list | selected split's parts + player); max content width 840dp for settings.
- Rotation keeps state (ViewModel + SavedStateHandle); splitting runs in WorkManager so rotation/kill never stops it. Keyboard: Space plays/pauses in preview, arrows next/prev part.

## 7. Quality standards
- TalkBack labels, 4.5:1 contrast, 48dp targets, 140%/200% font.
- Strings in resources (English).
- Data: video parts in app-private storage (filesDir/splits/<id>/); nothing leaves the phone except what he shares.
- Performance: cold start < 1.5 s; lossless split of a 10-min 1080p video in seconds.
- Reliability: plain-word errors with Retry; Room migrations planned.
- Testing: split 30 s / 10 min / 1 h videos; HEVC + H.264, portrait + landscape, no-audio video, MKV/3GP; post flow with WhatsApp/Business; kill app mid-split; phone/tablet/landscape; Android 17 + 16 emulators.
- Release: target SDK 36, versionCode scheme, signing in GitHub secrets.

## 8. Analytics & crash reporting
Default local crash handler + local usage counts; hidden Diagnostics (About → version ×5), export bug report. Nothing leaves the phone.

## 9. Technical plan
- Package: `com.sushant.splitone`; minSdk 26; Kotlin, Jetpack Compose, Material 3, MVVM.
- Dependency wiring: manual (Application class) — small app.
- Security level: MASVS L1; optional biometric lock.
- Room: `Split(id, sourceName, sourceUri, durationMs, partLengthS, badge, target, createdAt, state)`, `Part(id, splitId, index, path, startMs, durationMs, sizeBytes, posted, postedAt)`.
- Media: Media3 (ExoPlayer, Transformer); MediaExtractor/MediaMuxer remux for lossless cuts.
- Background: WorkManager foreground worker (dataSync/mediaProcessing type) for splitting; WorkManager for reminders.
- Permissions: POST_NOTIFICATIONS (core, asked in setup guide); Photo Picker needs no storage permission; USE_BIOMETRIC.
- Sharing: FileProvider URIs; WhatsApp packages com.whatsapp, com.whatsapp.w4b; clones via system chooser.

## 10. Fixed rules
Full-fledged app; About contact name + email only; no clipboard features; first-launch animation + setup guide on fresh installs only, no "What's new"; no privacy/offline claim lines outside permission screens; Pure black option.
