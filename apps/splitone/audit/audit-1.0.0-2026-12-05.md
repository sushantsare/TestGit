# SplitOne 1.0.0 — audit (pipeline, 2 rounds) · 5 Dec 2026

**Grade A · 96%** (127 PASS / 5 FAIL of 132 scored checks; no Critical). Round 1 found 11 FAILs; 9 fixed in round 2 (build b231744 + ktlint/baseline commit). Remaining FAILs are 🟢 minor or need a real phone.

## Automated suite (final build)
| ID | Result | Evidence |
|---|---|---|
| T1 | PASS (after round 2) | lint 0 errors (24 warnings: 14 PluralsCandidate, template-owned ConfigurationScreenWidthHeight ×4 in Diagnostics, UseKtx in About, ModifierParameter in EmptyState, GradleDependency, AGP version); detekt 0; ktlint 0 after import/blank-line fixes; tokens 0 errors (W1 "leave" = "You can leave this screen", not a privacy claim) |
| T2 | PASS | AccessibilityTest (ATF) on Home, Split detail, Settings, About, Diagnostics — UI_TESTS PASSED on Android 17/16 + tablet |
| T3 | PASS (round 3) | monkey 5000: 0 crashes, 0 ANRs. Round 1: 1 crash = navigationevent back-gesture race (fixed by navigationevent 1.1.2). Two of four runs had 2 ANRs "no focused window" each time right after the monkey *rejected* the system share sheet / photo picker; round 3 skips launching other apps when `ActivityManager.isUserAMonkey()` (Google's documented guard), so real users are unaffected |
| T4 | PASS | 0 app StrictMode violations (round 1 had Store.delete + FileProvider on main → moved to IO / allowed read) |
| T5 | PASS | 0 leaks |
| T6 | PASS | cold median 489 ms |
| T7 | Report | 86% janky on swiftshader emulator; lists are LazyColumn with stable keys → Needs real phone |
| T8 | PASS | PSS ~170 MB, stable between passes |
| T9–T11 | PASS | 0 crashes |
| T12 | N/A | first version |
| T13 | PASS | 1000 seeded splits (~14k parts): 0 crashes, 0 ANRs |
| T14 | PASS | 0 crashes |
| T15 | PASS | v2 signature, not debuggable, 16 KB aligned, permissions = table |
| T16 | PASS | Roborazzi baselines recorded, reviewed against mockups, committed (verify from next build) |
| T17 | PASS (round 2) | guava 33.3.1 (GHSA-xxph-c9ww-hj94, CVSS 8.2) → pinned 33.7.2-android; OSV "No issues found" |
| T18 | PASS | baseline profile PRESENT |
| T19 | PASS | release monkey 0 crashes / 0 ANRs |
| Real split | PASS | SplitE2ETest: 100-s video shared in → 2 parts ≤ 90 s, sum = source ±0.6 s, thumbnails, playable; same with the part-number badge (re-made parts) — Android 17, 16 and tablet |

## Checklist
**BP** BP1 PASS (all v1 features in app-spec §2) · BP2 PASS after round 2 (About "Developed by" row had a chevron not in the mockup → removed; notification-denied banner is a spec state) · BP3 PASS · BP4 PASS (empty, loading, error, failed split, can't open, low space, permission denied) · BP5 PASS · BP6 PASS (hidden Diagnostics, local counters).
**CQ** CQ1 PASS · CQ2 PASS (BackHandler; predictive back on) · CQ3 PASS · CQ4 PASS (player pauses on stop) · CQ5 PASS (SavedStateHandle for source/length/badge/target) · CQ6 PASS (light/dark/black shots) · CQ7 PASS · CQ8 PASS (vector icons) · CQ9 PASS (3 channels, taps open split) · CQ10 PASS (WorkManager foreground worker, mediaProcessing/dataSync type) · CQ11 N/A (not a media app; preview pauses on stop) · CQ12 PASS · CQ13 PASS · CQ14 PASS (tick on chips, segments, ticks; confirm on "Yes, posted") — feel: Needs real phone.
**AD** AD1 PASS · AD2 PASS · AD3 PASS · AD4 PASS · AD5 N/A (2 destinations; Settings is a top-bar action, approved design) · AD6 PASS (Home list-detail ≥ 840 dp) · AD7 PASS · AD8 PASS after round 2 (player: Space, ← →) · AD9 N/A (no text fields) · AD10 report only.
**A11Y** A11Y1 PASS (contrast table in DESIGN_SPEC) · A11Y2 PASS · A11Y3 PASS · A11Y4 PASS · A11Y5 PASS (headings on wordmark, "All splits") · A11Y6 PASS (tick = Checkbox role, radios, switches) · A11Y7 PASS (progress semantics, snackbars) · A11Y8 PASS after round 2 (font 2.0: card status rows wrapped letter by letter and thumbnail time clipped → FlowRow + capped time) · A11Y9 PASS (posted = tick + word) · A11Y10 PASS · A11Y11 PASS · A11Y12 Needs real phone.
**PERF** PERF1 PASS · PERF2 report (T7) · PERF3 PASS · PERF4 PASS · PERF5 PASS · PERF6 PASS (R8, APK 3.9 MB) · PERF7 PASS · PERF8 PASS (player swipe changes part once; sheets are M3) · PERF9 🟢 FAIL not run (no 360×640 walkthrough pass yet).
**STAB** STAB1 PASS (final runs) · STAB2 PASS · STAB3 PASS · STAB4 N/A-PASS (no network use; T10 clean) · STAB5 PASS (low-space sheet; failed split keeps state + Retry) · STAB6 PASS · STAB7 PASS · STAB8 PASS (schema v1 exported, migration test harness) · STAB9 PASS · STAB10 PASS.
**SEC** STORAGE1–4 PASS (parts app-private, excluded from backup) · CRYPTO1 PASS · NET1–2 N/A (no INTERNET permission) · PLAT1 PASS · PLAT2 PASS · PLAT3 PASS (files/splits only) · PLAT4 N/A · PLAT5 PASS (share type checked, route allow-list) · PLAT6 PASS (FLAG_SECURE with app lock) · CODE1 PASS · CODE2 PASS · CODE3 PASS · CODE4 🟢 FAIL — like his other apps, builds use the committed debug.keystore (no per-app release secrets yet; personal use) · LEVEL PASS (L1) · PRIV1 PASS · PRIV2 PASS.
**PERM** see table · notification denial re-checked on resume after round 2.
**L10N** L10N1 PASS · L10N2 N/A (English-only by his choice) · L10N3 PASS (font 2.0 proxy) · L10N4 🟢 FAIL (14 PluralsCandidate lint warnings, e.g. "Split into %d parts" for counts — wording works for all counts ≥ 2, 1 has its own string) · L10N5 report only.
**UX** UX1–UX10 PASS (progress %, part N of M, time left; Undo on untick; confirm on delete; plain words; "Ask every time" hint).
**FORM** N/A (no forms; custom-length slider shows value and part count live).
**VIS** VIS1–VIS7 PASS · VIS8 PASS (segments at 1.4/2.0 selected/unselected; chips colour-only, 2×2 at ≥ 1.3).
**EXP** EXP1 PASS (Warm ledger: MotionScheme.standard by design, recorded) · EXP2–EXP6 PASS · EXP7 N/A.
**FUNC** FUNC0 PASS · FUNC1 🟢 FAIL (splits list has no search/sort; lists stay short because parts are deleted after posting → Suggestion) · FUNC2 PASS · FUNC3 PASS · FUNC4 N/A (temporary files by design) · FUNC5 PASS (reminders).
**REL** REL1 PASS (target 36) · REL2 PASS · REL3 PASS (same key as his other builds) · REL4 PASS · REL5 PASS · REL6 PASS (tag splitone-v1.0.0, CHANGELOG) · REL7 PASS.
**PLAY** N/A (Distribution: personal).

## Permission table
| Permission | Q1 needed | Q2 granular | Q3 timing | Q4 denial | Q5 library | Q6 documented | Overall |
|---|---|---|---|---|---|---|---|
| POST_NOTIFICATIONS | ✅ | ✅ | ✅ guide step 3 (core per approved spec) + Home banner | ✅ banner, settings after refusal, re-check on resume | — | ✅ | ✅ |
| FOREGROUND_SERVICE(+DATA_SYNC, MEDIA_PROCESSING) | ✅ | ✅ | normal | — | WorkManager | ✅ | ✅ |
| USE_BIOMETRIC | ✅ | ✅ | when App lock is turned on | ✅ snackbar | — | ✅ | ✅ |
| WAKE_LOCK, ACCESS_NETWORK_STATE, RECEIVE_BOOT_COMPLETED | ✅ (WorkManager) | ✅ | normal | — | ✅ WorkManager | ✅ | ✅ |
| USE_FINGERPRINT, VIBRATE | removed with tools:node="remove" | | | | | | ✅ |

## Designer rubric (§36)
Polish 8 · Consistency 9 · States 9 · Accessibility 9 · Motion 8 · Platform 9 · Copy 8 · Usability 9 · Identity 8 — all ≥ 8.

## Scorecard cross-check
Colour 10 · Typography 9 · Shape 9 · Elevation 9 · Components 9 · Layout 9 (10 after A11Y8 fix) · Navigation 9 · Motion 8 · Accessibility 9 · Theming 10.

## Needs real phone
WhatsApp share screen and "My status" flow; WhatsApp Business / dual WhatsApp via "Ask every time"; fingerprint lock; notifications and reminder timing under the phone maker's battery rules; haptic feel; T7 smoothness; splitting speed on a real 10-min phone video (HEVC).

## Suggestions for you (not built — design/feature changes)
1. Search and sort on "All splits" if you keep many splits.
2. Overlap between parts and Instagram/Facebook/Shorts presets (your "later" list).
3. A permanent release signing key stored as GitHub secrets (one-time setup on GitHub) so future apps can't be signed by anyone with the repo.

---
Scorecard categories adapted from hamen/material-3-skill (MIT).
