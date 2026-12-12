# VocabOne — DESIGN_SPEC (handoff package, approved 12 Dec 2026)

Package `com.sushant.vocabone` · Distribution: personal · AppArchetype: standard · Category: study/content
**Style: Material 3 Expressive** · **Dials: expression 5 · motion 4 · density 5** (Balanced)
- Expression 5: branded content (teal scheme, grouped rows, relation chips, emphasized type); bars, nav and route transitions stay standard M3E components.
- Motion 4: `MotionScheme.expressive()` springs on components; one morphing shape (setup-guide Next button); no ambient motion.
- Density 5: 16dp margins, rows ≥ 64dp, 2dp grouped-list gaps.

The builder implements this package exactly. Mockups in `design/mockups/` are the visual source of truth (`<screen>__default__<theme>__<device>__f1.0.png`, themes light/dark/amoled, phone 360×800dp@3×, tablet 1280×800dp@2×). Prototype: `blueprint/prototype.html` (https://claude.ai/artifact/CUF1q7pdqLzyZZf4tdr5oJ).

## 1. Identity
- Mood words: focused, fresh, exam-ready, calm-confident.
- Seed #0B7A75 (teal), HCT tonal spot, tuned → `ui/theme/Color.kt`. Tertiary blue (#37647B family) only in the icon background gradient.
- Synonym = green family chip with `drag_handle` ("=") icon; antonym = red family chip with `swap_horiz` ("⇄") icon. Colour is never the only cue (icon + TalkBack "Synonym: x").
- Type: Roboto Flex (bundled variable TTF, `res/font/roboto_flex.ttf`, Latin subset — UI is English only). Emphasis family = wght 800 / wdth 115 for headlines, question word, scores.
- App icon (his pick): Google Material Symbol **book_5** (rounded, filled) in #1C6A65 on a white 12-wave puffy shape, on a #37647B→#1C6A65 diagonal gradient. Files: `icon/app-icon.svg`, `src/res/drawable/ic_launcher_{background,foreground,monochrome}.xml`, `mipmap-anydpi/ic_launcher(_round).xml`, `icon/play-icon-512.png`. Monochrome = book_5 glyph only. Notification icon = book_5 silhouette on its own 24dp grid (`ic_notification.xml`). Splash: Android 12 SplashScreen API, `windowSplashScreenAnimatedIcon=@drawable/ic_splash`, background surface (#F6FAF9 light / #0A0F0F dark).
- UI language: English only (his choice) → no `values-hi`. All text still in `strings.xml`. The app never names any exam.

## 2. Tokens (files in `src/ui/theme/`)
- `Color.kt` LightColors / DarkColors (+ Pure black via `toAmoled()` in Theme.kt) and `SemanticColors` (syn/ant containers, streak). Contrast: **132 pairs, 0 failing** (`contrast.md`), light/dark/amoled.
- `Type.kt` AppTypography (displaySmall 34 = question word & word page title; headlineLarge 28 = tab titles; titleMedium 16.5 = list word; bodyMedium 13.5 = row meaning; labelMedium 12 = chips/nav; labelSmall 11.5 caps = SYNONYMS/ANTONYMS captions).
- `Shape.kt` chips 8, cards/meaning 24, options 20, hero 28, flashcard 32, GroupShapes (20 outer / 4 inner).
- `Dimens.kt` `LocalSpacing` (4-pt scale + chipHeight 24 / inputChipHeight 32 / optionMinHeight 60 / fabHeight 64 / searchHeight 56 / azBarWidth 18 / contentMaxWidth 600 / listPaneWidth 440).
- `Motion.kt` tier 1 route fade (all 6 nav transitions incl. predictivePop*), tier 2 `AppGestureSpecs.settle()`, `AppEffects` (flip 320ms, setup morph 450ms), `rememberReducedMotion()`.
- `Theme.kt` `VocabOneTheme(themeMode, dynamicColor, amoled)` → `MaterialExpressiveTheme` + `MotionScheme.expressive()`. If `MaterialExpressiveTheme` is unavailable in the Compose BOM in use, fall back to `MaterialTheme(motionScheme = MotionScheme.expressive())` and record it here (EXP1).

## 3. Screen inventory & navigation
```
First launch (fresh install only): animated splash → Setup guide 1–6 → Words
Bottom nav (compact) / NavigationRail (≥600dp) via NavigationSuiteScaffold:
 Words ─┬─ Search (container transform from search bar, §42)
        ├─ Word page ── Edit word
        └─ Add word (FAB) ── Auto-fill suggestions (modal bottom sheet)
 Practice ─┬─ Revise (flashcards) → session summary snackbar → Practice
           ├─ Quick quiz setup → Quiz → Quiz result (→ Mistakes)
           ├─ Mistakes list → Quiz (mistakes)
           └─ Exam setup → Exam → Exam result → Review
 Progress ── Mistakes list
 Settings ── About ──(version ×5)── Diagnostics (hidden)
External: ACTION_PROCESS_TEXT "Add to VocabOne" → Add word (word prefilled, auto-fill started)
Notification tap → Practice (Revise)
```
Expanded (≥840dp): Words = list-detail (list pane 440dp | word page), Practice/Quiz/Settings/Progress centred at max 600dp. Phones: portrait locked (his answer); tablets rotate freely.

## 4. Signature element per screen (his picks in the element review)
| Screen | Signature | Notes |
|---|---|---|
| Words | **"Add word" extended FAB** (primary fill, 64dp, 20dp corners, bottom-right) | letter headers are quiet: plain primary letter + "N words" |
| Practice | none (plain) | due card uses surfaceContainer, only its button is filled |
| Quiz / Exam question | **question word** (displaySmall emphasis) | |
| Flashcard | **the big card** (primaryContainer, 32dp corners) | |
| Progress | none (plain) | streak card in surfaceContainer |
| All others | none | |

## 5. Per-screen specs (top → bottom). Mockup file in brackets.
### 5.1 Words [01-words, 01b-words-empty]
- Status bar inset. Search bar (M3E SearchBar, 56dp, full pill, surfaceContainerHigh): leading `search`, hint `search_hint`, trailing `more_vert` (menu: Export words, Import words, Settings). Tap → Search (§42 container transform).
- Count line `word_count` (bold number) 13sp onSurfaceVariant.
- LazyColumn grouped by first letter: sticky header row = letter (headlineSmall-ish 20sp, primary) + "N words" (labelMedium onSurfaceVariant). Items = `GroupedItem` (first/middle/last shapes, 2dp gaps): word (titleMedium) + POS (11sp italic primary) / meaning (1 line ellipsis bodyMedium onSurfaceVariant) / chip row: up to 2 synonym + 1–2 antonym `RelationChip`s on one line; chips that don't fit are removed whole from the end (measure with SubcomposeLayout or FlowRow(maxLines=1) with overflow). "Details pending" tag (labelSmall, tertiaryContainer) replaces the chip row while auto-fill is pending. Row tap → Word page; long-press → delete (snackbar Undo).
- A–Z fast scroller on the right edge (18dp wide, letters 9.5sp bold, current letter in 17dp primary circle). Drag scrubs with a letter bubble (tier 2), haptic tick per letter change. Hidden under 30 words. Content end padding 26dp so chips never sit under it.
- Extended FAB "Add word" (`add` icon). Collapses to icon-only while scrolling down, extends on scroll up (tier 3 spring).
- States: empty (EmptyState FIRST_TIME: 120dp Cookie9Sided badge primaryContainer with book_5 52dp, title/body, filled "Add word"); loading = nothing (Room is instant; no spinner); 2,000+ words: keys + contentType, Paging not needed under ~10k.
### 5.2 Search [02-search]
- Full-screen search view per §42 (opens from the search bar with G1.8 container transform, closes in reverse; predictive back shrinks it). Field 56dp lifted: back · query · clear.
- Filter: **connected button group** All / Synonyms / Antonyms (single select, selection changes colour only — fit: 328dp ÷ 3 = 109dp per segment; "Synonyms" at 14sp bold ≈ 68dp, at 2.0× ≈ 136dp → FitText floor 12/2 = 6sp-equivalent physical 12sp → fits at 1.4×, at 2.0× shrinks to physical 12sp ≈ 82dp ✓).
- Results as typed (FTS4, debounce 120ms): grouped items: word + POS / "Synonym match: **plentiful**" (match bold) / chip row. Count header `match_count`.
- Recent searches (max 5, each with ×), saved only on IME search or opening a result.
- No results: "No match for 'xyz'" + tonal button "Add 'xyz'" → Add word prefilled.
### 5.3 Word page [03-word-detail]
- Top app bar: back · (spacer) · `edit` · `more_vert` (Delete word → snackbar with Undo, returns to list).
- Title word displaySmall emphasis; meta line `meaning_count · added_on`.
- One card per meaning (surfaceContainer, 24dp): POS pill (secondaryContainer, 28dp) · definition bodyLarge · example italic onSurfaceVariant · SYNONYMS caption + wrap of large RelationChips · ANTONYMS caption + chips. A chip whose term is itself a saved word gets a trailing `chevron_right` 14dp and opens that word.
- Info row (surfaceContainerHigh, 20dp): `event_repeat` primary + "Next revision in N days · answered right N times".
- Expanded: shown in the detail pane.
### 5.4 Add / Edit word [04-add-word]
- Top bar: `close` · title "Add word"/"Edit word" · filled "Save" (enabled when word non-blank). Back/close with changes → dialog "Discard changes?" (Discard / Keep editing).
- Word field (64dp, surfaceContainerHigh, 16dp corners, titleLarge-ish 20sp bold) with trailing filled "Auto-fill" button (`auto_awesome`, 40dp). Duplicate check as you type (normalized): inline supporting text "'x' is already saved" + text button "Open".
- Meaning cards: POS exposed dropdown (pill) + delete icon (only if >1 meaning) · Meaning field · Example field (italic) · SYNONYMS input chips (× to remove) + dashed "+ Add" chip opening inline text input (IME Done adds) · ANTONYMS same.
- Text button "+ Add another meaning".
- Auto-fill states: loading = Auto-fill button shows M3E LoadingIndicator in place of icon; offline = snackbar `autofill_offline` and word saved with pendingAutofill; none = snackbar `autofill_none`; error = snackbar with "Try again".
### 5.5 Auto-fill suggestions [05-autofill-sheet]
- ModalBottomSheet (28dp top, drag handle). Title "Suggestions for 'x'", hint line. One block per meaning: switch row (keep this meaning) with POS · definition · example. SYNONYMS / ANTONYMS **filter chips without checkmark**: selected = filled syn/ant container, unselected = outline; same padding (12dp both sides) in both states, width never changes (§8.7 rule 5). Top 3 synonyms + top 2 antonyms preselected (most frequent first).
- Actions: Cancel (text) · "Add N selected" (filled). Merges into the editor (no duplicates).
### 5.6 Practice [06-practice]
- Title "Practice" headlineLarge; streak line (`local_fire_department` streak colour + `streak_line`).
- Due card (surfaceContainer, 28dp): count 48sp emphasis, `due_today`, filled "Revise now" (`play_arrow`). Nothing due → body `nothing_due`, button becomes tonal "Quick quiz".
- Grouped list: Quick quiz (`bolt`, subtitle from last settings) · Practise mistakes (`replay`, count) · Exam mode (`timer`). Leading icons in 40dp secondaryContainer circles; chevrons because each opens a screen. Fewer than 4 words → items disabled with supporting text `need_four_words`.
- Quick quiz row tap → setup; a long-press is not used. (1-tap start lives in setup's sticky Start button with remembered settings.)
### 5.7 Quick quiz setup [07-quiz-setup]
- Top bar close + "Quick quiz". Sections (primary 13sp bold labels): Questions = connected group 10/20/30/Custom (Custom → number dialog 5–100). Question types = filter chips (at least one). Words from = connected group All words/Due/Mistakes. Options = 2 switch rows (synonyms as questions; antonyms as traps). Sticky bottom filled "Start N questions" (56dp). Settings remembered.
- Fit: 4 segments: (328 − 6) ÷ 4 = 80.5dp; "Custom" 14sp bold ≈ 52dp; at 1.4× ≈ 73dp ✓; at 2.0× FitText. 3 segments "All words" ≈ 66dp of 108 ✓.
### 5.8 Quiz question [08-quiz-question, 08b-odd-one-out]
- Header: close (confirm "Leave this quiz?") · "7 / 20" · `flag` (mark for review). LinearProgressIndicator (M3E, 8dp, rounded).
- Type caption (labelSmall caps), question word displaySmall, hint (POS · definition, only for synonym/antonym types).
- 4 option rows (60dp min, 20dp corners, surfaceContainer): number badge 1–4 + text. Practice: tap = answer immediately → correct row syn colours + `check_circle`; chosen wrong row ant colours + `cancel`; explanation card ("Not quite"/"Correct" + one line). Odd one out: select then "Check". Bottom filled "Next"/"Check". Haptic: confirm on correct, reject on wrong.
- Wrong options per spec (other words + their synonyms; antonym as trap when enabled).
### 5.9 Quiz result [09-quiz-result]
- Score 56sp emphasis "16/20", line `result_line`. Stats row (3 grouped tiles): Correct (syn colour) · Wrong (ant colour) · To mistakes. Review list (wrong first). Bottom pair: tonal "Mistakes" · filled "Done" (fit: (328−10)/2 = 159dp ✓).
### 5.10 Flashcard [10-flashcard]
- Header close · "5 / 24 due" · empty slot. Progress bar.
- Card (primaryContainer, 32dp, 430dp tall): front = word 38sp emphasis + POS; tap flips (rotationY, AppEffects.FLIP_MS; reduced motion = crossfade) to back = definition + chips + "Tap card to flip". Horizontal swipe also answers (right = Got it, left = Missed; tier 2).
- Button pair: "Missed it" (ant container) · "Got it" (syn container), 56dp. Hint line with next interval. Session end → snackbar summary, back to Practice.
### 5.11 Exam setup [11-exam-setup]
- Questions 25/50/Custom · Time limit Per question/Total/None + row with value (edit dialog) · Negative marking Off/−1/4/−1/3/Custom · Question types chips · sticky "Start exam".
### 5.12 Exam question [12-exam-question]
- As quiz but: timer pill (errorContainer, `timer`, mm:ss; last 10 s pulses once per second unless reduced motion) in header right; selection only (sel = primaryContainer + primary border), no feedback; bottom pair Skip (tonal) · Next (filled). Time out → auto-skip. Leaving asks to confirm.
### 5.13 Exam result [13-exam-result]
- Net score with negative marking (e.g. 38.5/50), line `after_negative`; stats Correct · Wrong (−x) · Skipped; "By question type" grouped list with scores; pair Review · Done. Review = scrollable list of every question with your/right answer.
### 5.14 Progress [14-progress]
- Title; streak card (surfaceContainer): goal ring 76dp (CircularProgressIndicator, primary on track) with "14/20", streak headline, `to_goal`, week strip M–S (done days primary filled). Stats tiles Words · Mastered (interval ≥ 30 days) · Due today. "Needs work" → Mistakes list row. "Recent tests" grouped list (score right). Empty tests → `no_tests_yet`.
### 5.15 Mistakes [15-mistakes]
- Top bar back + "Mistakes" + more_vert (Clear list). Subtitle rule. Rows: word / "You chose: x" / 3 progress dots (syn colour = correct-in-a-row count). Sticky "Practise N mistakes". Empty: EmptyState CLEARED "No mistakes right now".
### 5.16 Settings [16-settings]
- Appearance: connected group System/Light/Dark (fit 3 × 108dp ✓) · Pure black switch (shown only when dark is active) · Use wallpaper colours (Android 12+ only).
- Daily goal & reminder: Daily goal (dialog: 10/20/30/50/custom) · Reminder switch + time (TimePicker dialog).
- Practice: Quiz defaults · Exam defaults · Auto-fill switch.
- Backup: Export words (SAF CreateDocument `vocabone-backup-YYYY-MM-DD.json`) · Import words (OpenDocument → dialog Merge / Replace all).
- About: About VocabOne (version).
- No "show setup guide again", no What's new.
### 5.17 About [17-about]
- Icon 96dp, name, "Version 1.0.0" (tap ×5 → Diagnostics, no hint), one-line description. Developer: Sushant Kumar · sushant.sare@gmail.com (name + email only). Word data: Auto-fill sources line; Open-source licences. No privacy/offline claim lines.
### 5.18 Setup guide [18-guide-1 … 6] (fresh installs only)
1 Welcome (book_5 96dp, first-launch animation: puffy badge scales in + book glyph draws, ~900ms once) · 2 Add a word (live mini editor) · 3 Add from any app (text-selection menu illustration) · 4 Practise your way (3 rows) · 5 Daily goal (connected group 10/20/30/50, sets the goal) · 6 Daily reminder (time picker value + "Allow notifications" → POST_NOTIFICATIONS request here; denied → `notifications_off`, reminder off).
- Skip (pages 1–4) top-right. Page dots bottom-left (active = 22dp pill).
- **Next button**: one `MaterialShapes` shape morphing with `Morph`, 72dp, primary fill, chevron upright, full 360° turn per step (reversed on Back), order: Pentagon → Cookie6Sided → Cookie7Sided → Sunny → Cookie9Sided → **Circle with check** on the last page.

## 6. State matrix (summary)
| Screen | Empty | Loading | Error | Offline | Permission |
|---|---|---|---|---|---|
| Words | FIRST_TIME | — | — | pending tag on rows | — |
| Search | no results + Add | — | — | works | — |
| Add word | — | Auto-fill indicator | snackbar + retry | snackbar, saved pending | — |
| Practice/Quiz | < 4 words disabled; nothing due | — | — | works | — |
| Progress | no tests line | — | — | works | — |
| Mistakes | CLEARED | — | — | works | — |
| Settings/Import | — | — | invalid file snackbar | — | notifications denied → reminder row shows "Turn on" |

## 7. Platform & behaviour
- Edge-to-edge, insets on all screens; predictive back enabled (`enableOnBackInvokedCallback`), tier-1 fade incl. predictivePop transitions.
- Snackbars: swipe left/right to dismiss (no action fired), still auto-timeout; one snackbar mock mid-swipe is not drawn — follow the rule.
- Haptics only for: A–Z letter change (tick), quiz correct/wrong (confirm/reject), flashcard swipe commit. None on plain taps/navigation.
- No pull-to-refresh anywhere (no remote list). No toasts in app UI. No clipboard features. Permission asked only in guide page 6 (or when enabling Reminder in Settings).
- No deprecated Material components (use NavigationSuiteScaffold, SearchBar/ExpandedFullScreenSearchBar of current M3E, ButtonGroup/connected buttons, LoadingIndicator, etc.). Experimental M3E APIs used: MaterialExpressiveTheme, ButtonGroup/connected toggle buttons, LoadingIndicator, MaterialShapes/Morph, ExtendedFloatingActionButton (M3E sizes) — opt in and list them in the build notes (EXP7).

## 8. Tight-control fit calculations (§8.7, 360dp, worst case incl. selected state)
| Control | Available per item | Label worst case | Result |
|---|---|---|---|
| Search filter (3) | 109dp | "Synonyms" 68dp@1.0, 95@1.4, 136@2.0 | fits 1.4×; FitText at 2.0× |
| Quiz questions (4) | 80dp | "Custom" 52 / 73 / 104 | fits 1.4×; FitText 2.0× |
| Words from (3) | 108dp | "Mistakes" 62 / 87 / 124 | fits 1.4×; FitText 2.0× |
| Time limit (3) | 108dp | "Per question" 86 / 120 / 172 | FitText from 1.4× (floor 12sp physical) — acceptable, no icon |
| Negative marking (4) | 80dp | "Custom" as above | ✓ |
| Theme (3) | 108dp | "System" 52 / 73 / 104 | ✓ |
| Result/exam button pairs | 159dp | "Mistakes"/"Review"/"Skip" | ✓ |
| Flashcard pair | 156dp | icon + "Missed it" 100 / 126 / 170 | 2.0× FitText |
| Bottom nav labels (4) | 90dp | "Practice"/"Settings" 50 / 70 / 100 | FitText 2.0× |
Selected states change colour only — no checkmarks in segments, no width change.

## 9. Data shown in mockups is sample content
Word list counts (2,148), streak (12), scores are samples for the mockups only.

## 10. Copy
All strings in `src/res/values/strings.xml` (plurals included). Sentence case, no exclamation-heavy copy, no filler words, no exam names.
