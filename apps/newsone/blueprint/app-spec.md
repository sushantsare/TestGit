# NewsOne — app spec

## 1. Vision brief
- **App name:** NewsOne
- **Pitch:** Daily exam current affairs as fast one-liners, full notes, quizzes and flashcards, fetched on the phone from official and exam sites with no AI.
- **User:** Sushant only (UPSC, RBI Grade B & banking, BPSC / BPSC TRE / Bihar, IB ACIO and other one-day exams).
- **Success:** today's one-liners ready every morning and night without touching anything; a quiz started in 2 taps; a broken source is obvious at once and never stops the others.
- Distribution: personal
- AppArchetype: standard
- Category: study/content
- Style: Material 3 Expressive
- Dials: expression 5 · motion 4 · density 5 (Balanced)
- Language: English only

## 2. Features
### v1
- **Fetch engine (no AI):** per-source readers — RSS (PIB, RBI), WordPress `/wp-json/` (AffairsCloud and other WordPress sites), Jsoup HTML readers (Adda247, Drishti IAS incl. Bihar news). Each reader isolated; one failing never stops others.
- **Schedule:** WorkManager runs morning (~7 AM) and night (~9 PM) on any network; pull to refresh any time (M3 Expressive contained loading indicator, haptic tick at release point, silent when nothing new).
- **First launch:** fetch last 7 days. **Download a month** on demand to fill the archive.
- **One-liners:** from sites' one-liner posts + every news headline. Grouped by date, newest first. Read items dimmed.
- **Duplicate merge:** title/text similarity; one item kept by source priority, "Also on" list.
- **Topic tags (keyword rules):** National, International, Economy, Banking, Polity, Schemes, Bihar, Awards, Appointments, Sports, Important Days, Reports & Indices, Science & Tech, Defence, Environment. Topic filter chips (no exam filter).
- **Reader:** full note with offline-saved images; source name + link to original; swipe left/right to next/previous item of the same day; linked MCQs at the bottom when a fetched MCQ matches; static GK box (built-in fact list); bookmark, own note, highlight text; adjust text size, line spacing, font; keep screen on.
- **Quizzes:** MCQs from site quizzes. Types: Today, Topic-wise, Mistakes, Date range/Monthly. Mode chosen each time: one-per-screen instant feedback or full test. Length picked each time (10/20/50/All). Optional timer (off by default). Results: score + time, review all, topic-wise accuracy, retry wrong. Mistakes quiz drops a question after 2 right answers in a row. **Stats** screen inside Quiz tab (accuracy trend, weak topics, quizzes taken).
- **Revise:** flashcards (question front, flip for fact) picked by date range or topic, smart repeat ("didn't know" comes back sooner); bookmarks; month archive calendar; weekly revision set every Sunday (week's one-liners + weekly quiz).
- **Explore (rule-based extraction):** story threads (related news over weeks by shared keywords), who's who (appointments: post → person → date), numbers sheet (ranks, %, amounts), awards & sports tables by month, important days calendar (built-in list + fetched items).
- **Home progress card:** today's read count, today's quiz score, study streak (a day counts if one-liners read OR today's quiz finished).
- **Search everything:** one-liners, notes, MCQs; date and topic filters.
- **Sources screen:** on/off per source, status (last fetch, items fetched, OK/failed), priority order (drag).
- **Failure notice:** small banner on Home ("AffairsCloud failed today · Retry") + line in the daily notification.
- **Notifications:** one daily summary ("42 new items · 10 MCQs ready"); daily revision reminder at a time he sets. Permission asked when he turns the summary/reminder on in Settings.
- **Retention setting:** 3 months / 6 months / 1 year / Forever / Custom; default Forever. Bookmarked and noted items are never auto-deleted.
- **Backup:** manual export/import file + automatic weekly backup to a folder he picks (SAF). Includes bookmarks, notes, highlights, quiz history, settings.
- **PDF export:** date range / month one-liners, and bookmarks.
- **Launcher shortcuts:** Today's quiz, Flashcards, Search.
- Settings, About (Sushant Kumar · sushant.sare@gmail.com), hidden Diagnostics.

### Later
- None chosen.

### Out of scope
- AI of any kind, widget, Quick Settings tile, read aloud, sharing, exam filter, mark as learned, custom RSS feeds, exam countdown, daily goal, login, Hindi content.

## 3. Screen map
```
First-launch animation → Setup guide → Home
Bottom nav: Home · Quiz · Revise · Explore
Home ─ top bar: Search, Sources, Settings
 ├─ One-liner → Reader (swipe) → linked MCQ
 ├─ Progress card → (streak detail sheet)
 ├─ Failure banner → Sources
 └─ Download a month (from overflow) → month picker
Quiz ─ Start sheet (type, mode, length, timer) → Quiz player → Results → Review / Retry
 └─ Stats
Revise ─ Flashcards setup → Flashcard player
 ├─ Bookmarks → Reader
 ├─ Month calendar → Day list → Reader
 └─ Weekly set → one-liners / weekly quiz
Explore ─ Story threads → Thread timeline → Reader
 ├─ Who's who · Numbers sheet · Awards & sports · Important days
Search → results (filters) → Reader / MCQ
Sources → Source detail (status log)
Settings → Fetch, Notifications, Retention, Reader defaults, Backup & export, Appearance (theme, Pure black), About → Diagnostics (hidden)
```

## 4. Screen specs (top to bottom; layouts finalised with mockups)
- **Home:** top bar (NewsOne, Search, Sources, Settings); failure banner if any; progress card (read X/Y · quiz · streak); topic chips (horizontal scroll); date sections (Today, Yesterday, 10 Dec…) of one-liner rows (one line + topic tag, dimmed when read; bookmark mark). States: first fetch loading (skeleton + progress per source), empty (no items yet · Fetch now), offline (cached + small offline note), all sources failed (error + Retry).
- **Reader:** top bar (back, bookmark, note, text settings); title; date + topics; images; body with highlights; "Also on" chips; source + Open original; static GK box; linked MCQs; swipe for next. States: images unavailable placeholder.
- **Quiz:** cards for Today / Topic / Mistakes / Date range with counts; Stats entry; start sheet. Player: progress, timer (if on), question, 4–5 options (number keys 1..N on keyboards), next. Results: score ring, time, topic accuracy bars, Review, Retry wrong. Empty: "No MCQs yet for today".
- **Revise:** Flashcards card (start), Weekly set card (Sundays highlighted), Bookmarks list, Month calendar. Flashcard player: front question, tap/flip, Knew it / Didn't know.
- **Explore:** list of five sections with counts; each opens its table/timeline; empty states explain they fill as news arrives.
- **Sources:** list with toggle, status dot, last fetch time, item count; drag handles for priority; Retry per source.
- **Settings:** grouped list as in screen map.

## 5. Design system
Filled by android-ui-designer; detailed source `design/DESIGN_SPEC.md`. Pure black option required.

## 6. Adaptive layout plan
NavigationSuiteScaffold, 4 destinations.
- Compact: bottom nav, single pane.
- Medium: navigation rail; Home/Search/Bookmarks show list + reader side by side when width allows.
- Expanded: rail; list-detail two-pane (list ↔ Reader; Sources ↔ detail; Explore section ↔ table); max content width ~720dp for reading.
- Rotation keeps quiz/flashcard progress and scroll; keyboard: number keys select options, arrows move cards/notes.

## 7. Quality standards
- Accessibility: labels on all icons, contrast ≥ 4.5:1, 48dp targets, works at 140%/200% font.
- Strings in resources (English).
- Privacy: no data leaves the phone except the fetch requests to sources; no keys.
- Performance: cold start < 1.5 s; fetch in background; images downscaled and cached; Paging for long lists; FTS for search.
- Reliability: per-source error isolation, plain-word errors with Retry; Room migrations; backups.
- Testing: every screen tested; fetch readers tested against saved sample pages; emulator Android 17 and 16 only; phone, tablet, landscape.
- Release: versionName/versionCode semver; targetSdk 36; signing keys in GitHub secrets.

## 8. Analytics & crash reporting
Local crash log + local usage counts; hidden Diagnostics (About → tap version 5×) with export. No Firebase.

## 9. Technical plan
- Package `com.sushant.newsone`; minSdk 26; Kotlin, Jetpack Compose, Material 3 (no deprecated components), MVVM.
- **Dependency wiring:** Hilt (many screens, several data sources).
- **Security:** MASVS L1.
- **Libraries:** OkHttp, Jsoup, an RSS parser (or XmlPullParser), kotlinx.serialization (wp-json), Room + FTS4, Paging 3, WorkManager, DataStore, Coil (disk cache), Glance not used, PdfDocument for PDF export.
- **Room tables:** Source(id, name, type, url, enabled, priority, lastRun, lastStatus, lastCount, lastError) · Item(id, sourceId, title, oneLiner, bodyHtml, url, publishedAt, fetchedAt, read, bookmarked, dupGroupId) · ItemTopic(itemId, topic) · ItemImage(itemId, url, localPath) · Note(itemId, text) · Highlight(itemId, start, end) · Mcq(id, sourceId, question, options, answerIndex, explanation, date, topic, linkedItemId) · QuizSession(id, type, mode, startedAt, durationMs, score, total) · QuizAnswer(sessionId, mcqId, chosen, correct) · MistakeState(mcqId, rightStreak) · Card(itemId, ease, dueAt, lastResult) · Extract(id, kind[thread|whoswho|number|award|sport|day], key, value, itemId, date) · StaticFact(topic, key, fact) · FetchLog(runId, sourceId, time, status, count, error).
- **Permissions:** INTERNET; POST_NOTIFICATIONS (asked when summary/reminder switched on, reason first); SCHEDULE_EXACT_ALARM not needed (WorkManager windows); storage via SAF only.
- **Background:** periodic morning + night work, constraints: network connected; month download as expedited one-time work with progress notification.
- **Readers:** one class per source implementing `SourceReader { fetch(since): Result<List<Item|Mcq>> }`; selectors kept in one config per source so a site change is a one-file fix.

## 10. Fixed rules
- Full-fledged app.
- About: Sushant Kumar · sushant.sare@gmail.com only.
- No clipboard features.
- First-launch animation + setup guide on fresh installs only; morphing-shape Next button (5+ sides, fewest→most, full turn per step, circle on last page); no "What's new".
- No privacy/offline claim lines outside permission screens.
- Pure black (AMOLED) option.
- Equal label padding on chips/segmented buttons/tabs in selected state.
- No deprecated Material elements.
