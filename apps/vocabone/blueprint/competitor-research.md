# VocabOne — competitor research (Dec 2026)

## Leading apps
| App | Key features | Notes |
|---|---|---|
| LangBlitz | Word of the day, smart flashcards & quizzes, FSRS spaced repetition; cards with definitions, examples, synonyms, antonyms, collocations, mnemonics | Rich word cards |
| Wozi | Flashcards + spaced repetition; meanings, synonyms, example sentences | Exam prep focus (TOEFL/IELTS/GRE) |
| WordPal | Daily goal, reminders, streaks, spaced repetition | Habit loop |
| Vocabulary.com | Adaptive MCQ game, user word lists, points/badges | Reviews: no opt-out for known words; wants offline lookup |
| Magoosh Vocabulary | Flashcards for exam words, free | Praised: simple, free, no ads |
| Antonyms & Synonyms Vocabulary (offline) | 16,500 words, synonyms+antonyms side by side, up to 8 syn / 6 ant, other meanings each with own syn/ant, Odd One Out, Exam Mode, flashcards, dark mode | Closest to his need; shows multi-meaning model |
| English Synonyms Antonyms (iOS) | Offline dictionary+thesaurus, lessons, exams, review mistakes, spaced repetition | |

## Industry patterns
- Spaced repetition (fixed intervals or FSRS), flashcards, MCQ with 4 options, Odd One Out, exam mode, streak/daily goal, reminders.
- Multiple meanings per word, each with its own synonyms/antonyms (offline syn/ant apps).
- Synonyms/antonyms colour-coded side by side.

## Pitfalls to avoid (from reviews)
- No way to skip/mark known words (he rejected the skip feature; mastery via schedule instead).
- Online-only lookup → VocabOne keeps everything offline; only auto-fill needs internet.
- Too gamey / too many ads → no ads, focused revision.

## Auto-fill data sources
- Datamuse API (api.datamuse.com/words?rel_syn= / rel_ant=): free, keyless, WordNet-based synonyms & antonyms, ~100k calls/day. Free non-commercial use — fine for personal app.
- Free Dictionary API (api.dictionaryapi.dev/api/v2/entries/en/<word>): meanings grouped by part of speech, definitions, examples, synonyms/antonyms per meaning. Use as primary for meanings; merge Datamuse syn/ant as extra suggestions.
