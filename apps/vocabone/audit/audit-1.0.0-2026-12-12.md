# VocabOne (com.sushant.vocabone) — independent audit, round 3 (final)

- Source: branch `build/vocabone/v1` @ **1d91836** (`git log 726ea7a..HEAD`: 18 commits, 19 files, +503/−82). Evidence: `/home/claude/result-r3/` (SOURCE_SHA 1d91836): CHECKS, UNIT, UI phone API 37/36, tablet and E2E all PASSED; the walkthrough logged 0 PROBLEM lines on all three devices; e2e `T9 form_restored`, `T10 offline_autofill` and `notif_blocked_state` passed.
- Standard: android-app-improver audit checklist v15 + FUNC0b override (≥5-sided shapes, Circle last) + owner's standing rules. M3E catalog §41.0/G1/G2.3/G2.7/G2.8/G3.1/G5.2/G5.3/G5.5/G6.7/G7.
- Owner approvals applied this round: backup contents chosen by Settings switches, custom negative marking, setupDone/reminderOn kept out of Google backups.
- Earlier reports: `audit-report.md` (round 1), `audit-report-round2.md`.

## Result

| | R1 | R2 | **R3 (final)** |
|---|---|---|---|
| Grade | C | C | **C**: capped by 1 🔴 (regression rule). Without it: B (90.2 %, no Critical) |
| Overall (T-suite included) | 74.0 % | 85.0 % | **156/173 = 90.2 %** |
| Checklist only | 74.2 % | 85.2 % | 139/155 = 89.7 % |
| AI Slop Score | 81 % (B) | 81 % (B) | **13/16 = 81 % (B)** |
| FAILs | 45 | 26 | **17 (🔴 1 · 🟠 0 · 🟢 16)** |

**Regressions (PASS→FAIL): 1.** FORM4 is a new bug brought in by the custom negative marking fix. The fraction field (`FractionDialog`, `QuizSetupScreen.kt:259`) uses `KeyboardType.Number`, and Gboard's number pad has **no "/" key** (screenshot `033_exam_custom_negative.png`: keys are 0–9, "-", space, ",", "."). The input filter also drops everything except digits and "/". So on a phone the user can't type "1/2", and Done stays disabled. The walkthrough doesn't catch it because `performTextInput("1/2")` bypasses the keyboard. Under the skill's rule, any PASS→FAIL is automatically 🔴 Critical. The fix is one line.

**T8 watch from round 2 is cleared:** PSS 223.4 → 189.5 MB after the navigation loop (it went down).

### Section scores
| Section | PASS/judged | % |
|---|---|---|
| T-suite | 17/18 | 94 |
| BP | 4/6 | 67 |
| CQ | 13/13 | 100 |
| AD | 7/8 | 88 |
| A11Y | 11/12 | 92 |
| PERF | 6/8 | 75 |
| STAB | 9/10 | 90 |
| SEC | 18/18 | 100 |
| PERM | 7/7 | 100 |
| L10N | 4/4 | 100 |
| UX | 11/11 | 100 |
| FORM | 4/5 | 80 |
| VIS | 6/8 | 75 |
| EXP | 12/15 | 80 |
| FUNC | 8/8 | 100 |
| SLOP | 13/16 | 81 |
| REL | 6/6 | 100 |
| PLAY | N/A (personal) | — |

---

## 1. Re-check of round-3 fixes

