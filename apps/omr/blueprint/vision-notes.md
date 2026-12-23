# OMR: vision notes
Distribution: personal · AppArchetype: standard · Category: study/content (exam utility) · Size: medium (30 questions asked)

## His vision (his words)
- "This was my OMR app, which was built by Google AI Studio, but I wasn't satisfied with this... make it more functional... always we are using our material 3 expressive."
- "I will be having my question paper offline, but I would love to do these things online. So that's why no answers, answer key, and instant result in it."
- "That particular question paper which I will be using physically, you will also have the PDF of that. When the response sheet will be generated as a PDF in this app, I can simply put that PDF to you, and you can check for it, like how much did I score."
- "Only for me."

## Answers
**Use:** BPSC TRE papers on paper; bubbles filled in batches; success = filling is very fast.
**Sheet:** both views with a switch (scrolling rows / one question at a time); change freely, tap again clears; 5 options A-E; E is always a normal answer; one continuous list, no parts; one "review later" mark; jump to question number; filled bubble in the app's main colour; light tick on each fill.
**Timer:** countdown; locks and submits itself at zero; no time warnings (time-up itself still vibrates, see Decisions).
**Pause:** allowed, locks the sheet; PDF shows number of pauses. Leaving the app pauses; a call pauses; screen off keeps running. Notification says "Paused" with time left, tap to return. Screen stays fully on.
**Submit:** simple "Are you sure?"; says nothing about blanks; locked forever after submit.
**New test:** starts with the last test's settings. Fields: test name, paper set A/B/C/D, subject or class level.
**PDF:** share only, never saved to Downloads; PDF only, no image. Style unanswered: assumed real OMR sheet + plain answer list (told him).
**Past sheets:** open and share again only.
**Name:** OMR.

## Not picked (do not suggest again)
Answer key, scoring, negative marking, score trends, wrong-question list, saved patterns, note your score, time warnings, blank-row count, fill blanks with E, named parts, starting question number, image export, saving to Downloads, rename / search / delete past sheets, time per question (dropped: batches make it meaningless).

## Decisions made without asking
- UI in English. Vibration comes from the phone at time up, since the sheet closes itself.
- A call pauses when the call screen takes over; no phone permission is requested.
- Style: Material 3 Expressive (stated in his first message).

## Design picks
- Feel: Balanced (rejected: Calm, Lively). Main colour: deep teal, primary #00655D light / #35DDCE dark.
- Contrast board: white cards were kept in light mode, so its levels darken the page instead of the cards.
- Icon batch 1 shown: filled bubble, O with ink dot, answer sheet, pencil and bubble, tick of bubbles, bubble and timer.
- Icon: 4 · Pencil and bubble (design/icon/app-icon.svg, scaled to fit the safe zone). Rejected: the other five of batch 1.
- Card contrast: level 5. Light page #EAEFED, card #FFFFFF, controls #D9DEDC; dark #0F1414 / #262B2A / #353A39; pure black #000000 / #222222 / #2F2F2F.
- Icon locked. Layouts: sheet C Letter keys (bubbles in rows stay tappable), home C Start from home, one-question A Stacked answers. Rejected: sheet A/B, home A/B, one-question B.
- Mockups 1-24, tablet, landscape and sample PDF shown 23 Dec 2026. Element review: keep everything on every screen and in the PDF. Standout on the answer sheet: the A-E keys.
- One unfinished test at a time; home shows Resume / Discard while one is paused.
- Settings: theme, pure black, notifications, About. The sheet reopens in the last view used.
- Prototype: https://claude.ai/artifact/Ha1H9dN8hVyDxGX5TD8tzx (created 23 Dec 2026). Approval: waiting for "build".
