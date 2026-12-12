# VocabOne (com.sushant.vocabone) — independent audit, round 1

- Build audited: source `apps/vocabone/` @ 79f82ed (ktlint-only change over the r1 build). Evidence: `/home/claude/result/` (CHECKS/UNIT/UI phone+API36+tablet/E2E all PASSED; ROBORAZZI=RECORDED; SIGNING=debug-key), screenshots of the r1 walkthrough (`screens/`, `screens-api36/`, `screens-tablet/`).
- Standard: android-app-improver `references/audit-checklist.md` (v15) + FUNC0b override (≥5-sided shapes, Circle last) + owner's standing rules. M3E catalog §41.0, G1, G2.3/G2.7/G2.8, G3.1, G5.2/G5.3/G5.5, G6.7, G7.
- Style: Material 3 Expressive · Dials 5/4/5 · Distribution personal · AppArchetype standard.
- Date: 12 Dec 2026. First audit of this app (no previous report → no regressions to check).

## Result

| | |
|---|---|
| **Grade** | **C** (no 🔴 Critical) |
| **Overall** | **128 / 173 = 74.0 %** (T-suite included; checklist only: 115/155 = 74.2 %) |
| **AI Slop Score** | **13 / 16 = 81 % (B)** |
| FAILs | 45 (🔴 0 · 🟠 13 · 🟢 32) |

### Section scores
| Section | PASS/judged | % |
|---|---|---|
| T-suite (T1–T19) | 13/18 | 72 |
| BP | 3/6 | 50 |
| CQ | 11/13 | 85 |
| AD | 6/8 | 75 |
| A11Y | 9/12 | 75 |
| PERF | 6/8 | 75 |
| STAB | 9/10 | 90 |
| SEC | 15/18 | 83 |
| PERM | 5/7 | 71 |
| L10N | 1/4 | 25 |
| UX | 6/11 | 55 |
| FORM | 3/5 | 60 |
| VIS | 6/8 | 75 |
| EXP | 10/15 | 67 |
| FUNC | 6/8 | 75 |
| SLOP | 13/16 | 81 |
| REL | 6/6 | 100 |
| PLAY | N/A (personal) | — |

Needs-real-phone items are listed at the end and are **not** counted as PASS.

---

## 1. Automated suite (T1–T19)

| ID | Verdict | Evidence | Fix (if FAIL) |
|---|---|---|---|
| T1 | PASS | `audit/T1-summary.txt`: lint 0/0, detekt 0, ktlint 0; tokens 0 errors, 5 W1 hits are the word "leave" in quiz/mistakes copy (not claims) | — |
| T2 | PASS | `AccessibilityTest.kt` `enableAccessibilityChecks()` on 8 routes × light/dark, UI_TESTS PASSED on API 37/36/tablet. Note: Edit, Word page, Quiz, Flashcard not in its route list | (add those routes) |
| T3 | PASS | `T3.txt` crashes=0 anrs=0 (5,000 events, seed 42) | — |
| T4 | PASS | `T4-strictmode-all.txt`: 10 violations, all `com.android.providers.contacts`; e2e `T4 app_violations=0` | — |
| T5 | PASS | `T5-leaks.txt` empty; `T5 app_leaks=0` | — |
| T6 | PASS | `T6-cold.txt` median 1,477 ms (≤1,500 target, release APK); warm 300–400 ms | — |
| T7 | **FAIL 🟢** | `T7-gfxinfo.txt` "Total frames rendered: 0" — the 12 swipes were not captured, so jank was never measured | e2e.sh T7: wait for `words_list` after the 5,000-word seed (seeding takes >25 s), reset gfxinfo after the first frame, then swipe; fail the step if frames = 0 |
| T8 | PASS | PSS 135.0 → 137.3 MB after repeated navigation (stable) | — |
| T9 | **FAIL 🟢** | e2e kills the app from Home while on the Words list (`T9_after_process_death.png`); never mid-form, typed data never checked | e2e.sh/WalkthroughTest: open Edit, type a word + synonym, `am kill`, relaunch from Recents, assert the text is back |
| T10 | **FAIL 🟢** | e2e.sh comment "no network features in the starter"; only tabs walked offline, Auto-fill never tapped offline | e2e.sh T10: with wifi/data off open `edit?id=0&word=abate`, tap `autofill`, assert snackbar `autofill_offline` + "Details pending" tag |
| T11 | PASS | `T11 crashes=0`; reminder delivery itself → Needs real phone | — |
| T12 | N/A | first version | — |
| T13 | PASS | `T13 crashes_after_5000=0 anrs=0`; T9 screenshot shows 5,000 words list with A–Z bar | — |
| T14 | PASS | `T14 crashes=0 anrs=0`, `T14_resized.png` | — |
| T15 | PASS | `T15-apk-checks.txt`: v2 valid, every permission in table, 16 KB aligned, 3.1 MB | — |
| T16 | **FAIL 🟢** | ROBORAZZI=RECORDED; `ScreenshotTest.kt` captures only Words (light/dark/black/empty/font200/tablet) + one segment row — not every shared component/main screen | ScreenshotTest: add Practice, Progress, Settings, Word page, Edit, Quiz question/result, Flashcard, Mistakes, About, guide first/middle/last at 360dp/1280dp × light/dark/amoled × font 1.0/2.0 |
| T17 | **FAIL 🟠** | `T17-osv.txt` "no lockfile produced" → result missing (pipeline FAIL per checklist) | enable Gradle dependency locking (`dependencyLocking { lockAllConfigurations() }` + `--write-locks` for `releaseRuntimeClasspath`) so OSV-Scanner has a lockfile |
| T18 | PASS | `T18-baseline-prof.txt` PRESENT + T6 ≤1.5 s | — |
| T19 | PASS | `T19.txt` release_crashes=0 anrs=0; e2e on API 37 launch=PASSED | — |