| ID | R2 | R3 | Evidence |
|---|---|---|---|
| SEC-STORAGE3 | FAIL | **PASS** | `Settings.kt`: `setupDone`, `reminderOn` read/written in `deviceStateStore` (`device_state.preferences_pb`, excluded in `backup_rules.xml` and `data_extraction_rules.xml`); keys unchanged. Note: there is no migration from the old store, so a phone that had a test build installed will show the guide once more. v1.0.0 hasn't shipped, so this is acceptable |
| BP1 custom negative | FAIL | logic fixed, input broken | `NegMark` (−num/den, rounds to 0.01, results store "num/den", `decode()` still reads OFF/QUARTER/THIRD), `Negative.CUSTOM`, `examCustomNum/Den` keys, Settings shows "25 questions · −1/2". Screenshot 036 shows "−5/25, After −1/2 negative marking, 20 (−10) Wrong". **But** the dialog can't be filled from the on-screen keyboard → FORM4 🔴 |
| FUNC4 | FAIL | **PASS** | Backup v2 (`Backup.version = 2`, optional `mistakes`, `results`; v1 files decode because the new lists default to empty); Settings → Backup "Include mistakes list" / "Include test history" switches feed `exportJson(withMistakes, withHistory)` (`AppVm.export`); Merge unites meanings/terms for existing words (`mergeMeaning`); results de-duplicated by `takenAt`, mistakes only added if absent |
| BP1 suggestions ready | FAIL | **PASS** (part of BP1) | `WordVm.suggestionsReady` → tonal "Suggestions ready · review" button (015) → editor opens the sheet (016); `dismissSuggestions()` now calls `clearPending` (fixes the round-2 sticky "Details pending" side effect) |
| FORM5 | FAIL | **PASS** | blank Save → `wordFocus.requestFocus()`; the error has a live region (012) |
| L10N1 | FAIL | **PASS** | `duration_min_s`, `step_of` strings; the remaining code-built texts are numeric only ("−1/2", "2 / 3" dots) |
| BP2 (part) | FAIL | still FAIL | flashcard back lists every meaning, numbered (026); exam score shown as "/total" in Recent tests (040); Wrong tile shows marks cut "20 (−10)" (036). Still open: quiz explanation line (mockup 08), exam timer last-10-s pulse |
| UX1 | FAIL | **PASS** | empty mistakes/due list → `NotEnough` with `no_mistakes_to_practise` / `nothing_due_quiz` (no silent fallback to all words). The text-selection auto-start still reports only Offline; the not-found/error path is now judged minor and covered by the editor's own Auto-fill button. Recorded, not scored |
| CQ9a | FAIL | **PASS** | Settings "Reminder sound and style" → `ACTION_CHANNEL_NOTIFICATION_SETTINGS` + `EXTRA_CHANNEL_ID=daily_revision` (041), no chevron (opens system settings) |
| T9 | FAIL | **PASS** | e2e `T9 form_restored=PASSED`; `T9_form_after_process_death.png` shows "Zzform / kept meaning" restored in Add word |
| T10 | FAIL | **PASS** | e2e `T10 offline_autofill=PASSED`; `T10_autofill_offline.png` snackbar "Saved. Details will be fetched when you're online." |
| CQ5 | FAIL | **PASS** | `QuizSetupScreen` `rememberSaveable(stateSaver = QuizPrefsSaver / ExamPrefsSaver)` (listSaver incl. custom fraction) |
| AD6 | FAIL | **PASS** | `WordsScreen`: at ≥840dp, Row(list pane `listPaneWidth` 440dp · VerticalDivider · detail pane with `WordDetailScreen(viewModel(key="pane_word_$id", extras id))`), "Pick a word" empty state, `BackHandler` clears the selection, delete in the pane clears the selection; `page("home")` no longer capped at 600 on wide. Tablet 017 (empty detail) / 019 (Fair in the pane) / 050 (Undo snackbar) |
| Extra: deleted word page | — | PASS | `WordDetailScreen` leaves when its word turns null after being seen; delete goes back first, then shows Undo, then deletes in `appScope` (phone 050 shows the Words list with "'Fair' deleted · Undo") |

