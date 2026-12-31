Distribution: personal
# CueOne vision notes (31 Dec 2026)
## His vision, word for word
"we don't need that overlay type of app, right? What I need is now an app which basically works in like half of the screen will be the camera preview and half of the screen will be the teleprompter, right? And in that you can decide, like, the background will be black and text will be white, and if background is white then the text will be black. Colors can be like selectable for each and everything. And yeah, like if the camera is in the vertical position, then like you can choose where like camera feed will be, where in the top half or the bottom half. And when the phone is in horizontal, like you want to shoot horizontal videos, then the same thing also should happen, like whether you want to keep the camera feed on the left or on the right."
Size: medium (floor 25 questions). No building until he says "build".
## Answers (question 0 not counted)
Round 1
1. Saved video: he asked which ratio uses the sensor most; settled in Q4
2. Script movement: app asks Auto (follows voice) or Manual (steady speed / finger)
3. Kept from earlier: name CueOne, Glowing half icon, Material 3 Expressive. NOT kept: "no saved scripts"
Round 2
4. Shape: 9:16 default with 3:4 button (horizontal 16:9 with 4:3); full normal video, script never in it
5. Saved list of scripts: open, edit, reuse, delete
6. Front and back cameras, opens on front
7. He picks resolution and fps, only supported ones shown
Round 3
8. All script text looks the same (REJECTED: lit word, lit line)
9. Reading line stays close to the lens
10. Record: 3-2-1, then record + auto or manual scroll as per settings
11. Mistakes: swipe script back, keep recording (REJECTED: pause/resume, restart take, record in parts)
## Earlier behaviour picks (overlay version)
Hinglish, Hindi, English; off-script = wait then catch up; repeated line = stay, he swipes back; finger scrolling always possible.
Round 4 (from research)
12. Text: size, width, line spacing (REJECTED: mirrored text)
13. Recording: mic choice + level; Bluetooth remote / volume keys (REJECTED: stop at script end, time left)
14. Camera: focus/brightness lock, grid, zoom, stabilisation toggle
15. Add scripts: type/paste, open file (REJECTED: share from another app, folders)
Round 5
16. Opens on list of scripts
17. Vertical/horizontal chosen with a button (REJECTED: automatic turning)
18. Half and half by default, divider can be dragged
19. After stop: save to gallery, small preview (watch, share, delete)
Round 6
20. Front video saved unmirrored; preview mirrors
21. Volume keys/remote: he assigns each key
22. Ready colour pairs + any custom text/background colour
23. Script settings on a separate Settings page (REJECTED: panel on camera screen)
Round 7
24. Speed changes only in Settings (REJECTED: -/+ buttons on camera screen)
25. (moot) Auto failure behaviour: no voice following any more
26. VOICE FOLLOWING DROPPED, his words: "I don't need that listening thing. It should scroll automatically at a very steady pace, or else I will use manual scrolling." Supersedes Q2 and all earlier voice picks. No voice test needed.
27. Interruptions, his words: "As soon as I hit the record button on the camera, D&D should be activated."
Interview floor (25) met.
## Assumptions told to him in the summary
- DND restored to its previous state when recording stops; needs Android's Do Not Disturb access
- Any forced stop still saves the video
- Finger scroll works in Auto too, then steady scroll continues from there
- At the last line the text stops, recording continues until he stops it
- Auto/Manual choice lives in Settings (from Q10)
NEXT: he confirms summary -> app-spec.md -> android-ui-designer (style + icon already picked): liveliness, card contrast, layouts, mockups, element review, prototype, build gate.
BEFORE BUILD: raise TestGit old-keystore exposure again (he asked for this).
## Design picks
- 1b liveliness: 2 Balanced (REJECTED: Calm, Lively). Dials expression 4, motion 4, density 5. Seed #0B86A8, tonal_spot, spec 2025. Boards in design/boards/.
- CHANGED: liveliness is now CALM (he first picked Balanced, then changed his mind). Dials expression 3, motion 3, density 5.
- 1c card contrast: level 2 for light, dark and pure black.
- 3 layouts: camera = B Essentials (REJECTED: A Both sides, C With names); script list = 2 Short list (REJECTED: 1 first line, 3 note cards); vertical default = camera bottom, script top.
- 4 element review: screens 1-4 keep everything; screen 5 keep everything; options all stay in the options sheet; recording keeps Cancel (3-2-1), timer and sound level. Settings/guide/standout questions: asked, no answer received yet.
- settings: keep everything. Guide: all steps stay. Standout: camera = record button; Scripts = + button.
NEXT: step 5 prototype, then the build Yes/No gate (mention TestGit keystore exposure there).
- 3:4 vertical: side buttons sit on the video on dark circles (no room beside it). Prototype: blueprint/prototype.html
- 31 Dec 2026: APPROVED. He said "Build". No design changes after the prototype.
