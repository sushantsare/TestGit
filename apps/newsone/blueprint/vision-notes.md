# Current Affairs app — vision notes

Distribution: personal (he said: "I never want to publish that app on Play Store… it will always remain with me")
Size floor: Large (50+ interview questions)

## Original vision (his words)
"Since we are building our Vocab One app, right? So on that idea, can we build our current affairs app? But the question that arises in my mind is… from where we will be fetching the current affairs that will be relevant to my studies."
Later: worried about AI credit limits; asked whether the app can fetch content without any AI — agreed ("That sounds good").

## Agreed approach
- No AI. On-phone fetching: RSS feeds, WordPress /wp-json/, Jsoup page reading.
- Sources discussed: PIB, RBI press releases, AffairsCloud / Adda247, Drishti IAS (incl. Bihar news).
- WorkManager daily fetch, offline storage, site quizzes taken as MCQs, keyword-rule tagging, simple duplicate matching, per-source "failed today" notice.

## Interview

### Round 1 — purpose
- Exams to focus on: UPSC, RBI Grade B & banking, BPSC TRE / Bihar, IB ACIO & other one-day exams, and BPSC (typed in addition).
- Language: English only.
- First thing on opening daily: quick one-liners.
- How long to keep old news: "make this a toggle in the setting" (retention is a user setting).

### Round 2 — one-liners and reading
- Keep-old-news setting: wants a "Custom" choice as well as preset periods (default still to confirm).
- One-liners come from both: sites' own one-liner posts + each news headline as a one-liner.
- Tapping a one-liner opens the full note in the app (in-app reader).
- No exam filter — filter by topic only.

### Round 3 — topics, timing, alerts
- Keep-old-news default: answered "All" — read as keep everything (Forever) by default; choices 3 months / 6 months / 1 year / Forever / Custom.
- Topic filters: all groups — National, International, Economy, Banking, Polity, Schemes; Bihar as its own topic; Awards, Appointments, Sports, Important Days, Reports & Indices; Science & Tech, Defence, Environment.
- Fetch: automatic morning and night (routine) + pull to refresh any time.
- Notification: yes, one daily summary.

### Round 4 — quizzes
- Quiz style: let him choose each time (one-per-screen instant feedback, or full test with result at end).
- Quiz types: Today's quiz, Topic-wise, Mistakes quiz, Monthly / date-range test.
- Flashcards: yes, one-liners as a tap-to-reveal revision mode.
- Timer: optional, off by default.

### Round 5 — saving, search, backup
- Item actions: bookmark, add own note, highlight text in the note (no "mark as learned").
- Search: everything (one-liners, full notes, MCQs) with date and topic filters.
- Backup: both manual export/import file and automatic weekly backup to a chosen folder.
- PDF export: both date-range/monthly PDF and bookmarks PDF.

### Round 6 — sources
- Source management: on/off per source, per-source status (last fetch, items, OK/failed), priority order. No custom RSS adding.
- Duplicates: one item kept, with "also on" sources listed.
- Source label: only on the full note screen (with link to original).
- Images: saved for offline.

### Round 7 — home and navigation
- Home grouping: by date, newest first.
- Bottom bar: Home (one-liners), Quiz, Revise (flashcards + bookmarks). Search not in bottom bar (so it sits in the top bar).
- Home progress card: yes, plus a study streak.
- Read items: dimmed.

### Round 8 — name and extras
- App name: NewsOne.
- Widget: none.
- Shortcuts: long-press launcher shortcuts (Today's quiz / Flashcards / Search). No Quick Settings tile.
- Sharing: skipped (not chosen — no sharing unless he asks later).

### Round 9 — reader
- Reader adjustments: text size, line spacing, font choice, keep screen on.
- Move between notes: swipe left/right (same day).
- Linked MCQs at the bottom of a note when a fetched MCQ matches: yes.
- Read aloud: no.

### Round 10 — internet and storage
- Automatic fetch: any network.
- First launch fetch: last 7 days.
- Older month on demand: yes, pick a month to download.
- Source failure shown: small banner on Home + in the daily notification (status also visible in Sources screen per Round 6).

### Round 11 — quiz details
- Quiz length: he picks each time (10 / 20 / 50 / all).
- Result screen: score + time, review every answer, topic-wise accuracy, retry wrong ones.
- Stats screen: yes (accuracy trend, weak topics, quizzes taken).
- Mistakes quiz: a question leaves after 2 right answers in a row.

### Round 12 — revision
- Flashcard pool: by date range, by topic, smart repeat ("didn't know" cards come back sooner). Not bookmarks-only.
- Card style: question on front, flip for the fact.
- Daily revision reminder at a time he sets: yes.
- Streak counts a day if he read today's one-liners OR finished today's quiz.

### Round 13 — suggestions from research (picked)
- Picked: month archive calendar, weekly revision set (Sunday: week's one-liners + weekly quiz), important days calendar, static GK box, story threads, who's who table, numbers sheet, awards & sports tables.
- Rejected: exam countdown, daily goal.

### Round 14 — placement
- 4th bottom tab "Explore": story threads, who's who, numbers sheet, awards & sports, important days.
- Stats screen inside the Quiz tab.
- Notification permission asked later, when he turns on the daily summary in Settings (not in the setup guide).
- Static GK box: yes, built-in fact list updated with app versions.

Decided (not asked): AppArchetype: standard · Category: study/content · Search icon in top bar · Settings + Sources reached from top bar.
Questions asked: 54 (floor 50).

## Design picks
- Style: Material 3 Expressive (rejected: Warm ledger).
- Liveliness: Balanced (Dials: expression 5 · motion 4 · density 5). Rejected: Calm, Lively.
- Contrast feedback: wanted a bit more contrast between cards/rows and background; first try was too much; approved the halfway version (light: surface #F9F9FF, rows #E9ECF7, chips #D7DDED, progress card #CCD9FF; dark: bg #101216, rows #1C2026, chips #2A2D34; amoled rows #111111, chips #1F1F1F).
- Icon method (his rule): sum up the vision in one word ("news"), then search Material Symbols for icons that represent it, and build options from those. He rejected the first batch of 6 hand-drawn ideas (bolt on page, N in cookie, one-liner stack, globe with orbit, sunrise headline, flip card tick).
- Icon pick: Material Symbol "newspaper" (filled, rounded) inside the same white puffy shape as VocabOne's icon, on a blue gradient (#2D63C4 → #1A3F8C), symbol #1F4FA8, symbol sized exactly like VocabOne's book (same 35.2-unit box). Rejected: navy gradient, peach puffy, the generic Puffy-shape version.
- Pure black follows the new norm: page #000000, cards/rows #1A1A1A, chips/bars #262626.
- Layouts: Home = Compact list (slim progress bar with read/quiz/streak, topic chips, one-liners in one grouped card with coloured topic dots); Reader = Key facts first (one-liner hero, key facts box, full note, static GK); Quiz = Stacked options (numbered list, Why box, Skip / Next). Rejected: Home cards, Home swipe deck, Reader article, Quiz option tiles.
