# VocabOne (com.sushant.vocabone) — independent audit, round 2 (re-audit)

- Source: branch `build/vocabone/v1` HEAD 726ea7a (= 4ce4886 + ktlint formatting). Fix commits reviewed: `git log 79f82ed..HEAD` (25 commits, 25 files, +447/−140).
- Evidence: `/home/claude/result-r2/` (build of 4ce4886): UNIT, UI phone (API 37), API 36, tablet, E2E all PASSED, walkthrough logged **0 PROBLEM lines** on all three devices; CHECKS failed only on 2 ktlint `multiline-if-else` hits at `AppRoot.kt:204`, which are braced in HEAD (verified in source).
- Standard and rules as in round 1 (`audit-report.md`). Every round-1 FAIL was re-checked, and so was every other item in the same sections (side effects).

## Result

| | Round 1 | Round 2 |
|---|---|---|
| **Grade** | C | **C** (no 🔴). It misses B by 0.03 points; the 3 open pipeline T-items decide it |
| **Overall (T-suite included)** | 128/173 = 74.0 % | **147/173 = 85.0 % (84.97)** |
| Checklist only (no T-suite) | 115/155 = 74.2 % | 132/155 = 85.2 % |
| **AI Slop Score** | 13/16 = 81 % (B) | **13/16 = 81 % (B)** (SLOP8 still open: the About part is fixed, but the Settings dialog rows still have chevrons) |
| FAILs | 45 (🟠13 · 🟢32) | **26 (🟠 4 · 🟢 22)** |
| Regressions (PASS→FAIL) | — | **None** (see the T8 watch note) |

### Section scores (round 2)
T-suite 15/18 (83) · BP 4/6 (67) · CQ 11/13 (85) · AD 6/8 (75) · A11Y 11/12 (92) · PERF 6/8 (75) · STAB 9/10 (90) · SEC 17/18 (94) · PERM 7/7 (100) · L10N 3/4 (75) · UX 10/11 (91) · FORM 4/5 (80) · VIS 6/8 (75) · EXP 12/15 (80) · FUNC 7/8 (88) · SLOP 13/16 (81) · REL 6/6 (100) · PLAY N/A.

---

## 1. Re-check of the items fixed this round

