# VocabOne — app spec

## 1. Vision brief
- **Name:** VocabOne
- **Pitch:** A personal English word notebook: save words with meanings, synonyms and antonyms, auto-fill them in one tap, and revise them with flashcards, MCQ quizzes and timed exams on a smart schedule.
- **Target user:** Sushant (single user) preparing for English sections of competitive exams. The app never names any exam.
- **Success goals:** add a word in < 10 s · quiz starts in 1 tap from Practice · search instant with 2,000+ words · revision schedule makes words stick.
- Distribution: personal
- AppArchetype: standard
- Category: study/content
- Style: Material 3 Expressive
- Dials: expression 5 · motion 4 · density 5 (Balanced)

## 2. Features
### v1
1. **Word entry** — word + one or more *meanings*; each meaning has part of speech, English definition, example sentence, synonyms (chips), antonyms (chips). All editable.
2. **Auto-fill** — "Auto-fill" button on Add/Edit: fetches meanings, POS, examples (Free Dictionary API) and synonyms/antonyms (Free Dictionary + Datamuse rel_syn / rel_ant). Results shown as a suggestion sheet; he ticks which to keep. Never adds without his OK.
3. **Offline-first** — all features work offline except auto-fill. Word saved offline gets a "Details pending" tag; WorkManager (network constraint) fetches suggestions when online and stores them as pending suggestions; opening the word shows "Suggestions ready — review" sheet.
4. **Duplicate check** — typing a word already saved shows "Already saved" with Open button.
5. **A–Z word list** — rows show word + POS, short meaning, 2–3 synonym chips (green-family), 2–3 antonym chips (red-family); fast A–Z jump scrollbar with letter bubble; sticky letter headers; handles 2,000+ words smoothly (Paging/LazyColumn with keys).
6. **Search** — instant (FTS4 table) across word, synonyms and antonyms; results highlight which field matched ("synonym of Abundant").
7. **Add from any app** — ACTION_PROCESS_TEXT "Add to VocabOne": opens Add screen pre-filled with the selected word and auto-fill started. No clipboard.
8. **Flashcards** — word front; flip shows meanings, synonyms, antonyms; "Got it" / "Missed it" buttons feed the schedule.
9. **MCQ quiz (practice)** — types: choose synonym, choose antonym, reverse (synonym → main word), Odd One Out (3 synonyms + 1 antonym). "Quiz from synonyms too" option lets saved synonyms act as question words. Wrong options: other saved words + their synonyms, with antonyms used as traps. Length 10/20/30/custom. Instant green/red feedback, then Next. Number keys not applicable (Android). Result screen with review.
10. **Timed exam mode** — settings: number of questions (25/50/custom), time limit (per question or total), negative marking (off / −1/4 / −1/3 / custom), question-type mix. No feedback until end; result with score, accuracy, time, review of every question.
11. **Spaced revision** — automatic schedule per word (per meaning card): wrong → due tomorrow; correct → next interval 3, 7, 15, 30 days (then 60). "Revise due words" in Practice shows due count.
12. **Mistakes list** — every wrong answer adds the word; removed automatically after 3 correct in a row; "Practise mistakes" quiz.
13. **Streak & daily goal** — goal (words revised/day) and reminder time chosen in setup guide; streak counter in Progress.
14. **Daily revision reminder** — notification at chosen time: "N words due today"; skipped if goal already met.
15. **Progress tab** — streak, goal ring for today, total words, words mastered (≥30-day interval), due today, mistakes count, quiz history (last results), exam history.
16. **Backup** — Export all words + progress to a `.json` file (SAF), Import (merge or replace with confirmation).
17. **Settings** — theme (System/Light/Dark + Pure black), daily goal, reminder time & on/off, quiz defaults, exam defaults, auto-fill on/off, backup export/import, About.
18. **First-launch animation + setup guide** (fresh installs only): welcome → how adding/auto-fill works → practice modes → set daily goal → reminder time + notification permission → done. Morphing-shape next button per standing rule.

### Later
- (none chosen yet)

### Out of scope (rejected)
Starter word list, CSV import, Hindi meaning, fill-in-the-blank, pronunciation, widget, "I know this" skip, word of the day, lists/folders, star, search by meaning, Hindi UI, auto weekly backup.

## 3. Screen map
```
Splash/first-launch animation → Setup guide (fresh install only)
Main (bottom nav)
├─ Words (A–Z list + search)
│   ├─ Word detail → Edit word
│   └─ Add word (FAB) → Auto-fill suggestion sheet
├─ Practice
│   ├─ Revise due (flashcards) → session summary
│   ├─ Quick quiz setup → Quiz → Result → Review
│   ├─ Practise mistakes → Quiz → Result
│   └─ Exam mode setup → Exam → Result → Review
├─ Progress (stats, streak, history) → Mistakes list
└─ Settings → About → (version ×5) Diagnostics
External: text-selection "Add to VocabOne" → Add word
```