## 2. Automated suite (final)
| ID | Verdict | Evidence |
|---|---|---|
| T1 | PASS | lint 0 errors, 79 warnings listed with IDs (UnusedResources 49, ConfigurationScreenWidthHeight 9, PluralsCandidate 5 (not real plurals), LocalContextResourcesRead 4, others ≤3); detekt 0, ktlint 0; tokens 0 errors (6 W1 = the word "leave(s)") |
| T2 | PASS | AccessibilityTest (ATF) 8 routes × light/dark on API 37/36/tablet, UI_TESTS PASSED |
| T3 | PASS | crashes 0, ANRs 0 |
| T4 | PASS | app_violations 0 |
| T5 | PASS | app_leaks 0 |
| T6 | PASS | release cold median 571 ms (546/597); range 496–715 |
| T7 | PASS (report) | 50 frames, 100 % janky on the swiftshader emulator; no code cause (keyed LazyColumn). Real GPU → Needs real phone |
| T8 | PASS | PSS 223.4 → 189.5 MB |
| T9 | PASS | form_restored |
| T10 | PASS | offline_autofill, crashes 0 |
| T11 | PASS | crashes 0 (delivery → Needs real phone) |
| T12 | N/A | first version |
| T13 | PASS | 5,000 words, crashes 0 |
| T14 | PASS | crashes 0 |
| T15 | PASS | v2 signature, permissions = table, 16 KB aligned |
| T16 | **FAIL 🟢** | Roborazzi RECORDED: still only Words + segment rows (`ScreenshotTest.kt`) |
| T17 | PASS | gradle.lockfile, 160 packages, "No issues found" |
| T18 | PASS | baseline profile PRESENT |
| T19 | PASS | release crashes 0, ANRs 0 |

## 3. Granular checklist (final verdicts)

**BP:** BP1 **FAIL 🟢**: quiz has no flag (mark for review, mockup 08) and the word page has no mistakes badge (everything else in BP1 is fixed: shared-synonym answers, rounding, saved-word chips, pending kept/cleared, suggestions ready, custom negative logic). · BP2 **FAIL 🟢**: quiz feedback is "Answer: x" instead of the mockup's explanation line; no exam-timer last-10-s pulse (the other R1 items are fixed). · BP3 PASS · BP4 PASS (Turn-on state, e2e) · BP5 PASS (tokens 0 errors) · BP6 PASS.

**CQ:** CQ1 PASS · CQ2 PASS (BackHandler, predictive back on, discard dialog, pane back clears selection) · CQ3 PASS · CQ4 Needs real phone · CQ5 PASS · CQ6 PASS · CQ7 PASS · CQ8 PASS · CQ9 PASS · CQ9a PASS · CQ9b N/A · CQ10 PASS · CQ11 N/A · CQ12 PASS · CQ13 PASS (two DataStore files, one instance each, no SharedPreferences) · CQ14 PASS (feel → real phone).

