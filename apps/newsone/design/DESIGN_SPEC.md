# NewsOne — DESIGN_SPEC (handoff package, approved 23 Dec 2026)

Package `com.sushant.newsone` · Distribution: personal · AppArchetype: standard · Category: study/content
**Style: Material 3 Expressive** · **Dials: expression 5 · motion 4 · density 5** (Balanced)
- Expression 5: branded content (blue scheme, grouped rows, one-liner hero, emphasized type for numbers/titles); bars, nav and route transitions stay standard M3E components.
- Motion 4: `MotionScheme.expressive()` springs on components; one morphing shape (setup-guide Next button); pull-to-refresh with the M3E contained loading indicator (G3.1) + haptic tick at the release point, silent when nothing new; no ambient motion.
- Density 5: 16dp margins (reader 20dp), settings/explore rows ≥ 64dp, one-liner rows ≥ 48dp, 2dp grouped-list gaps.

The builder implements this package exactly. Mockups in `design/mockups/` are the visual source of truth (`<screen>__default__<theme>__phone__f1.0.png`, phone 360×800dp@3×). Prototype: `blueprint/prototype.html` (https://claude.ai/artifact/RDib7hHKGfDymCoSe3VojB).

## 1. Identity
- Mood words: quick, factual, exam-ready, calm-confident.
- Seed #2457B8 (blue); tertiary orange family for topic tags, streak and accents. **Card contrast:** his approved "halfway" level — light rows #E9ECF7 / chips #D7DDED on #F9F9FF; dark rows #1C2026 / chips #2A2D34 on #101216; pure black page #000000, cards #1A1A1A, chips/bars #262626 (Dec 2026 ladder, `toAmoled()` in Theme.kt). No contrast setting in the app.
- Type: Roboto Flex (bundled variable TTF, `res/font/roboto_flex.ttf`, Latin — UI is English only). Emphasis family = wght 800 / wdth 115 for tab titles, the read count, the score and the one-liner hero.
- App icon (his pick): Material Symbol **newspaper** (rounded, filled) #1F4FA8 inside VocabOne's white puffy shape, on a #2D63C4→#1A3F8C diagonal gradient; symbol sized exactly like VocabOne's book (`translate 36.4, scale 0.036667`). Files: `icon/app-icon*.svg`, `src/res/drawable/ic_launcher_{background,foreground,monochrome}.xml`, `mipmap-anydpi/ic_launcher(_round).xml`. Monochrome = newspaper glyph only. Notification icon = newspaper silhouette on its own 24dp grid (`ic_notification.xml`) — render it on light and dark status bars before release. Splash: SplashScreen API, `windowSplashScreenAnimatedIcon=@drawable/ic_splash` (blue puffy + white glyph), background = surface.
- UI language: English only (his choice) → no `values-hi`. All copy in `strings.xml`.

## 2. Tokens (`src/ui/theme/`)
- `Color.kt` LightColors / DarkColors, `SemanticColors` (correct/wrong containers, streak, source ok/failed, 15 topic dot colours). Key pairs checked: 21 pairs, 0 failing (all ≥ 5.4:1).
- `Type.kt` AppTypography: displaySmall 40 = result score; headlineLarge 28 = tab titles ("NewsOne", "Quiz", "Revise", "Explore"); titleLarge 20 = reader one-liner hero & quiz question (emphasis); titleMedium 16.5 = card titles; bodyLarge 16 = reader body (line height 1.6×, user-adjustable); bodyMedium = one-liner rows 14.5; labelMedium = chips/nav.
- `Shape.kt` tags 8 · banners/progress bar/options 20 · boxes 24 · hero & sheets 28 · flashcard 32 · GroupShapes 22 outer / 6 inner · `OneLinerCardShape` 24.
- `Dimens.kt` `LocalSpacing` (adds readerMargin 20, topicDot 10, progressBarHeight 52, chipHeight 36, oneLinerRowMin 48, buttonHeight 56, contentMaxWidth 720, listPaneWidth 420).
- `Motion.kt` tier 1 route fade (all 6 nav transitions incl. predictivePop*), tier 2 `AppGestureSpecs.settle()` (flashcard drag, sheets, snackbar swipe), `AppEffects` (flip 320ms, setup morph 450ms), `rememberReducedMotion()`.
- `Theme.kt` `NewsOneTheme(themeMode, dynamicColor, amoled)` → `MaterialExpressiveTheme` + `MotionScheme.expressive()` (fallback per EXP1 if unavailable; record it here).

## 3. Screen inventory & navigation
```
First launch (fresh install only): animated splash → Setup guide 1–5 → Home (first 7-day fetch running)
NavigationSuiteScaffold (bar < 600dp, rail ≥ 600dp): Home · Quiz · Revise · Explore
Home ─ top bar: Search · Sources · Settings
 ├─ one-liner row → Reader (swipe left/right = next/previous item of the same day) → linked MCQ (inline)
 ├─ failure banner "Retry" → retries that source; banner tap → Sources
 └─ pull to refresh
Search (opens with §42 container transform from the search icon) → Reader / MCQ in a one-question sheet
Sources → Download a month (bottom sheet)
Settings → Keep old news (dialog: 3/6 months, 1 year, Forever, Custom → number + unit) · Theme · Reader text (sheet) · Backup & restore · Export PDF · About ──(version ×5)── Diagnostics (hidden)
Quiz → Start sheet (mode, length, timer) → Quiz player → Results → Review (player in review mode) / Retry wrong
     → Stats (top-right icon and Stats card — he kept both in the element review)
Revise → Flashcards (filter sheet: date range, topic) · Weekly set (week's one-liners + weekly quiz) · Month calendar → day list → Reader · Bookmarks list → Reader
Explore → Story threads → Thread timeline → Reader · Who's who · Numbers sheet · Awards & sports · Important days
Launcher shortcuts: Today's quiz · Flashcards · Search. Daily summary notification → Home. Revision reminder → Flashcards.
```
Expanded (≥ 840dp): Home/Search/Bookmarks/Calendar = list-detail (list 420dp | Reader); Sources = list | source detail; Explore = section list | table; quiz and flashcards centred at max 720dp. Phones rotate; state survives rotation.

## 4. Signature element per screen (his picks)
| Screen | Signature |
|---|---|
| Home | the one-liner list (one card, coloured topic dots, read rows dimmed) |
| Reader | the one-liner hero card (primaryContainer, 28dp) |
| Quiz tab | Today's quiz card (primaryContainer hero) |
| Results | the score ring |
| Revise | Flashcards card (primaryContainer hero) |
| Flashcard | the big card (32dp) |
| Setup guide | morphing Next button |
| All others | none (plain) |

## 5. Per-screen specs (top → bottom). Mockup in brackets.
### 5.1 Home [01-home, 01-home-empty, 01-home-offline, 19-home-snackbar]
- Top bar: "NewsOne" headlineLarge emphasis; icon buttons Search, Sources (rss_feed), Settings — 48dp circles.
- Failure banner (only when a source failed in the latest run): errorContainer, 20dp, `error` icon + "<Source> failed this morning/night" + text button "Retry". One banner lists one source; two or more → "2 sources failed today".
- Slim progress bar (52dp, primaryContainer, 20dp corners): `task_alt` + "32 / 48 read · quiz 8/10" + right side `local_fire_department` (tertiary) + streak number. Tap → nothing (not a button). Streak counts a day if that day's one-liners were all opened OR that day's quiz was finished.
- Topic chips: G2.3 connected button group, single select, horizontal scroll, 36dp; "All" + 15 topics; selection changes colour/shape only, never width (§8.7; reserve no checkmark).
- Date sections, newest first: heading "Today · Sat 12 Dec" (titleMedium emphasis, primary) + "48 items". Then one `OneLinerCardShape` card (surfaceContainer) holding that day's one-liners as rows: 10dp topic dot (topic colour) + text (bodyMedium 14.5, up to 3 lines), 1dp dividers (surfaceContainerHighest). Read rows: text onSurfaceVariant at 62% alpha. Row tap → Reader. Long-press → bookmark toggle with snackbar "Bookmark removed · Undo".
- Paging 3; sticky date headers not needed.
- States: first fetch [01-home-empty] = centred newspaper blob + "Fetching your first week" + per-source rows (green dot + count / blue "Fetching…" / grey "Waiting"); offline [01-home-offline] = grey bar (surfaceContainerHighest) "No internet · showing saved news · Retry"; no items today = EmptyState "Nothing yet today"; all sources failed = errorContainer banner + Retry.
- Snackbars: swipe left or right to dismiss (tier 2 follow + fade), auto-timeout; swiping does not trigger the action.

### 5.2 Reader [02-reader]
- Top bar: back · `format_size` (Reader text sheet: size 4 steps, line spacing 3 steps, font Roboto Flex / serif fallback, Keep screen on switch) · `edit_note` (own-note sheet) · `bookmark` (outlined ↔ filled primary).
- One-liner hero card (primaryContainer, 28dp, 18dp padding): "ONE-LINER" labelSmall caption; one-liner (titleLarge emphasis); meta "Topic · date · from <source>, also on <sources>" — source names are links (Open original).
- Key facts box (surfaceContainer 24dp, `format_list_bulleted` + "Key facts" primary): shown only when the source note has a fact list/table, or rule-based extraction finds ≥ 2 "label: value" facts; else hidden.
- "Full note" heading + body (bodyLarge, 1.6×, readerMargin 20dp), offline images (24dp corners, tap → full-screen pinch zoom), user highlights (long-press text → Highlight; tertiaryContainer background).
- Static GK box (`lightbulb`): built-in facts matched by keyword (RBI, SEBI, ISRO, states…); hidden if no match.
- Linked question box (`quiz`): when a fetched MCQ matches the item; options as chips; tap shows right/wrong in place.
- Swipe left/right (HorizontalPager) = next/previous item of the same day; marks item read on open.

### 5.3 Search [03-search]
- §42 pattern: container transform from the Home search icon; 56dp field (back · text · clear); filters: type connected group (All, One-liners, Notes, MCQs) + date chip (date-range picker) + topic chip (menu). Result count. Results grouped list: text with match bold, meta "Type · Topic · date". Recent searches (max 5, ×) when empty. Room FTS4.

### 5.4 Sources [04-sources, 18-download-month]
- Top bar: back, "Sources", refresh (runs all now). Hint line. Grouped list rows: drag handle (reorder = priority) · status dot (ok green / failed red / off grey) · name + "OK · 7:02 AM · 41 items · 10 MCQs" or "Failed · 7:03 AM · page layout changed" · switch. Row tap → Source detail (last 10 runs log). "Download a month" row → bottom sheet: year, 4×3 month grid (months already saved shaded), estimate line, filled "Download September" button → expedited work with progress notification.

### 5.5 Settings [05-settings]
Groups exactly as mocked: Fetching (Automatic fetch switch; Keep old news → dialog), Notifications (Daily summary switch, Revision reminder switch + time picker — switching either on asks POST_NOTIFICATIONS with the reason line first), Appearance (Theme segmented System/Light/Dark in a dialog; Pure black switch shown only in dark; Reader text), Your data (Backup & restore → manual export/import + weekly auto backup folder via SAF; Export PDF → date range or bookmarks), About (version + "Sushant Kumar · sushant.sare@gmail.com"; tap version 5× → Diagnostics). No privacy/offline claim lines.

### 5.6 Quiz tab [06-quiz] and Start sheet [07-quiz-start]
- Title "Quiz" + `insights` icon (Stats). 2-column grid: Today's quiz hero (full width, primaryContainer: "10 MCQs ready · from …"), Topic-wise, Mistakes (count to fix), Date range, Stats. Recent list (score % in primary).
- Start sheet (modal bottom sheet): mode connected group "Instant check | Full test"; questions "10 | 20 | 50 | All"; Timer row switch (30 s/question); filled Start. Topic-wise first shows a topic picker; Date range first shows a date-range picker.

### 5.7 Quiz player [08-quiz-player] · Results [09-quiz-results] · Stats [10-stats]
- Player: close (confirm leave only if ≥1 answered) · timer (if on) · flag (mark for review) · 8dp progress bar · "Question 4 of 10 · Economy" · question (titleLarge emphasis) · options (60dp min, 20dp, number circle + text; keys 1..N select) · Instant check: tap shows green (correctContainer) / red (errorContainer) + "Why" box if the source has an explanation. Full test: selection only (primaryContainer), result at the end. Bottom: Skip (tonal) + Next (filled) / Finish.
- Results: "16 of 20", score ring (primary on surfaceContainerHighest track) with time, By topic bars, Review all (tonal) + Retry N wrong (filled). Mistakes quiz rule: an MCQ leaves the mistakes pool after 2 right answers in a row.
- Stats: hero "Last 30 days · accuracy · quizzes"; accuracy trend line (Canvas, primary); weak topics bars (lowest 3).

### 5.8 Revise [11-revise] · Flashcards [12-flashcards] · Calendar [13-calendar]
- Revise: Flashcards hero ("18 due today · smart repeat"), Weekly set (ready Sunday, the week's one-liners + weekly quiz), Month calendar, Bookmarks list (count).
- Flashcards: close · `tune` (filter: date range, topic) · progress · card (primaryContainer 32dp): topic tag + question (rule-built from the one-liner: number/name/place blanked into "How many…/Who…/Where…"; fallback = headline as question, full one-liner as answer) · tap or swipe up to flip (AppEffects flip, reduced motion → crossfade) · Didn't know / Knew it. Smart repeat: simple Leitner boxes (1, 2, 4, 8, 16 days).
- Calendar: month title, prev/next, 7-column grid (days with items shaded surfaceContainer, selected = primary), selected day heading "48 items · quiz 8/10", that day's one-liner card.

### 5.9 Explore [14-explore] · Thread [15-thread] · Who's who [16-whoswho]
- Explore grouped list: Story threads, Who's who, Numbers sheet, Awards & sports, Important days — each with count / next item, chevron.
- Thread: timeline (3dp line, primary dots) of dated updates; tap → Reader. Threads = items sharing ≥ 2 keyword tokens from a curated list (repo rate, GDP, Bihar…) within 12 months.
- Tables (Who's who, Numbers, Awards & sports): search + topic chips + 3-column table (Post · Person · Date / Figure · What · Date / Award · Winner · Date). Rows tap → Reader. Built by regex rules at fetch time (appointed/takes charge/named; ranks/%/₹ amounts; wins/awarded).
- Important days: built-in list for the year + items tagged Important Days; next day first.

### 5.10 Setup guide [17-guide-1, 17-guide-2, 17-guide-5]
5 pages: Welcome · Pick your sources (switches, real setting) · When to fetch (shows the two times; switch for automatic fetch) · Keep old news (the same options as Settings) · All set (starts the first fetch, goes to Home). No permission requests in the guide (notifications are asked from Settings). Next button: one MaterialShapes shape morphing Pentagon → Cookie6Sided → Cookie7Sided → Sunny → Circle (last page, tick), full 360° turn per step, reversed on Back, chevron upright. Skip on page 1, Back after. Fresh installs only; no "show again", no What's new.

## 6. Notifications
- Channel "Daily summary" (default importance): "42 new items · 10 MCQs ready" (+ " · Drishti IAS failed" if any) after the night run, at most once a day. Channel "Revision reminder": at his chosen time, "Time to revise · 18 cards due". Channel "Downloads": progress for Download a month (silent). Small icon `ic_notification`.

## 7. Banned-list and checks
SLOP list clean (no greeting header, no stat triplet, no tinted icon circles on every row, chevrons only on rows that open screens). Snackbars swipeable. No deprecated components. Every screen tested (his rule), emulator Android 17 + 16 only.