---

## 2. Granular checklist

### BP — Blueprint conformance
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| BP1 | **FAIL** | 🟠 | Missing / wrong v1 behaviour: (a) Exam negative marking has no **Custom** option (spec §2.10) — `Negative` enum OFF/QUARTER/THIRD only (`Logic.kt:149`), `QuizSetupScreen.kt:113`. (b) "Suggestions ready — review" sheet on opening the word (spec §2.3) not built — string `suggestions_ready` unused; background suggestions only appear if the user happens to tap Edit (`EditVm.init`), Word page shows nothing. (c) Word page: synonym/antonym chips that are saved words don't open them (`WordDetailScreen.kt:113` "chips are display-only"; `WordVm.idOf` unused); no mistakes badge. (d) Quiz header has no `flag` (mark for review) (spec §5.8, mockup 08). (e) Logic: REVERSE and synonym-as-question can show **two correct options** — distractors are never checked against other saved words that list the same synonym (`QuizBuilder.mcq/distractors`, `Logic.kt:83-95,110,122-129`). (f) Tapping Auto-fill offline while **editing an existing word** saves and says "details will be fetched" but never marks it pending (`Repo.save` sets `pendingAutofill = pending && old.pendingAutofill`, `Repo.kt:92`). (g) Negative marking truncates: −1/3 × 2 wrong = −0.66 (not −0.67), so net scores are 0.01 high (`Negative.netX100`, `Logic.kt:155`). (h) `mergeSuggestions` cap line is dead code (`if (i > MAX_MEANINGS) return@forEachIndexed` after the add, `Repo.kt:44`) | (a) add `CUSTOM` with stored num/den (new key `examNegCustom`) + NumberDialog; (b) in `WordDetailScreen` observe `repo.observePending(id)` and show a "Suggestions ready · review" tonal row that opens the existing `SuggestionsSheet` (move sheet to components); (c) pass `onOpenTerm` that calls `vm.idOf(term)` → `nav.go("word/$id")`, trailing `chevron_right` 14dp on such chips; mistakes badge from `study.mistake(id)`; (d) add `IconButton(ic_flag)` toggling a `flagged` set in `QuizUi`, show flagged first in Review; (e) in `QuizBuilder` build a `synonymOwners: Map<norm, Set<wordId>>` and exclude any distractor that is a saved word whose synonyms contain the prompt (REVERSE) or that shares the prompt's synonym set (fromSynonym); (f) in `Repo.save` use `pendingAutofill = pending || (old.pendingAutofill && …)` when `pending` is true; (g) compute `(correct*den*100 - wrong*num*100)` then divide with rounding: `Math.round((correct*den - wrong*num)*100.0/den).toInt()`; (h) stop iterating after MAX_MEANINGS (`picked.take(MAX_MEANINGS)`) |
| BP2 | **FAIL** | 🟠 | Side-by-side vs `design/mockups/`: Settings/Quiz/Exam/Search/Guide choice rows are outlined **SegmentedButton** rows, mockups draw a **connected button group** with filled-primary selected pill (16-settings vs 036, 07 vs 025, 02 vs 019); quiz feedback card shows "Answer: Brevity" instead of the mockup's explanation line ("'Aggravate' is the antonym. Alleviate = relieve, ease…") (08 vs 027); no flag icon (08); exam timer has no last-10-s pulse (§5.12); exam result "Wrong" tile lacks "(−x)" (§5.13); Progress "Recent tests" exam score shows "5" without "/25"; flashcard back shows only the first meaning (§5.10 "definition + chips" per meaning); content max width 840dp vs spec 600dp (`Dimens.contentMaxWidth`) | Replace `SegmentRow` with connected `ButtonGroup` (see EXP8); feedback line: `"%1$s is the antonym/synonym. %2$s = …"` from the question's word; add flag; add `AnimatedVisibility`-free alpha pulse when `secondsLeft<=10 && !reduced`; tile label `wrong (−x)`; show `net/total`; flashcard back: loop `w.sorted`; set `Dimens.contentMaxWidth = 600.dp` for Practice/Quiz/Settings/Progress as spec |
| BP3 | PASS | Routes match the screen map (APP_MAP routes; Practice → setup → quiz → result; Progress → Mistakes; Settings → About → 5× → Diagnostics; PROCESS_TEXT → Add) | — |
| BP4 | **FAIL** | 🟠 | State matrix §6: "notifications denied → reminder row shows 'Turn on'" not built — Settings reminder row only shows the stored switch (`SettingsScreen.kt` reminder row) and never checks `Reminders.canNotify` | On resume, if `s.reminderOn && !canNotify(ctx)` show subtitle "Notifications are off · Turn on" with a TextButton opening `ACTION_APP_NOTIFICATION_SETTINGS` |
| BP5 | PASS | `check_design_tokens` 0 errors; screens use `LocalSpacing`/theme; only `RelationChip.kt:42` 14/16.dp in a component (minor, not E1–E4) | (use `sp.chipIcon`) |
| BP6 | PASS | `Diagnostics.kt` local crash log + counters (no word text logged), hidden screen 044 | — |