**AD:** AD1 PASS (phone portrait lock only below sw600, owner's choice; lint SourceLockedOrientationActivity noted) · AD2 PASS · AD3 PASS · AD4 Needs real phone · AD5 PASS (ShortNavigationBar / WideNavigationRail) · AD6 PASS · AD7 PASS (600dp cap; Words full width for list-detail) · AD8 **FAIL 🟢**: no Ctrl+N / Ctrl+F / 1–4 keys · AD9 PASS · AD10 N/A.

**A11Y:** A11Y1 PASS · A11Y2 **FAIL 🟢**: editor × boxes, auto-fill PickChips and "+ Add" chips are 32dp but tappable (linked relation chips are fixed at 48dp) · A11Y3 PASS · A11Y4 PASS · A11Y5 PASS · A11Y6 PASS · A11Y7 PASS · A11Y8 PASS (font 2.0 shots 058–064; Progress fits) · A11Y9 PASS · A11Y10 PASS · A11Y11 PASS · A11Y12 Needs real phone · A11Y13 PASS.

**PERF:** PERF1 PASS · PERF2 PASS · PERF3 PASS · PERF4 PASS · PERF5 PASS · PERF6 **FAIL 🟢**: material-icons-extended shipped; lint lists 49 UnusedResources; dead `IconBadge`/`SwitchRow`/`ScreenColumn` · PERF7 PASS · PERF8 Needs real phone · PERF9 **FAIL 🟢**: no 360×640dp budget-screen run.

**STAB:** STAB1–9 PASS (STAB4 now backed by T10) · STAB10 **FAIL 🟢**: no hostile-user ("Don't keep activities") pass.

**SEC:** all 18 judged PASS (STORAGE1–4, CRYPTO1, NET1–2, PLAT1–3, PLAT5, CODE1–4, LEVEL, PRIV1, PRIV2); PLAT4/PLAT6 N/A.

**PERM:** see table below; 7/7 ✅.

**L10N:** L10N1 PASS · L10N2 PASS · L10N3 PASS · L10N4 PASS · L10N5 N/A.

**UX:** UX1–UX11 PASS (UX5 confirm dialog, UX9 export message, UX3 × only, UX4 noRepeat, UX1 empty-list message).

**FORM:** FORM1 PASS · FORM2 PASS · FORM3 PASS · **FORM4 FAIL 🔴 (regression)**: custom-negative fraction field uses the number pad, which has no "/" key → can't be filled; fix: `KeyboardType.Ascii` (or Text) in `FractionDialog`, or two number fields "cut __ out of __" (`QuizSetupScreen.kt:259`), plus a walkthrough step that types through the IME · FORM5 PASS · FORM6 N/A.

**VIS:** VIS1–4 PASS · VIS5 **FAIL 🟢**: Words ⋮ = Mistakes list / Backup (spec: Export words / Import words / Settings) · VIS6 PASS · VIS7 PASS · VIS8 **FAIL 🟢**: symmetry shots cover only the theme row (the connected groups themselves look symmetric, no checkmarks).

**EXP:** EXP1–6 PASS · EXP7 **FAIL 🟢**: search still a Surface pill + separate route; the design names SearchBar/ExpandedFullScreenSearchBar; no fallback recorded · EXP8 PASS · EXP9 **FAIL 🟢**: Material Icons mixed with Material Symbols; whole library bundled · EXP10 **FAIL 🟢**: no container transform into Search · EXP11–15 PASS.

**FUNC:** FUNC0 PASS · FUNC0b PASS (Pentagon → Cookie6Sided → Cookie7Sided → Sunny → Cookie9Sided → SoftBurst → Circle + tick, Morph, 360° per step, reverses on Back, none under reduced motion) · FUNC0c N/A · FUNC1–6 PASS · FUNC7 N/A.

**SLOP:** SLOP1 PASS · SLOP2 PASS · SLOP3 **FAIL 🟢** (mixed icon families) · SLOP4 **FAIL 🟢** (tinted icon circles on Practice/guide, approved design) · SLOP5–7 PASS · SLOP8 **FAIL 🟢** (Settings Daily goal / Reminder time chevrons open dialogs, as drawn in mockup 16; About fixed) · SLOP9–16 PASS.

**REL:** REL1–5, REL7 PASS (About = "Developed by Sushant Kumar" + sushant.sare@gmail.com only; no privacy/offline claims) · REL6 N/A until delivery tag.

### Owner's standing rules
About name + email only ✅ · no clipboard ✅ · no privacy/offline claims ✅ · zero deprecated Compose/Material elements ✅ (connected ButtonGroup, ShortNavigationBar, WideNavigationRail; build.log has no androidx.compose deprecation warnings) · Pure black switch in dark mode ✅ · first-launch animation + guide on fresh install only, no show-again, no What's new ✅ · hidden Diagnostics via 5 taps, not reachable from outside in release ✅ · every snackbar swipeable ✅ · no Toasts ✅ · no exam names anywhere ✅ · equal side padding in selected chips/segments ✅ (evidence partial, VIS8) · pull-to-refresh N/A · Next-button shapes ✅.

---

## 4. Permission table (merged manifest, T15)
| Permission | Q1 needed | Q2 granular | Q3 timing | Q4 denial | Q5 library | Q6 documented | Overall |
|---|---|---|---|---|---|---|---|
| INTERNET | ✅ auto-fill | ✅ | ✅ normal | ✅ offline path (T10) | ✅ | ✅ | ✅ |
| POST_NOTIFICATIONS | ✅ reminder | ✅ | ✅ only on the user's tap (guide reminder page / Reminder switch) | ✅ message, "Open settings" on permanent denial, resume re-check, "Turn on" state, `areNotificationsEnabled` | ✅ | ✅ | ✅ |
| ACCESS_NETWORK_STATE | ✅ WorkManager network constraint | ✅ | ✅ | — | ✅ used | ✅ | ✅ |
| WAKE_LOCK / RECEIVE_BOOT_COMPLETED | ✅ WorkManager | ✅ | ✅ | — | ✅ used | ✅ | ✅ |
| DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION | ✅ AndroidX internal | ✅ | — | — | ✅ | ✅ | ✅ |
| FOREGROUND_SERVICE | removed (`tools:node="remove"`) | | | | | | ✅ |
| VIBRATE | removed | | | | | | ✅ |

## 5. Data inventory
| Data | Where | Leaves the phone? |
|---|---|---|
| Words, meanings, synonyms/antonyms, revision schedule | Room `vocabone.db` (private; Android backup on) | Only via the user's own backup file (SAF) |
| Mistakes list, quiz/exam results, daily log | Room | In the backup file only if its switch is on (daily log always) |
| Pending auto-fill suggestions | Room `pending_suggestions` | No |
| Settings (theme, goal, reminder time, quiz/exam defaults, backup switches), recent searches | DataStore `settings` (Android backup on) | Google backup only |
| setupDone, reminderOn | DataStore `device_state` | No (excluded from cloud backup and device transfer) |
| Crash log, usage counters | files `crash.log`, `counters.txt` (excluded from backup) | Only when the user shares a bug report |
| Typed word for auto-fill | — | Yes: HTTPS to api.dictionaryapi.dev and api.datamuse.com (only the word) |

## 6. UX11 Trunk Test
| Entry / screen | How opened | Q1 | Q2 | Q3 | Q4 | Verdict |
|---|---|---|---|---|---|---|
| Words (root) | launcher (017) | ✅ | ✅ | ✅ bar | root | PASS |
| Words (tablet list-detail) | tablet 017/019 | ✅ | ✅ "Pick a word" / word page in pane | ✅ rail | ✅ ← clears selection | PASS |
| Practice / Progress / Settings (roots) | tabs (024/040/041) | ✅ | ✅ | ✅ | root | PASS |
| Search | 021–023 | — | ✅ | ✅ | ✅ ← | PASS |
| Word page | 019, 015 | — | ✅ word title | ✅ | ✅ ← | PASS |
| Add/Edit word | 011/020 | — | ✅ | ✅ | ✅ × + discard | PASS |
| Quiz / Exam / Result | 029/034/036 | — | ✅ | ✅ | ✅ × + leave dialog | PASS |
| Flashcard | 025 | — | ✅ "1 / 11 due" | ✅ | ✅ × | PASS |
| Mistakes | 038 | — | ✅ | ✅ | ✅ ← | PASS |
| About from outside (deep link) | `--es route about` (065) | ✅ | ✅ | ✅ | ✅ ← | PASS |
| After process death mid-form (T9) | `T9_form_after_process_death.png` | ✅ | ✅ Add word with text kept | ✅ | ✅ × | PASS |
| Text selection "Add to VocabOne" | PROCESS_TEXT (no screenshot) | ⚠ | ✅ | ⚠ | ⚠ Save lands on VocabOne's Words, not the source app | PARTIAL (Needs real phone) |
| Notification tap | → Practice (no screenshot) | ✅ | ✅ | ✅ | ✅ | PARTIAL (no evidence) |

## 7. Design rubric (android-ui-designer §36)
| Axis | R1 | R3 | Note |
|---|---|---|---|
| Polish | 7 | 8 | connected groups, M3E nav, fits at 2.0 |
| Consistency | 7 | 7 🟠 | two icon families (EXP9) |
| States | 7 | 8 | search no-match, blocked reminder, empty quiz lists, pick-a-word pane |
| Accessibility | 7 | 7 🟠 | 32dp editor/pick chips (A11Y2) |
| Motion | 8 | 8 | no search container transform |
| Platform | 6 | 8 | list-detail, short bar, wide rail, channel settings |
| Copy | 8 | 8 | plurals and strings done |
| Usability | 7 | 7 🟠 | custom fraction can't be typed (FORM4) |
| Identity | 8 | 8 | teal scheme, relation chips, Roboto Flex, book_5 |

## 8. Scorecard categories (adapted from hamen/material-3-skill)
| Category | R1 | R3 |
|---|---|---|
| Colour | 9 | 9 |
| Typography | 8 | 8 |
| Shape | 8 | 8 |
| Elevation | 8 | 8 |
| Components | 5 | 8 |
| Layout | 7 | 8 |
| Navigation | 6 | 8 |
| Motion | 8 | 8 |
| Accessibility | 7 | 8 |
| Theming | 9 | 9 |

## 9. Remaining FAILs (17)
| # | ID | Sev | Screen/element → problem | Fix | Mark |
|---|---|---|---|---|---|
| 1 | FORM4 | 🔴 (regression) | Exam setup → Custom negative dialog: number pad has no "/", so "1/2" can't be typed and Done stays disabled | `KeyboardType.Ascii` in `FractionDialog` (`QuizSetupScreen.kt:259`), or two number fields; walkthrough types through the IME | DESIGN-SAFE |
| 2 | BP1 | 🟢 | Quiz header has no flag; word page has no mistakes badge | flag IconButton + flagged set in `QuizUi`; badge from `study.mistake(id)` | DESIGN-SAFE |
| 3 | BP2 | 🟢 | Quiz feedback "Answer: x" instead of the explanation line; no exam-timer last-10-s pulse | mockup 08 line; alpha pulse when `secondsLeft ≤ 10 && !reduced` | DESIGN-SAFE |
| 4 | AD8 | 🟢 | No keyboard shortcuts | root `onPreviewKeyEvent` Ctrl+N/Ctrl+F; quiz keys 1–4 | DESIGN-SAFE |
| 5 | A11Y2 | 🟢 | Editor ×, PickChip, "+ Add" chip are 32dp but tappable | `minimumInteractiveComponentSize()` (`EditWordScreen.kt`) | DESIGN-SAFE |
| 6 | PERF6 | 🟢 | icons-extended library; 49 unused resources; dead composables | remove (with EXP9) | DESIGN-SAFE |
| 7 | PERF9 | 🟢 | No 360×640dp run | add `wm size 1080x1920 / density 480` pass | DESIGN-SAFE |
| 8 | STAB10 | 🟢 | No hostile-user run | `always_finish_activities 1` pass | DESIGN-SAFE |
| 9 | VIS5 | 🟢 | Words ⋮ menu differs from spec | Export words / Import words / Settings (`WordsScreen.SearchPill`) | DESIGN-SAFE |
| 10 | VIS8 | 🟢 | Symmetry evidence only for the theme row | shots of every tight control at 1.4/2.0 | DESIGN-SAFE |
| 11 | EXP7 | 🟢 | Search pill not the named SearchBar; fallback not recorded | M3E SearchBar, or record the fallback in NOTES | DESIGN-SAFE |
| 12 | EXP9 | 🟢 | Material Icons mixed with Material Symbols | Rounded Symbol drawables; drop the library | DESIGN-SAFE |
| 13 | EXP10 | 🟢 | Route fade into Search, no container transform | SearchBar expanded view / shared bounds | DESIGN-SAFE |
| 14 | T16 | 🟢 | Roborazzi only Words + segments | add screens/components | DESIGN-SAFE |
| 15 | SLOP3 | 🟢 | Mixed icon families | = EXP9 | DESIGN-SAFE |
| 16 | SLOP4 | 🟢 | Tinted icon circles on Practice/guide rows (approved §5.6) | plain icons | DESIGN-CHANGE |
| 17 | SLOP8 | 🟢 | Settings Daily goal / Reminder time chevrons open dialogs (mockup 16) | drop those chevrons | DESIGN-CHANGE |

## 10. Needs real phone (not counted as PASS)
CQ4 lock/unlock during the exam timer · CQ2 predictive back with 3-button navigation · CQ14 haptic feel · A11Y12 TalkBack speech (incl. the new live regions) · AD4 hardware keyboard/mouse · PERF8 flashcard swipe feel · T7 real-GPU jank · reminder firing at the chosen time under Doze/OEM battery savers · "Add to VocabOne" from Chrome/PDF/Telegram and the return to the source app · live auto-fill results from the APIs · notification tap → Practice · "Open settings" after a real permanent denial · typing the custom fraction on the phone's own keyboard (confirms FORM4 and its fix) · restoring a Google backup on a new phone (guide shows again, reminder off).

---
Scorecard categories adapted from hamen/material-3-skill (MIT). SLOP and UX11 adapted from draftbit/mobile-taste-skill (MIT).