| ID | R1 | R2 | Evidence |
|---|---|---|---|
| EXP8 | FAIL | **PASS** | `Common.kt` SegmentRow is now a connected group: `ToggleButton` + `ButtonGroupDefaults.connectedLeading/Middle/TrailingButtonShapes`, `ConnectedSpaceBetween`, equal `weight(1f)`, symmetric `contentPadding`, no checkmark. `ShortNavigationBar`/`ShortNavigationBarItem` and `WideNavigationRail(railExpanded=false)` are in `AppRoot.kt`. `build.log` has no androidx.compose deprecation warning (only 3 Gradle-DSL ones). Screenshots 026/030/038/005/060 show the connected group; tablet shows the wide rail |
| BP1 (shared synonym) | FAIL | fixed | `Logic.kt` `relSyn`/`relAnt` + `alsoRight()` remove every option that is also correct across all saved words; `LogicTest` adds cases; screenshot 028 ("Just" → Fair / Unjust trap / Misfortune / Equivocal) |
| BP1 (−1/3 rounding) | FAIL | fixed | `netX100 = correct*100 − (wrong*100*num + den/2)/den`: 2 wrong at −1/3 now costs 0.67 and 1 wrong costs 0.33 (checked by hand) |
| BP1 (saved-word chips) | FAIL | fixed | `WordVm.linked` + `RelationChip(onOpen)` with a chevron and `minimumInteractiveComponentSize`; screenshot 017 shows "just ›"; the walkthrough asserts `chip_open_just` opens the word |
| BP1 (pending kept on re-save) | FAIL | fixed, with a side effect | `Repo.save` uses `pending \|\| old.pendingAutofill`, and the walkthrough asserts it. **Side effect (new 🟢):** a normal save can no longer clear the flag. "Details pending" now stays (and hides the row's chips) until the user taps "Add N selected". Cancelling or dismissing the sheet (`dismissSuggestions`) leaves it pending forever, and the sheet comes back on every edit |
| FUNC2 | FAIL | **PASS** | `SearchVm.init` uses `combine(query, scope).debounce().collectLatest(run)`. Screenshots 019 ("1 match · Synonym match: plentiful"), 020 (Antonyms → "No match for 'plenti'" + Add), 021 ("zxqv" → no match); the walkthrough asserts all three |
| UX5 | FAIL | **PASS** | Confirm dialog "Clear the mistakes list?" (036); the walkthrough asserts the list survives Cancel |
| FORM3 | FAIL | **PASS** | `EditVm.typing` (SavedStateHandle) + `flushTyping()` before every save, including the offline save; `original` persisted; `dirty` counts unconfirmed text. The walkthrough types "scarce" without confirming, saves, and asserts it was kept (013 → 015 shows the scarce chip). Edge note (not scored): typing keys are per meaning index, so deleting an earlier meaning moves unconfirmed text onto the next meaning |
| A11Y8 / EXP15 | FAIL | **PASS** | `StatTiles` and the goal ring use FitText; at font 2.0 (057) "Due today" is whole and "37/20" sits inside the ring |
| BP4 | FAIL | **PASS** | Settings reminder row shows "Notifications are off for VocabOne, so the reminder can't show · Turn on" when `reminderOn && !canNotify`; re-checked in `LifecycleResumeEffect`; e2e `notif_blocked_state=PASSED` + `e2e_reminder_blocked.png` |
| PERM POST_NOTIFICATIONS | ❌ | **✅** | Permanent denial (rationale false) → snackbar "Open settings" → `ACTION_APP_NOTIFICATION_SETTINGS`; `canNotify` also checks `areNotificationsEnabled()`; resume re-check |
| PERM FOREGROUND_SERVICE | ❌ | **✅** | `tools:node="remove"`; T15 permission list no longer has it; permissions.txt/NOTES updated |
| SEC-PLAT5 | FAIL | **PASS** | `diagnostics` removed from `SAFE_ROUTE`; the only exception is `BuildConfig.DEBUG && r == "diagnostics"` (tests), so release builds can't open it from outside |
| L10N2 | FAIL | **PASS** | `locales_config.xml` lists `en` only |
| L10N4 | FAIL | **PASS** | plurals for practise_n_mistakes, start_n_questions, export_done, import_done, result_exam_title, answered_right. Lint's 5 remaining PluralsCandidate hits are not real plurals ("Add %d selected", "%d / %d today", "%d / %d due", range "%d and %d", "%d seconds each" with a minimum of 5) |
| UX9 | FAIL | **PASS** | new `export_failed` "Couldn't save the backup. Try another folder." |
| UX3 | FAIL | **PASS** | chip body is inert; only the × (`remove_syn_0_x`) removes; walkthrough asserts |
| UX4 | FAIL | **PASS** | `questions(noRepeat = mode == "mistakes" \|\| "due")` asks each word once |
| SLOP8 | FAIL | still FAIL (part fixed) | About: `NavRow(opensScreen=false)`, Developed-by and Sources not tappable, no chevrons (045). Settings Daily goal / Reminder time still have chevrons but open dialogs; mockup 16 draws them, so this is a DESIGN-CHANGE |
| A11Y7 | FAIL | **PASS** | `liveRegion = Polite` on the quiz feedback card, "Type a word first" and "already saved" |
| CQ5 | FAIL | still FAIL (part fixed) | `QuizVm` persists/restores `finished`, `startedAt`, `durationMs` and stops `tick()` when finished, so no duplicate result. **Still open:** `QuizSetupScreen.kt:68-69` keeps edited prefs in `remember` (lost on tablet rotation / process death) |
| BP2 (width + tablet snackbar) | FAIL | still FAIL (part fixed) | `Dimens.contentMaxWidth = 600.dp` ✓; tablet snackbar lifted above the FAB (`Dimens.railFabLift`) ✓. The other mockup details listed below remain |
| T17 / SEC-CODE3 | FAIL | **PASS** | `T17-osv.txt`: `gradle.lockfile` scanned (160 packages), "No issues found" |
| T7 | FAIL | **PASS** | gfxinfo now has frames: 8 frames, 100 % janky on swiftshader. The rule is to report the number: software rendering is not a FAIL, and no cause in the code (lazy list with keys). Real jank → Needs real phone |

## 2. Side-effect sweep of the touched sections (all others stay as in round 1)
- **T1 PASS** (HEAD): lint 0 errors. 78 warnings, all listed with their IDs in `lint-results-release.xml`: UnusedResources 50, ConfigurationScreenWidthHeight 8, PluralsCandidate 5 (not real plurals), LocalContextResourcesRead 4, UseKtx 3, VectorPath 2, ObsoleteSdkInt 2, ModifierParameter 2, AutoboxingStateCreation 2, SourceLockedOrientationActivity 1 (owner's phone-portrait choice), AndroidGradlePluginVersion 1. detekt 0. ktlint 2 in 4ce4886, fixed in HEAD. tokens 0 errors; 6 W1 hits are the word "leave(s)" (not claims). The 50 UnusedResources hits support PERF6.
- **T6 PASS**: cold median 1,493 ms (1,481/1,505), just inside 1,500.
- **T8 PASS, watch**: PSS 135.7 → 188.9 MB after the navigation loop (round 1: 135 → 137). Two samples can't show the memory "keeps growing", so this is not a FAIL. But the jump is new. Have e2e take a third sample after a second loop (with `am send-trim-memory`) to confirm or clear it.
- T3, T4, T5, T13, T14, T15, T18, T19: unchanged PASS (0 crashes/ANRs/app violations/leaks; v2 signed; profile present).
- **A11Y6 PASS**: ToggleButtons carry Role.RadioButton inside a `selectableGroup`; state announced.
- **VIS8**: the connected group keeps equal padding with no checkmark (053/054/060/061 symmetric). Still FAIL only because evidence covers just the theme row.
- **AD5 PASS**: ShortNavigationBar on compact, WideNavigationRail at ≥600×480; bar still drawn by tab screens.
- **A11Y2**: openable relation chips now meet 48dp. The editor ×, PickChip and "+ Add" chips are still 32dp → still FAIL.
- **EXP7**: ButtonGroup, ShortNavigationBar and WideNavigationRail now match the design. SearchBar/ExpandedFullScreenSearchBar is still not used and no fallback is recorded → downgraded to 🟢, still FAIL.
- No PASS→FAIL anywhere: no regressions.

---

## 3. Remaining FAILs (26)

| # | ID | Sev | Screen / element → what's wrong | Fix | Mark |
|---|---|---|---|---|---|
| 1 | BP1 | 🟠 | Exam setup → no Custom negative marking | `Negative.CUSTOM` + stored num/den (new key, needs OK) + NumberDialog (`Logic.kt`, `QuizSetupScreen.kt`) | DESIGN-SAFE (needs owner OK: new setting key) |
| 2 | BP1 | 🟠 | Word page → "Suggestions ready · review" missing (string unused) | observe `repo.observePending(id)` in `WordDetailScreen`, show a tonal row that opens `SuggestionsSheet` | DESIGN-SAFE |
| 3 | BP1 | 🟢 | Quiz header → no flag (mark for review); word page → no mistakes badge | flag IconButton + flagged set in `QuizUi`; badge from `study.mistake(id)` | DESIGN-SAFE |
| 4 | BP1 | 🟢 | **New:** "Details pending" can't be cleared; Cancel on the suggestions sheet leaves it pending forever and the row's chips hidden (`Repo.save` `pending \|\| old.pendingAutofill`, `EditVm.dismissSuggestions`) | `dismissSuggestions()` on an existing word → `repo.clearPending(editId)`; or show chips plus a small pending tag instead of replacing the chip row | DESIGN-SAFE |
| 5 | BP2 | 🟠 | Quiz feedback "Answer: x" instead of the explanation line; no 10-s timer pulse; exam "Wrong" tile has no (−x); Recent tests exam score has no "/total"; flashcard back shows only the first meaning | match mockups 08/12/13/14/10 (`QuizScreen`, `ProgressScreens`, `FlashcardScreen`) | DESIGN-SAFE |
| 6 | AD6 | 🟠 | Tablet Words → single pane, no list-detail (tablet 015) | ≥840dp: `WordsContent(selectedId)` 440dp + `WordDetailContent` (AppRoot `page("home")`) | DESIGN-SAFE (in spec) |
| 7 | FUNC4 | 🟠 | Backup leaves out mistakes, results, pending; Merge skips existing words | Backup v2 with mistakes/results (still reads v1); merge meanings/terms (`Repo.exportJson/importJson`) | DESIGN-SAFE (needs owner OK: export format) |
| 8 | CQ5 | 🟢 | Quiz/Exam setup edits lost on rotation/process death (`QuizSetupScreen.kt:68-69` `remember`) | `rememberSaveable` with a Saver, or SavedStateHandle VM | DESIGN-SAFE |
| 9 | CQ9a | 🟢 | No row opens the system channel settings | row → `ACTION_CHANNEL_NOTIFICATION_SETTINGS` (`daily_revision`) | DESIGN-SAFE |
| 10 | AD8 | 🟢 | No Ctrl+N / Ctrl+F, no 1–4 option keys | root `onPreviewKeyEvent`; QuizScreen keys | DESIGN-SAFE |
| 11 | A11Y2 | 🟢 | Editor × (32dp box), PickChip and "+ Add" chip are 32dp but tappable | `minimumInteractiveComponentSize()` (`EditWordScreen.kt`) | DESIGN-SAFE |
| 12 | PERF6 | 🟢 | `material-icons-extended` shipped; lint lists 50 UnusedResources (e.g. `ic_*_filled`, `ic_flag`, `ic_person`, `pos_*`, `no_words_yet`); dead `IconBadge`/`SwitchRow`/`ScreenColumn`/`deviceStateStore` | drop the dep (EXP9) and delete the unused resources/code (ic_flag only once #3 uses it) | DESIGN-SAFE |
| 13 | PERF9 | 🟢 | No 360×640dp budget-screen walkthrough | add a `wm size 1080x1920 / density 480` pass | DESIGN-SAFE |
| 14 | STAB10 | 🟢 | No hostile-user run ("Don't keep activities" etc.) | `always_finish_activities 1` pass of Edit/Quiz | DESIGN-SAFE |
| 15 | SEC-STORAGE3 | 🟢 | `setupDone`/`reminderOn` are in the backed-up `settings` store | move to `deviceStateStore` (same keys) or reconcile on start | DESIGN-SAFE (needs owner OK) |
| 16 | L10N1 | 🟢 | Hard-coded `mmss` "min/s", "step / 7", "streak / 3", `Negative.label` | move to strings.xml | DESIGN-SAFE |
| 17 | UX1 | 🟢 | Text-selection auto-fill reports only Offline (not-found/error silent); retry result ignored; empty mistakes/due quiz falls back to all words (`QuizVm` `.ifEmpty { all }`) | shared result handler; "not enough words" message instead of the fallback | DESIGN-SAFE |
| 18 | FORM5 | 🟢 | Blank-word Save doesn't move focus to the field | FocusRequester on `field_word` + `requestFocus()` | DESIGN-SAFE |
| 19 | VIS5 | 🟢 | Words ⋮ = "Mistakes list"/"Backup"; spec = Export words / Import words / Settings | match spec (`WordsScreen.SearchPill`) | DESIGN-SAFE |
| 20 | VIS8 | 🟢 | Symmetry evidence only for the theme row | add shots for search filter, quiz count, "Per question", words-from, negative marking, button pairs at 1.4/2.0 | DESIGN-SAFE |
| 21 | EXP7 | 🟢 | Search still a Surface pill + separate route; the design names SearchBar/ExpandedFullScreenSearchBar; no fallback recorded | use the M3E search components, or record the fallback in NOTES | DESIGN-SAFE |
| 22 | EXP9 | 🟢 | Material Icons (`Icons.Outlined.*`, AutoMirrored) mixed with Material Symbols; whole icons-extended library bundled | Rounded Symbol drawables for person/description/cloud_download/bug_report; reuse check/chevron_right/arrow_back; drop the dep | DESIGN-SAFE |
| 23 | EXP10 | 🟢 | Search opens with the route fade, not a container transform | SearchBar expanded view or shared-bounds transform | DESIGN-SAFE |
| 24 | SLOP3 | 🟢 | Mixed icon families | = EXP9 | DESIGN-SAFE |
| 25 | SLOP4 | 🟢 | Practice rows / guide page 4: icons in tinted circles with no colour meaning (approved §5.6) | plain 24dp icons | DESIGN-CHANGE |
| 26 | SLOP8 | 🟢 | Settings "Daily goal" / "Reminder time" rows show chevrons but open dialogs (as in mockup 16) | drop chevrons on dialog rows | DESIGN-CHANGE |
| 27 | T9 | 🟢 | Process-death test still from the Words list, not mid-form | kill during Edit and assert the text returns (`e2e.sh`/Walkthrough) | DESIGN-SAFE |
| 28 | T10 | 🟢 | Auto-fill never tapped offline in e2e | offline `autofill` tap → assert snackbar + pending tag | DESIGN-SAFE |
| 29 | T16 | 🟢 | Roborazzi covers only Words + segments | add the other screens/components | DESIGN-SAFE |

Rows 1–4 are one check ID (BP1), so there are 29 rows for the 26 FAILs (25 checklist IDs + T9/T10/T16 = 26 counting BP1 once). 🟠: BP1, BP2, AD6, FUNC4 = 4. 🟢: 22.

## 4. Needs real phone (unchanged, not counted)
CQ4 lock/unlock during the exam timer · CQ2 3-button-nav predictive back · CQ14 haptic feel · A11Y12 TalkBack speech · AD4 keyboard/mouse · PERF8 flashcard swipe feel · T7 real-GPU jank · reminder firing under Doze/OEM savers · "Add to VocabOne" from Chrome/PDF/Telegram and the return to the source app · live auto-fill sheet with real API results · notification tap → Practice · "Open settings" snackbar after permanent denial (needs a real deny-twice).

## 5. UX11 Trunk Test
As in round 1 (all PASS). The Search screen now shows match and no-match states (019–021). The PROCESS_TEXT and notification cold entries are still PARTIAL (no screenshot).

---
Scorecard categories adapted from hamen/material-3-skill (MIT). SLOP and UX11 adapted from draftbit/mobile-taste-skill (MIT).