### CQ — Core app quality
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| CQ1 | PASS | Standard M3 components; system Back/Home untouched | — |
| CQ2 | PASS | `BackHandler` in Edit/Quiz/Search/Guide; `enableOnBackInvokedCallback="true"`; discard dialog in Edit; nav predictivePop transitions set (`AppRoot.kt:241`). 3-button-nav pass not in evidence → Needs real phone | — |
| CQ3 | PASS | SavedStateHandle in Edit/Quiz/Flash/Search VMs; splash keeps until settings load | — |
| CQ4 | Needs real phone | lock/unlock not exercised (exam timer keeps running in VM — check on device) | — |
| CQ5 | **FAIL** | 🟢 | `QuizSetupScreen.kt:68-69` holds edited prefs in `remember` → lost on tablet rotation/process death; `QuizVm` doesn't persist `finished`/`startedAt` → after process death on the result screen the last question reappears; answering again re-records the answer and inserts a second result | `rememberSaveable` with a Saver (or a small VM + SavedStateHandle) for q/e; persist `finished`, `startedAt` in `QuizVm.persist()` and restore them in `init` |
| CQ6 | PASS | light/dark/black screenshots 036–041, setup 007/008. Note: files 038–041 named "_black" are actually plain dark (the walk toggles pure black OFF before them — pixel (10,15,15)); true pure black only in 037/008 | (walkthrough naming) |
| CQ7 | PASS | `enableEdgeToEdge`, status/nav padding on every screen, `imePadding` on Edit/Search (016, 019) | — |
| CQ8 | PASS | vector drawables only; adaptive icon + monochrome | — |
| CQ9 | PASS | channel "Daily revision reminder", tap → Practice (`Work.kt:226`), CATEGORY_REMINDER, permission asked on user tap | — |
| CQ9a | **FAIL** | 🟢 | One DEFAULT channel created in `App.onCreate` with stable id ✓, but no Settings row / guide step opens the system channel settings | Add "Notification settings" row (or long-press on Reminder) → `Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS` with `EXTRA_CHANNEL_ID=daily_revision` |
| CQ9b | N/A | no foreground service of its own | — |
| CQ10 | PASS | WorkManager one-time chained daily reminder (`Reminders.schedule`), network-constrained auto-fill with retry ≤5 | — |
| CQ11 | N/A | not a media app | — |
| CQ12 | PASS | bug report via `Intent.createChooser` | — |
| CQ13 | PASS | Preferences DataStore single instance, `edit {}` in viewModelScope; no SharedPreferences in app code | — |
| CQ14 | PASS | haptics: A–Z tick, quiz confirm/reject, flashcard swipe tick, toggles/segments tick; long-press delete gets Compose's built-in LONG_PRESS via `combinedClickable`; no VIBRATE (removed). Feel → Needs real phone | — |