## 4. Screen specs (summary; mockups are the visual source)
- **Words:** top search bar ("Search words, synonyms, antonyms"); count line; sticky A–Z letter headers; rows (word, POS, meaning 1 line, syn chips, ant chips, "Details pending" tag if any); A–Z jump scrollbar right edge; FAB "Add word" bottom-right. Empty: illustration + "Add your first word". Search no-results: "No match — add 'xyz'?" button.
- **Add/Edit word:** word field (duplicate warning inline) + Auto-fill button; meaning cards (POS dropdown, definition, example, synonym chip input, antonym chip input); "+ Add another meaning"; Save in top bar. Auto-fill states: loading, offline ("Saved — details will be fetched when online"), no results, error + retry.
- **Auto-fill sheet:** grouped by meaning; checkboxes for definition/example; synonym and antonym chips toggle selected; "Add selected".
- **Word detail:** word, meanings with POS, definition, example, syn/ant chips (tapping a saved one opens it), schedule info ("Next revision in 7 days"), mistakes badge; Edit/Delete in overflow.
- **Practice:** "Due today: N" card with Revise button (primary); Quick quiz card (1-tap start with last settings + gear to change); Practise mistakes; Exam mode. Disabled states when < 4 words ("Add at least 4 words to start quizzes").
- **Quiz/Exam:** progress bar, question number, timer (exam), question prompt, 4 options (Odd One Out also 4), feedback colour (practice), Next; exit confirm.
- **Result/Review:** score, correct/wrong/skipped, negative-marked score (exam), list review.
- **Progress:** streak, today's goal ring, stat tiles, quiz/exam history list, Mistakes entry.
- **Settings/About:** as above; About = app name, version, "Sushant Kumar · sushant.sare@gmail.com".

## 5. Design system
See `design/DESIGN_SPEC.md` (approved 12 Dec 2026): M3 Expressive, seed teal #0B7A75, Roboto Flex, dials expression 5 · motion 4 · density 5, icon = Material Symbol book_5 on a white puffy badge over a teal gradient.

## 6. Adaptive layout plan
Phone portrait primary (rotation locked on phones). NavigationSuiteScaffold: compact bottom bar; medium rail; expanded rail + list-detail (Words list | Word detail) and max content width 840dp on quiz screens. State survives config changes.

## 7. Quality standards
TalkBack labels, 4.5:1 contrast (syn/ant chips never rely on colour alone — "Syn"/"Ant" labels or icons), 48dp targets, 140%/200% font. English strings in resources. Data: all on phone; only the typed word is sent to Datamuse / dictionaryapi.dev for auto-fill. Cold start < 1.5 s; search < 50 ms on 3,000 words. Room migrations planned; export/import backup. Tests: add/auto-fill/offline-pending, duplicates, search by synonym, each quiz type, exam timer + negative marking, schedule intervals, mistakes removal after 3, backup round-trip, PROCESS_TEXT entry.

## 8. Analytics & crash reporting
Local crash handler + local usage counts; hidden Diagnostics (About → version ×5). Nothing leaves the phone.

## 9. Technical plan
- Package `com.sushant.vocabone`; minSdk 26; target/compile SDK per pipeline (36+).
- Kotlin, Jetpack Compose, Material 3 (Expressive APIs where chosen), MVVM; dependency wiring: Hilt (≈14 screens, network + DB + scheduler).
- Room tables: `Word(id, text, textNorm UNIQUE, createdAt, updatedAt, pendingAutofill)`, `Meaning(id, wordId, pos, definition, example, order)`, `Relation(id, meaningId, type SYN|ANT, term, termNorm)`, `ReviewState(id, wordId, meaningId?, intervalDays, dueDate, correctStreak, lapses)`, `Mistake(wordId, addedAt, correctStreak)`, `QuizResult(id, mode, settingsJson, score, total, negScore, durationMs, takenAt)`, `QuizAnswer(resultId, …)`, `PendingSuggestion(wordId, json, fetchedAt)`, `DailyLog(date, revisedCount)`; FTS4 over word text + relation terms.
- Network: Ktor or Retrofit + kotlinx.serialization; Datamuse + Free Dictionary API; no keys.
- Background: WorkManager — pending auto-fill (network constraint); daily reminder (exact-ish via WorkManager periodic + time window).
- Permissions: INTERNET; POST_NOTIFICATIONS (asked in setup guide reminder step — core for reminder); no storage permission (SAF for backup).
- Security level: L1.
- Versioning: 1.0.0 (1).

## 10. Fixed rules
Full-fledged app · About = Sushant Kumar · sushant.sare@gmail.com only · no clipboard features · first-launch animation + setup guide (fresh installs only, no What's new) · no privacy/offline claim lines outside permission screens · Pure black option · no deprecated Material elements · M3 Expressive contained loading indicator for any pull-to-refresh · equal label padding in selected chips/tabs.
