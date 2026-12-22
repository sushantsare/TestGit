Distribution: personal
# GymOne: vision notes (22 Dec 2026)
Size: large (floor 50). Asked: 51 excluding Question 0; floor met. AppArchetype: standard. Category: health/fitness. Style: Material 3 Expressive (settled by him; no style question).
## His vision (words)
"I was trying to build an app for my gym routine and training and looking for exercises and all... just copy the functionality... No any color schemes or anything. We are just building it in our Material 3 expressive way."
"let's first of all talk like all other things about the app and what and where things will look, and then the last that 3D modeling thing will be done... When every single thing, exercises and all are done, like in the routine."
Source of functionality: Gemini prompt (body-part library + search, Mon-Sun plan, add to day, reorder, muscle highlighting, front/back map, play/pause, 0.5x, scrubber). Ignore its styling, light-only and web rules.
## Answers
- Opens on Today's workout. Log weight and reps for every set, last session prefilled.
- One big swipe card per exercise, animation in top half. Below it only set rows; muscles, tips and count NOT chosen as always visible.
- Rest timer starts automatically after a set. Swap for similar exercise when machine is busy (do later / skip not chosen).
- Weight increase: app suggests, he decides. Entry: big plus/minus, tap number to type.
- Finish: summary compared with last time. About 60 min per workout.
- Tabs: Today, Plan, Exercises, Progress; settings from top corner.
- Progress: strength graph per exercise, sets per muscle per week, calendar and streak. Rest day keeps streak. PR celebration NOT chosen.
- Body: bodyweight with 75 kg goal; arm, chest, waist size. Photos and protein NOT chosen.
- Reminder: time customisable in settings. Cardio yes, warm-up before workout yes, stretching no.
- Missed day: ask him, do it now or move on.
- Backup: Google Drive. Name: GymOne.
- Rejected for v1: lock-screen card/timer, plate calculator, warm-up sets, exercise notes, PR celebration, progress photos, protein, widget, own exercises.
## Training facts
6 days, Sunday rest. No injuries. Gym has dumbbells, barbell, bench, squat rack/Smith, pull-up and dip bars, cables, lat pulldown, seated row, leg press, leg extension, leg curl.
Routine: APPROVED, see below.
## 3D
Method proven (MakeHuman CC0 + Blender Cycles; source in 3d-sample/). Done last, only for final exercise list. He has not yet given a verdict on the sample look.
## Rounds 8-13
- Exercises tab (his words: "on the top all section, leg, and all other point things... if he clicks into that exercise, then he can add it into... a particular day"): search, body-part chips All/Chest/Back/Shoulders/Biceps/Triceps/Legs/Core, extra filters Equipment, Favourites, Already in my plan. Exercise page has Mon-Sun toggle buttons. Adding uses default sets at once, repeats every week.
- Monday "new week" card at top of Today: last week's result, Continue or Change something; ignoring it continues the plan. Suggest swap only when stuck about 3 weeks. (He asked for a weekly ask; details suggested by Claude, he approved.)
- Plan tab: day buttons on top, that day's list below; hold and drag to reorder.
- Rest time by exercise type (2-3 min heavy, 60-90 s small), editable. Alert: vibration + short beep. Screen stays on in workout. Interrupted workout resumes; auto-finishes after 3 h idle.
- Warm-up: first card, 5 min timer, 3-4 moves for that day's muscles, skippable. Cardio: time only.
- Bodyweight asked weekly. Arm/chest/waist never asked, added by himself.
- English only. Own fixed colours (options as pictures).
- Animation loops on workout card; TAP = FULL SCREEN with a cross on top; cross returns to top-half layout. Full screen has pause, 0.5x and slider; exercise page has them too; workout card does not.
- Any past workout editable from calendar. Skipped/unfinished: ask him at finish.
- Only user: him. Success: 2-tap set logging, visible strength gains, learns form from model, stops missing workouts.
## Approved routine (3 sets each; first 2 weeks 2 sets)
Mon Push: barbell bench 6-8, incline DB press 8-10, cable fly 12, seated DB shoulder press 8-10, DB lateral raise 12-15, rope pushdown 10-12
Tue Pull: lat pulldown 8-10, barbell row 6-8, seated cable row 10-12, face pull 12-15, barbell curl 8-10, hammer curl 10-12
Wed Legs: squat 6-8, Romanian deadlift 8-10, leg press 10-12, leg curl 10-12, leg extension 12-15, standing calf raise 12-15
Thu Upper: incline barbell press 6-8, pull-ups max, one-arm DB row 8-10, cable lateral raise 12-15, incline DB curl 10, overhead cable triceps ext 10
Fri Shoulders+Arms: overhead barbell press 6-8, DB lateral raise 12-15, preacher curl 8-10, skull crusher 8-10, cable curl 12, straight-bar pushdown 12
Sat Full body (legs): Bulgarian split squat 8-10, hip thrust 8-10, leg curl 10-12, flat DB press 8-10, close-grip pulldown 10-12, hanging leg raise 10-15
Sun rest. 34 different exercises. Each also needs a swap alternative (list to be drafted).
## Open
- Google Drive backup method. Swap list. Verdict on 3D sample look.
## Swap alternatives (drafted, awaiting his OK): 18 extra exercises, library total 52
Used as swaps: DB fly, overhead DB triceps ext, chest-supported DB row, bent-over rear delt raise, DB curl, rope hammer curl, goblet squat, DB Romanian deadlift, calf press on leg press, concentration curl, close-grip bench, walking lunge, glute bridge, cable crunch, push-up, chest dip. Library only: plank, Russian twist. Other swaps reuse routine exercises (bench <-> flat DB press, pulldown <-> pull-ups, barbell OHP <-> DB press).
Drive backup: he reported Drive backup not working in Bahi Khata (after 1.1.0); must be tested on his real phone before relying on it.
## Confirmed 22 Dec 2026
He confirmed the full summary: 18 extra exercises (52 total), phone backup file as safety net beside Drive.
Warm-up moves: he asked whether they get 3D models too; told him yes. 8 new models (total 60): marching in place, torso twists (all days); arm circles, arm swings, shoulder rolls (upper days); bodyweight squat, leg swings, hip circles (leg days); push-up reused. Warm-up card auto-advances moves inside the 5 min timer; tap = full screen. Cardio: timer only, no model.
## Design picks
- Step 1b mood: LIVELY (picked over Balanced and Calm). Dials: expression 7, motion 6, density 4.
- Colours: GRAPHITE (hero #26313D, Start #9BE4FF on #00344A; light primary #1F5D78, dark primary #9BE4FF; seed 4F6B8A tonal spot). Rejected: cobalt, deep teal, lime.
- CardContrast: 3 (of 10), same for light, dark, pure black.
- App icon: D "Barbell on a flower shape" (Google Material Symbols fitness_center, Apache 2.0, on 8-lobe shape; #F4F8FB ground, #26313D shape, #9BE4FF barbell). Rejected: 1-6 first set; A, B, C, E, F.
- Layout boards sent: workout (all sets / one set at a time / side by side), exercises (text / list+pictures / grid), today (start middle / week on top / full poster).
- LAYOUTS PICKED: workout = 2 One set at a time (html/d/w2); Today = 1 Start in the middle (t1); Exercises = 2 List with pictures (e2). Rejected: w1, w3, t2, t3, e1, e3.
- Next: full mockups of every screen, element review per screen, then prototype. Screen list sent to him for confirmation.
## Full mockups v1 sent (36 screens; boards in blueprint/mockups, source design/html/gen_e.py)
Removed as duplicate before sending: calendar icon on Progress (streak row opens calendar). Pending: his element review, tablet/landscape and large-font renders, prototype, app-spec.md.
## No-equipment exercises (his request, 22 Dec 2026)
"there should be also some exercises in it which should include no equipment at all... if someone does filter out that". Mostly gym use; these are for special cases.
Proposed (awaiting OK): filter chip "No equipment" (replaces "Bodyweight"), plus "Bars" for pull-ups, dips, hanging leg raise. 12 new: pike push-up, diamond push-up, decline push-up, superman, reverse snow angel, reverse lunge, wall sit, single-leg calf raise, lying leg raise, bicycle crunch, mountain climber, burpee; bodyweight squat reused from warm-up. Already listed: push-up, plank, Russian twist, glute bridge. = 17 no-equipment, 65 exercises, 72 models.
Logging: reps only (no weight row); timed for plank and wall sit. Also proposed "No gym today" option on Today (not yet accepted).
## App size (he raised it, 22 Dec 2026)
Measured on pushdown sample, 72-frame rep at 600x750 on solid graphite: WebP frames 2.3 MB; H.265 crf24 91 KB (SSIM .995), crf28 63 KB; H.264 180 KB. Works because the hero background is fixed graphite in every theme, so no transparency is needed. Decision proposed: H.265 mp4, about 900 px wide, short keyframe interval (12) for the slider; estimate 15-20 MB for 72 models. Must check slider seeking on a real phone; H.264 is the fallback.
## 22 Dec 2026, later
- "No gym today": ACCEPTED. Small button on Today; swaps that day to no-equipment exercises for the same muscles, one day only, undoable, streak continues, plan and weights unchanged. Pull day: back moves plus core. Not yet drawn.
- 3D: he wants everything sharp, size does not matter (personal use). Render at full phone sharpness.
- SAVE CREDITS: no rendering, drawing or building until he says "build". Collect changes and redraw once.
- Still open: 12 new no-equipment exercises OK?, changes to the 38 screens, skip prototype?
- 12 no-equipment exercises: APPROVED (65 exercises, 72 models). 38 screens: APPROVED, no changes. Prototype: wanted, but later, only when he asks.
- STATUS: design approved, paused. Next when he returns: draw "No gym today" on screen 1/3, prototype when asked, app-spec.md, then build only on "build". Before building: raise the TestGit signing-key exposure he asked to be reminded about.