### AD — Adaptive
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| AD1 | PASS | portrait lock only when `smallestScreenWidthDp < 600` (owner's choice, spec §6); tablets free | — |
| AD2 | PASS | tablet screenshots scroll/fit; phones portrait by design | — |
| AD3 | PASS | T14 no crash/state loss on main flow (quiz-setup edits: see CQ5) | — |
| AD4 | Needs real phone | Search IME action saves; no hardware-keyboard evidence | — |
| AD5 | PASS | rail at ≥600×480 (`railShown`), bottom bar drawn by tab screens, order fixed | — |
| AD6 | **FAIL** | 🟠 | Spec §6 / DESIGN_SPEC §3: Words = list-detail (440dp list | word page) on expanded. Tablet `015_words_list.png`/`017_word_page.png` are single-pane; `WordsContent(selectedId)` is never passed | In `page("home")` when width ≥ 840dp render `Row { WordsContent(width 440dp, selectedId) ; WordDetailContent(selected) }` (selected id in `rememberSaveable`), or `ListDetailPaneScaffold` |
| AD7 | PASS | non-tab and rail-mode screens capped (`widthIn(max=840)`) — see BP2 for 600 spec value | — |
| AD8 | **FAIL** | 🟢 | no `onKeyEvent`/`onPreviewKeyEvent` anywhere → no Ctrl+N (add word) / Ctrl+F (search), no 1–4 option keys in quiz | `Modifier.onPreviewKeyEvent` on the root: Ctrl+N → `edit?id=0&word=`, Ctrl+F → `search`; in QuizScreen keys 1..4 → `vm.choose(i)` |
| AD9 | PASS | stylus handwriting not disabled | — |
| AD10 | N/A | report-only tier 1 | — |

### A11Y — Accessibility
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| A11Y1 | PASS | `design/contrast.md` 132 pairs, 0 failing (light/dark/amoled) | — |
| A11Y2 | **FAIL** | 🟢 | Interactive chips under 48dp: editor term chips 32dp tall, tap removes (`EditWordScreen.kt` TermEditor), auto-fill PickChips 32dp, dashed "+ Add" 32dp, A–Z letters 18dp | add `Modifier.minimumInteractiveComponentSize()` to TermEditor chips, PickChip, add-chip; A–Z column is one target (OK) |
| A11Y3 | PASS | icon buttons labelled (back/close/more/edit/delete/remove/clear); decorative null | — |
| A11Y4 | PASS | clickable GroupedItems merge descendants; RelationChip merges with "Synonym: x" | — |
| A11Y5 | PASS | `heading()` on TabTitle, Label, LetterHeader, word title | — |
| A11Y6 | PASS | SegmentedButton selected semantics; switch rows expose toggle state; PickChip `selected` + Role.Checkbox | — |
| A11Y7 | **FAIL** | 🟢 | Quiz "Correct / Not quite" card, Edit "Type a word first" and "'x' is already saved" are not live regions / announced | `Modifier.semantics { liveRegion = LiveRegionMode.Polite }` on the feedback card and the supporting-text rows |
| A11Y8 | **FAIL** | 🟠 | `055_font2.0_progress.png`: stat tile label "Due tod…" truncated (`StatTiles` `maxLines=1`+ellipsis) and "37/20" spills outside the 76dp goal ring; large-font evidence covers only tabs + About (Edit, Word page, Quiz, Flashcard, Search not captured) | `StatTiles`: `maxLines=2`, no ellipsis; goal ring label → `FitText` or size ring by text (`Modifier.sizeIn(minWidth=76.dp)`); extend walkthrough large-font shots to every screen |
| A11Y9 | PASS | syn/ant chips carry =/⇄ icons; quiz rows add check/cancel icons with labels; week strip has ticks | — |
| A11Y10 | PASS | `rememberReducedMotion()` → no route fade, intro skipped, flip → fade, no morph turn | — |
| A11Y11 | PASS | T2 0 errors | — |
| A11Y12 | Needs real phone | static semantics fine; spoken order unverified | — |
| A11Y13 | PASS | no Canvas/drawBehind; ring is `CircularProgressIndicator` (progress semantics) + text | — |

### PERF
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| PERF1 | PASS | SplashScreen API, cold median 1,477 ms | — |
| PERF2 | PASS | LazyColumn with stable keys + contentType; sections computed in `remember(words)` | — |
| PERF3 | PASS | Room/DataStore/network on IO; T4 clean | — |
| PERF4 | PASS | T5 0 leaks, T8 stable | — |
| PERF5 | PASS | no wake locks; network constraint | — |
| PERF6 | **FAIL** | 🟢 | `material-icons-extended` dependency shipped for 9 icons (`build.gradle.kts`); dead code: `MorphButton` (old corner-bending/quarter-turn rule), `IconBadge`, `SwitchRow`, `ScreenColumn`, `NoPadding` (`Common.kt`/`Kit.kt`), unused `deviceStateStore`, unused strings (`suggestions_ready`, `no_words_yet`, `developer`, `dev_name`, `dev_email`, `word_data`, `pos_*`) | drop the icons-extended dep (use Material Symbols drawables, see EXP9); delete the unused composables/strings |
| PERF7 | PASS | T18 PRESENT | — |
| PERF8 | Needs real phone | flashcard drag uses `AppGestureSpecs.settle()`; no per-frame allocation seen; feel unverified | — |
| PERF9 | **FAIL** | 🟢 | no 360×640dp budget-screen walkthrough in evidence | add `wm size 1080x1920 && wm density 480` pass to the walkthrough (Practice, Quiz question, Edit) |

### STAB
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| STAB1 | PASS | T3/T19/walkthrough/e2e 0 crashes | — |
| STAB2 | PASS | null-safe lookups, `runCatching` on JSON/files, mail `ActivityNotFoundException` caught | — |
| STAB3 | PASS | saves in viewModelScope; undo restore in appScope | — |
| STAB4 | PASS (code) | `FillResult.Offline` → save pending + snackbar; Error → snackbar + Try again (T10 gap logged under T10) | — |
| STAB5 | PASS | export/import wrapped in `runCatching`, import in one transaction (no partial corruption). Wrong message text → UX9 | — |
| STAB6 | PASS | T13 5,000 words OK | — |
| STAB7 | PASS | epoch-day logic, `refreshDay()` on resume; reminder uses local time | — |
| STAB8 | PASS | `MigrationTest.kt` + exported schema v1 | — |
| STAB9 | PASS | fresh install → intro → guide → empty Words (001–010) | — |
| STAB10 | **FAIL** | 🟢 | hostile-user pass ("Don't keep activities", language switch mid-flow, deny-everything) not in evidence | add `settings put global always_finish_activities 1` run of the walkthrough's Edit/Quiz part |

### SEC
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| SEC-STORAGE1 | PASS | no secrets stored | — |
| SEC-STORAGE2 | PASS | no word text in logs/counters | — |
| SEC-STORAGE3 | **FAIL** | 🟢 | `setupDone` and `reminderOn` live in `settings` (backed up); the `device_state` store meant for them is unused (`Settings.kt:59`) → a restored phone shows Reminder ON without the notification permission | move `setupDone`/`reminderOn` to `deviceStateStore` (keys unchanged), or re-check `canNotify` on start and switch the reminder off |
| SEC-STORAGE4 | PASS | backups only via SAF to a user-chosen place; share file in cache | — |
| SEC-CRYPTO1 | PASS | no keys | — |
| SEC-NET1 | PASS | only `https://` URLs; targetSdk 36 blocks cleartext by default; no `usesCleartextTraffic` | (optional explicit `network_security_config`) |
| SEC-NET2 | PASS | no custom TrustManager | — |
| SEC-PLAT1 | PASS | explicit `exported` on activity/service/provider | — |
| SEC-PLAT2 | PASS | `FLAG_IMMUTABLE` (`Work.kt:227`) | — |
| SEC-PLAT3 | PASS | FileProvider not exported, `cache/share/` only | — |
| SEC-PLAT4 | N/A | no WebView | — |
| SEC-PLAT5 | **FAIL** | 🟢 | `SAFE_ROUTE` (`AppRoot.kt:113`) lets any app open `diagnostics` via the exported launcher's `route` extra — the hidden screen is reachable from outside (`060_about_deeplink.png` shows external routing works) | remove `diagnostics` (and `edit?…` is fine) from `SAFE_ROUTE`; keep it reachable only via 5 taps |
| SEC-PLAT6 | N/A | no sensitive screens (L1) | — |
| SEC-CODE1 | PASS | release not debuggable; debug hooks gated by `BuildConfig.DEBUG` | — |
| SEC-CODE2 | PASS | Room parameterised queries; kotlinx.serialization only | — |
| SEC-CODE3 | **FAIL** | 🟢 | T17 not produced → dependency scan unverified | see T17 |
| SEC-CODE4 | PASS | only `debug.keystore` committed; release from env secrets | — |
| SEC-LEVEL | PASS | L1 met | — |
| SEC-PRIV1 | PASS | data inventory below matches spec (only typed word leaves the phone) | — |
| SEC-PRIV2 | PASS | no ClipboardManager/LocalClipboard (grep empty) | — |

**Data inventory:** words/meanings/relations/schedule, mistakes, quiz results, daily log, pending suggestions → Room `vocabone.db` (app private, Android backup on); settings + recent searches → DataStore `settings`; crash log/counters → files (backup-excluded). Leaves the phone: only the typed word, to api.dictionaryapi.dev and api.datamuse.com over HTTPS; user-initiated backup JSON and bug report via SAF/share sheet.

### PERM
| Permission | Q1 | Q2 | Q3 | Q4 | Q5 | Q6 | Overall | Fix |
|---|---|---|---|---|---|---|---|---|
| INTERNET | ✅ auto-fill | ✅ | ✅ normal | ✅ offline path | ✅ | ✅ | ✅ | — |
| POST_NOTIFICATIONS | ✅ reminder | ✅ | ✅ only on the user's "Allow notifications" tap on the reminder page / Reminder switch (opt-in, skippable) | ❌ no "Open Settings" when permanently denied (Settings re-launch just shows `notifications_off` again); not re-checked on resume — Reminder stays ON and `Reminders.post` silently returns | ✅ | ✅ | **❌ 🟠** | In Settings, when request returns false and `!shouldShowRequestPermissionRationale`, show snackbar action "Open settings" → `ACTION_APP_NOTIFICATION_SETTINGS`; on resume reconcile `reminderOn` with `canNotify` (BP4) |
| ACCESS_NETWORK_STATE / WAKE_LOCK / RECEIVE_BOOT_COMPLETED | ✅ WorkManager constraints/reboot reschedule | ✅ | ✅ | — | ✅ used | ✅ | ✅ | — |
| FOREGROUND_SERVICE | ❌ app never calls `setForeground`; added by WorkManager's SystemForegroundService | — | — | — | ❌ unused library addition | ✅ | **❌ 🟢** | `<uses-permission android:name="android.permission.FOREGROUND_SERVICE" tools:node="remove"/>` + remove from permissions.txt/NOTES |
| DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION | ✅ AndroidX internal | ✅ | — | — | ✅ | ✅ | ✅ | — |
| VIBRATE | removed (`tools:node="remove"`) | | | | | | ✅ | — |

### L10N
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| L10N1 | **FAIL** | 🟢 | hard-coded UI text: `mmss()` "min"/"s" (`QuizScreen.kt`), `"$step / $STEPS"` (Setup), `"$streak / 3"` (Mistakes dots), `Negative.label` "Off/−1/4/−1/3" shown in Progress/Settings | move to `strings.xml` (`duration_min_s`, `step_of`, `streak_of`, `neg_quarter`, `neg_third`) |
| L10N2 | **FAIL** | 🟢 | English-only app (spec) but `res/xml/locales_config.xml` lists `hi` → system per-app language picker offers Hindi that does nothing | remove `<locale android:name="hi"/>` |
| L10N3 | PASS | font 2.0 shots stand in for expansion; FitText on tight labels | — |
| L10N4 | **FAIL** | 🟢 | counts in plain strings: `practise_n_mistakes` ("Practise 1 mistakes"), `export_done`, `import_done`, `start_n_questions`, `next_revision … %2$d times`, `result_exam_title` | convert to `<plurals>` |
| L10N5 | N/A | report only | — |

### UX
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| UX1 | **FAIL** | 🟢 | "Add to VocabOne" auto-start reports only Offline; NotFound/Error are silent (`EditWordScreen.kt:219-222`); Error → "Try again" ignores the retry result; mistakes/due quiz silently falls back to **all words** when the list is empty (`QuizVm` `.ifEmpty { all }`) | reuse the same `when(r)` handler for the auto-start and the retry; for empty mistakes/due show NotEnough-style message instead of falling back |
| UX2 | PASS | plain words, no exam names | — |
| UX3 | **FAIL** | 🟢 | tapping an editor term chip deletes it instantly, no undo (`TermEditor`); only the small × should delete | make only the trailing × an IconButton that removes; chip body does nothing (or edits) |
| UX4 | **FAIL** | 🟢 | "Practise N mistakes" starts a quiz of the Quick-quiz count (20) that repeats the same few words (`QuizBuilder.questions` refills `order`), so the label's N is not what you get | for mode `mistakes` pass `count = min(prefs.count, mistakeWords.size)` and don't refill the order for mistakes |
| UX5 | **FAIL** | 🟠 | Mistakes ⋮ "Clear list" wipes the list at once, no confirm/undo (`MistakesScreen` menu) — bulk destructive (designer §17) | AlertDialog "Clear N words from the list?" (or snackbar Undo restoring the rows) |
| UX6 | PASS | chips, recent searches, POS dropdown | — |
| UX7 | PASS | search, A–Z scroller, sticky Start, remembered settings | — |
| UX8 | PASS | screens lean | — |
| UX9 | **FAIL** | 🟢 | export failure shows "That file isn't a VocabOne backup" (`SettingsScreen.kt` exportLauncher uses `badFile`) — wrong message | new string `export_failed` "Couldn't save the file. Try another folder." |
| UX10 | PASS | helper text on options, mistakes rule line, range hints | — |
| UX11 | PASS | Trunk test below — no FAIL; two cold entries only PARTIAL | — |

#### UX11 Trunk Test
| Entry / screen | How opened | Q1 app | Q2 screen | Q3 place | Q4 back | Verdict |
|---|---|---|---|---|---|---|
| Words (root) | launcher, 015 | ✅ search pill + nav | ✅ count line, Words tab | ✅ bar | n/a root | PASS |
| Practice (root) | tab, 021 | ✅ | ✅ title | ✅ | n/a | PASS |
| Progress (root) | tab, 035 | ✅ | ✅ | ✅ | n/a | PASS |
| Settings (root) | tab, 036 | ✅ | ✅ | ✅ | n/a | PASS |
| Search | 019 | — | ✅ field | ✅ | ✅ ← | PASS |
| Word page | 017 | — | ⚠ top bar has no title (word as display title) | ✅ | ✅ ← | PASS |
| Add/Edit word | 011/018 | — | ✅ | ✅ | ✅ × + discard dialog | PASS |
| Quiz / Exam | 026/030 | — | ✅ type caption + n/N | ✅ | ✅ × + leave dialog | PASS |
| Flashcard | 022 | — | ✅ "1 / 10 due" | ✅ | ✅ × | PASS |
| Mistakes | 034 | — | ✅ | ✅ | ✅ ← | PASS |
| About (deep link, from outside) | `am start --es route about`, 060 | ✅ icon+name | ✅ | ✅ | ✅ ← to Words | PASS |
| After process death (T9) | `T9_after_process_death.png` | ✅ | ✅ Words | ✅ | n/a | PASS |
| Text selection "Add to VocabOne" | PROCESS_TEXT — **no screenshot in evidence** | ⚠ only "Add word" title | ✅ | ⚠ | ⚠ Save/× lands on VocabOne's Words list, not the source app (singleTask launcher) | PARTIAL (Needs real phone) |
| Notification tap | → Practice — **no screenshot** | ✅ | ✅ | ✅ | ✅ | PARTIAL (no evidence) |

### FORM
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| FORM1 | PASS | blank-word error only after Save (`tried`), duplicate as-you-type per spec, clears when fixed | — |
| FORM2 | PASS | error/duplicate line under the word field (012, 016); labels visible | — |
| FORM3 | **FAIL** | 🟠 | a synonym/antonym typed into the "+ Add" field but not confirmed with Done/✓ is **silently dropped** on Save (`TermEditor` keeps it in local `text`; `doSave` never commits it); after process death `original` = restored draft, so the discard prompt no longer fires | hoist pending term text into the draft (or commit all open term inputs in `doSave()` before `vm.save`); persist `original` in SavedStateHandle |
| FORM4 | PASS | number keyboard in NumberDialog; single column | — |
| FORM5 | **FAIL** | 🟢 | Save with blank word shows the inline error but focus doesn't move to the field and nothing is announced (`doSave`) | `FocusRequester` on `field_word` + `requestFocus()` and live-region error (A11Y7) |
| FORM6 | N/A | no personal-data fields | — |

### VIS
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| VIS1 | PASS | 4-pt spacing tokens, consistent grouped radii | — |
| VIS2 | PASS | type scale only | — |
| VIS3 | PASS | colour roles + SemanticColors | — |
| VIS4 | PASS | `AppNavTransitions` everywhere; MotionScheme.expressive | — |
| VIS5 | **FAIL** | 🟢 | Words ⋮ menu = "Mistakes list" + "Backup" (opens Settings) — duplicates other destinations; spec §5.1 menu is Export words · Import words · Settings | change menu to Export words / Import words (launch the same SAF contracts) / Settings |
| VIS6 | PASS | FAB bottom padding on list, imePadding, snackbar lifted above FAB | — |
| VIS7 | PASS | icon buttons circular; next shape clean | — |
| VIS8 | **FAIL** | 🟢 | symmetry evidence only for the Settings theme row (051/052/058/059 — symmetric). Not captured: search filter "Synonyms", quiz "Custom", time "Per question", words-from "Mistakes", negative marking, result/flashcard button pairs | add those selected/unselected shots at 1.4/2.0 to the walkthrough and review |

### EXP — Material 3 Expressive
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| EXP1 | PASS | `MaterialExpressiveTheme(motionScheme = MotionScheme.expressive())` (`Theme.kt`) | — |
| EXP2 | PASS | no tween/cubicBezier in screens; all in `Motion.kt` | — |
| EXP3 | PASS | small = component springs, full-screen = route fade | — |
| EXP4 | PASS | fades linear, no overshoot | — |
| EXP5 | PASS | only the intro animates on its own | — |
| EXP6 | PASS | reduced motion handled (A11Y10) | — |
| EXP7 | **FAIL** | 🟠 | DESIGN_SPEC §7 names ButtonGroup/connected toggles, SearchBar/ExpandedFullScreenSearchBar, NavigationSuiteScaffold; build uses SegmentedButton, a Surface pill + separate route, NavigationBar/NavigationRail, with **no fallback recorded** in DESIGN_SPEC/NOTES | implement the named components (EXP8) — or record each fallback with reason in NOTES "Known decisions" |
| EXP8 | **FAIL** | 🟠 | G7-deprecated elements in use: `SingleChoiceSegmentedButtonRow`/`SegmentedButton` (`Common.kt` `SegmentRow`, used in Settings theme, goal dialog, guide goal/theme, Search filter, Quiz/Exam setup) and the 80dp `NavigationBar` (`AppRoot.kt:212`); old `NavigationRail` instead of `WideNavigationRail` (`AppRoot.kt:182`). Owner rule: zero deprecated elements | `SegmentRow` → connected `ButtonGroup` with `ToggleButton`s (`ButtonGroupDefaults.connectedLeading/Middle/TrailingButtonShapes`, equal `weight(1f)`, no checkmark, FitText labels); `NavigationBar`→`ShortNavigationBar`/`ShortNavigationBarItem`; `NavigationRail`→`WideNavigationRail`/`WideNavigationRailItem` |
| EXP9 | **FAIL** | 🟢 | two icon families: Material Symbols Rounded drawables + `androidx.compose.material.icons` (`Icons.Outlined.Person/Email/Description/CloudDownload/BugReport`, `Icons.AutoMirrored.Outlined.ArrowBack/KeyboardArrowRight`, `Icons.Outlined.Check` in About, Diagnostics, `ScreenScaffold`, `NavRow`, `ShapeMorphNextButton`), plus the whole `material-icons-extended` library bundled | fetch `person, mail (exists), description, cloud_download, bug_report, check (exists), chevron_right (exists), arrow_back (exists)` as Rounded drawables and switch those call sites to `painterResource`; drop the dependency |
| EXP10 | **FAIL** | 🟢 | Search opens as a separate route with the tier-1 fade; DESIGN_SPEC §5.2 asks for the G1.8 container transform from the search pill (and predictive-back shrink) | `SearchBar` + `ExpandedFullScreenSearchBar` inside WordsScreen (state hoisted), or a `SharedTransitionLayout` bounds transform pill→field |
| EXP11 | PASS | FAB extends/collapses on scroll (`expanded` derived state); states from interactionSource | — |
| EXP12 | PASS | no pull-to-refresh; no swipe rows; FAB scroll behaviour as spec | — |
| EXP13 | PASS | Words empty (FIRST_TIME Cookie9 badge), Mistakes CLEARED, Practice disabled states, Auto-fill error snackbar + Try again (Search blank result → FUNC2) | — |
| EXP14 | PASS | see FUNC0b | — |
| EXP15 | **FAIL** | 🟢 | same truncation as A11Y8 (Progress at 2.0) | see A11Y8 |

### FUNC
| ID | Verdict | Sev | Evidence | Fix |
|---|---|---|---|---|
| FUNC0 | PASS | intro (badge pop + title) then 7-page guide on fresh install only (`AppRoot` start = setup if !setupDone); no "show guide again", no What's new; Diagnostics via 5 taps on About version (044), not mentioned elsewhere | — |
| FUNC0b | PASS | `ShapeMorphNextButton.kt:48-57`: Pentagon → Cookie6Sided → Cookie7Sided → Sunny → Cookie9Sided → SoftBurst → **Circle + tick** on page 7, all ≥5 sides, `Morph(from,to)`, `step*360°` turn (reverses on Back), none under reduced motion, icon counter-rotated upright; screenshots 001–009 show each shape | — |
| FUNC0c | N/A | no pull-to-refresh | — |
| FUNC1 | PASS | search (word/syn/ant with scope), A–Z scroller, sticky letters | — |
| FUNC2 | **FAIL** | 🟠 | Search with no match renders a **blank area** — no "No match for 'plenty'" + "Add 'plenty'" — in `019_search_synonym.png`/`020_search_antonyms.png` on API 37, API 36 and tablet (pixel scan: nothing below the filter row). Also the walkthrough's "search by synonym" step types "plenty", which matches nothing (synonym is "plentiful"), so search-by-synonym is never evidenced | debug `SearchScreen` no-results branch (render the empty state outside the LazyColumn when `list.isEmpty()`, and make sure `vm.run` result reaches `hits` — e.g. use `snapshotFlow{q to scope}.debounce().mapLatest{}` in the VM instead of delay inside LaunchedEffect); walkthrough: type "plenti", assert `match_count`, then type "zzzz", assert `search_add` |
| FUNC3 | PASS | delete with Undo (045), discard dialog | — |
| FUNC4 | **FAIL** | 🟠 | Backup (`Repo.exportJson`) holds words + schedule + daily log only — **mistakes list, quiz/exam history and pending suggestions are lost** on restore (spec "all words + progress"); "Merge" skips any word that already exists instead of merging new meanings/terms (`importJson`) | add `mistakes`, `results` arrays to `Backup` (version 2, keep v1 readable); on merge, union meanings/terms for existing words by normalized text |
| FUNC5 | PASS | daily reminder, quick quiz, remembered setup | — |
| FUNC6 | PASS | every key read outside Settings: theme/pureBlack/dynamicColor (`MainActivity`), dailyGoal (Practice/Progress/Worker), reminder (`App`, worker), autofill (Edit), quiz/exam prefs (QuizVm), recentSearches (Search) | — |
| FUNC7 | N/A | no erase/reset function (Import "Replace all" only replaces words) | — |

### SLOP — AI-made tells
| ID | Verdict | Evidence / fix |
|---|---|---|
| SLOP1 | PASS | teal seed #0B7A75; grep for baseline purple empty |
| SLOP2 | PASS | 2 `Brush.linearGradient` hits, both render the app icon (About, guide badge) — icon exemption |
| SLOP3 | **FAIL 🟢** | mixed icon families (Material Icons + Material Symbols) — fix = EXP9 |
| SLOP4 | **FAIL 🟢** | Practice rows and guide page 4 use icons in tinted 40dp circles with no colour meaning (`LeadIcon`, `PracticeScreen.kt:86-94`) — approved in DESIGN_SPEC §5.6 → fix (plain 24dp icon at fixed width) is a design change |
| SLOP5 | PASS | no card stacks (About 2 cards) |
| SLOP6 | PASS | Words root has no stat triplet; Progress tiles are spec'd content |
| SLOP7 | PASS | no greeting |
| SLOP8 | **FAIL 🟢** | chevrons on rows that don't open a screen: About "Developed by" (no-op click), email (external app), "Open-source licences" (dialog), "Auto-fill sources" (no-op) via `NavRow`; Settings "Daily goal" and "Reminder time" (dialogs) — fix: `NavRow(showChevron=false)` and no click for info rows; Settings rows' chevrons are drawn in mockup 16 → that part is a design change |
| SLOP9 | PASS | max one tag per row |
| SLOP10 | PASS | centring only in flashcard card and NotEnough interstitial |
| SLOP11 | PASS | ArrowBack only in top bars, search field, guide header |
| SLOP12 | PASS | haptics only on toggles/pickers, answers, thresholds |
| SLOP13 | PASS | `animateItem()` only |
| SLOP14 | PASS | sample words debug-only |
| SLOP15 | PASS | tab titles only on tab roots (no top bar there) |
| SLOP16 | PASS | no filler words; 0 "!" in guide strings |

### REL
| ID | Verdict | Evidence |
|---|---|---|
| REL1 | PASS | targetSdk 36; emulators API 37/36 only |
| REL2 | PASS | minSdk 26, compileSdk 37.1, 1.0.0 (1) |
| REL3 | PASS | v2 signature, committed debug key (personal; consistent across builds) |
| REL4 | PASS | 16 KB aligned |
| REL5 | PASS | About (043): "Developed by Sushant Kumar" + sushant.sare@gmail.com only, no phone/WhatsApp |
| REL6 | N/A | tag is created at delivery; CHANGELOG has 1.0.0 entry |
| REL7 | PASS | no privacy/offline claim lines (grep of strings + tokens E7 clean; "Saved. Details will be fetched when you're online." is functional) |

### Owner's standing rules
| Rule | Verdict | Evidence |
|---|---|---|
| About = name + email only | PASS | 043/050/057 |
| No clipboard features | PASS | grep empty; guide page 3 shows a "Copy" label only as a picture of the selection menu |
| No privacy/offline claims | PASS | REL7 |
| Zero deprecated Compose/Material elements | **FAIL** | EXP8 (SegmentedButton, 80dp NavigationBar, old NavigationRail) |
| Pure black switch in dark mode | PASS | Settings row shown when dark (037), guide page 6 (008) |
| First-launch animation + guide, fresh only, no show-again, no What's new | PASS | FUNC0 |
| Hidden Diagnostics via 5 taps | PASS (but externally reachable → SEC-PLAT5) | 044 |
| Every snackbar swipeable | PASS | `SwipeToDismissBox` around every `Snackbar` in the host (`AppRoot.kt:202-206`); swipe never runs the action |
| No Toasts in app UI | PASS | grep: only a comment |
| No exam names anywhere | PASS | grep TRE/BPSC/STET/CTET/UPSC in res + Kotlin: none (only a code comment "exam-style words" in debug seed — not user-visible) |
| Chips/segments equal side padding when selected | PASS (partial evidence) | no checkmarks (`icon = {}`, FilterChip without leadingIcon, PickChip padding 12/12); VIS8 evidence gap |
| Pull-to-refresh contained indicator | N/A | none |
| FUNC0b Next button shapes | PASS | FUNC0b |

---

## 3. Design rubric (android-ui-designer §36, 1–10; <8 = 🟠)
| Axis | Score | Why |
|---|---|---|
| Polish | 7 🟠 | clean tokens, but outlined segmented rows, mixed icon set, truncation at 2.0 |
| Consistency | 7 🟠 | two icon families, chevron meaning inconsistent, ⋮ menu differs from spec |
| States | 7 🟠 | search no-results blank, notification-denied state missing, silent auto-fill outcomes |
| Accessibility | 7 🟠 | 32dp interactive chips, no live regions, 2.0 truncation |
| Motion | 8 | expressive springs, morphing guide button correct, no container transform for search |
| Platform | 6 🟠 | deprecated nav bar/rail + segmented buttons, no list-detail, no keyboard shortcuts |
| Copy | 8 | plain, no exam names; some non-plural counts |
| Usability | 7 🟠 | dropped term input, mistakes quiz length, Clear list without confirm |
| Identity | 8 | teal scheme, relation chips, Roboto Flex emphasis, book_5 icon |

(Rubric FAILs are covered by the check IDs above; they are not counted again in the %.)

## 4. Scorecard categories (adapted from hamen/material-3-skill)
| Category | Score /10 |
|---|---|
| Colour | 9 |
| Typography | 8 |
| Shape | 8 |
| Elevation | 8 |
| Components | 5 |
| Layout | 7 |
| Navigation | 6 |
| Motion | 8 |
| Accessibility | 7 |
| Theming | 9 |

## 5. Needs real phone (not counted as PASS)
CQ4 lock/unlock during exam timer · CQ2 3-button-nav predictive back · CQ14 haptic feel · A11Y12 TalkBack speech · AD4 hardware keyboard/mouse · PERF8 flashcard swipe feel · T7 jank on a real GPU · T11/CQ10 reminder firing at the chosen time under Doze/OEM battery savers · "Add to VocabOne" from Chrome/PDF/Telegram (menu label, return to source app) · live auto-fill results from dictionaryapi.dev/Datamuse (sheet 05 never captured) · notification tap → Practice.

## 6. New feature ideas (separate from FAILs)
1. Long-press a list row → "Practise this word" one-card flashcard — faster drilling of a single tricky word.
2. Weekly accuracy-by-type sparkline in Progress — shows whether antonyms or reverse questions are the weak spot.

---
Scorecard categories adapted from hamen/material-3-skill (MIT). SLOP and UX11 adapted from draftbit/mobile-taste-skill (MIT).
