# VocabOne — vision notes

Distribution: personal

## His vision (word for word)
> Hey, I wanted to build an app where I could store words, its sinos if possible, and its anto, right? Because I'm preparing for the English and it will be a lot of helpful for me. So, and it's specifically for TRE4, but you don't need to mention that in all those. Simply like, I hope you understand what I'm trying to ask you.

Note: built for his BPSC TRE 4.0 English prep, but the app must NOT mention TRE (or any exam name) anywhere.

Size judged: medium → floor 25 interview questions (29 asked).

## Q&A by area

### Purpose / users
- Users: just him (personal word notebook).
- Success: add a word in under 10 s; quiz starts in 1 tap from Practice; search instant with 2,000+ words; actually remembers words in the exam (revision schedule works).

### Data — what each word stores
- Word, synonyms, antonyms, English meaning, example sentence, part of speech.
- Multiple meanings: ONE entry per word, multiple meanings, each meaning with its own synonyms/antonyms (and its own part of speech/example).
- Expected size: 2,000+ words → fast A–Z jump scrollbar.
- Duplicates: warn and open the existing word.
- Organise: A–Z only (no lists/folders, no star, no visible mastery buckets).
- Backup: export/import to a file (one button in Settings). (He first skipped backup; agreed after being told of data-loss risk.)

### Adding words
- He types each word himself + auto-fill.
- Auto-fill: shows suggestions, he ticks which to keep (synonyms/antonyms).
- Auto-fill also fills meaning, example sentence and part of speech (all editable).
- Offline (my suggestion, accepted by default): everything works offline; a word added offline is saved at once with a "details pending" tag; when internet returns the app fetches suggestions in the background; next time he opens the word he ticks which to keep. Nothing added without his OK.
- Add word from any app: select text → "Add to VocabOne" in the text-selection menu (PROCESS_TEXT) — no clipboard use.

### Home / screens
- Home: A–Z word list + search bar.
- List row: word + part of speech, short meaning, first 2–3 synonyms (chips), first 2–3 antonyms (chips).
- Search by: the word itself, and any synonym or antonym (not meaning text).
- Bottom tabs: Words · Practice · Progress · Settings.

### Practice
- Practice types: MCQ quiz, flashcards, spaced revision.
- MCQ types: choose the synonym, choose the antonym, reverse (synonym shown → pick main word), Odd One Out (3 synonyms + 1 antonym).
- Quiz from synonyms too: each saved synonym can also become a question.
- Wrong options: from his other saved words + their synonyms AND antonyms as traps (both).
- Normal quiz length: choose 10 / 20 / 30 or custom.
- Feedback: right away (green/red) in practice; only at the end in exam mode.
- Timed exam mode: set number of questions, time limit, negative marking, question-type mix.
- Spaced revision: automatic smart schedule (wrong → tomorrow; right → 3, 7, 15, 30 days).
- Mistakes list: wrong words go in; removed after 3 correct answers in a row.
- Streak & daily goal; daily revision reminder notification. Goal + reminder time set in the setup guide (no fixed default).

### Look & feel / language / devices
- UI language: English.
- Name: VocabOne (package com.sushant.vocabone).
- Devices: phone only, portrait (tablet layout still built to standard).
- Analytics: on phone only (local crash log + Diagnostics).

## Picked features (v1)
Daily revision reminder · Mistakes list · Add word from any app · Odd One Out quiz · Streak & daily goal · Timed exam mode · Quiz from synonyms too · Backup export/import · Auto-fill with tick-to-keep.

## Rejected (do not suggest again)
- Built-in starter word list; import from Excel/CSV
- Hindi meaning field
- Fill-in-the-blank quiz
- Pronunciation/speaker button
- Home-screen widget
- "I know this" skip
- Word of the day
- Lists/folders, star/favourite, visible mastery levels
- Search by meaning text
- Dashboard or search-only home; 3-tab or Words·Revise·Quiz·Progress navigation
- Automatic weekly backup file
- Hindi / bilingual UI
- Other names: WordOne, Shabd, Synonym Box

## Design picks
- Style: Material 3 Expressive (seed teal #0B7A75). Rejected: Warm ledger.
- Liveliness: Balanced → Dials: expression 5 · motion 4 · density 5. Rejected: Calm, Lively.
- App icon: he asked for Material 3 Expressive icons, then "something clean, similar to #18", then asked to see Google's Material Symbols for study/books. Picked Material Symbol **book_5** (rounded, filled) in teal #1C6A65 on a white puffy 12-wave expressive shape, on a teal gradient background (#37647B → #1C6A65). Files: design/icon/app-icon.svg (+ foreground/background/monochrome).
- Rejected icon options: 1–6 (open book =/≠, wavy V badge, opposites arrow, flashcard A, equal bubble, ribbon mark), 7–12 (cookie ≠, clover book, sunny V, soft burst A, flower arrows, square cookie =), 13–18 (split pill, gem flashcards, arch book, wavy progress V, two-tone sunny V, puffy bulb — #18 liked as the style reference), 19–24 clean variants, and the other 45 study symbols.
- Layouts: Words = 1 · Chips (meaning + 2 synonym chips + 1 antonym chip per row, cookie letter headers, A–Z bar, extended "Add word" FAB). Practice = 1 · Due card + list (hero "N due" card with Revise now; Quick quiz / Practise mistakes / Exam mode list; streak line). Add word = 1 · Full screen form (word field with Auto-fill button inside, meaning cards with POS dropdown, definition, example, synonym/antonym chip inputs, "Add another meaning", Save top-right).
- Rejected layouts: Words 2 Compact, Words 3 Same/Opposite; Practice 2 Four tiles, Practice 3 One Start button; Add word 2 Quick sheet.
- Element review: all 19 screens + 6 guide pages approved as drawn ("All fine"; his skipped multi-select questions confirmed as fine).
- One standout per screen: Words = "Add word" button (filled teal FAB; letter headers quieted to plain teal letters); Practice = nothing, plain (due card in neutral container); Quiz screens = the question word; Flashcard = the big teal card; Progress = nothing, plain; all other screens plain.
- Prototype published: https://claude.ai/artifact/CUF1q7pdqLzyZZf4tdr5oJ (blueprint/prototype.html).
