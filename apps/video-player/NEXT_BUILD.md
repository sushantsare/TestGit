# VidOne · next build list

Not started: build only when Sushant says "build". The 1.3.0 list (built 26 Dec 2026) is in `blueprint/build-list-1.3.0.md`.

1. **Buttons on both sides of play in the Clean layout** (26 Dec 2026). Plain icons, no background, same as the rest.
   WAITING FOR HIS PICK: A previous / next video (recommended) · B 10 s back / forward · C both.
2. **Sort: A to Z everywhere by default, and a separate sort per folder** (26 Dec 2026)
   - Default on home and inside every folder: Name, A at the top and Z at the bottom, 1 before 2 before 10 (natural order).
     No exception for Camera / WhatsApp folders.
   - Sort button inside every folder (Name, Date, Size, Length, Last played, both directions). Each folder remembers its
     own sort; it changes neither the home screen nor other folders.
   - Next, Previous and autoplay follow the list on screen (episode 1 → 2 → 3).
   - Phones that already have VidOne: the saved "newest first" is the old default, so move it to A to Z once on update.
   - Test: 16 episodes open with 1 at the top, 16 at the bottom, and play 1 → 2; an update from 1.3.0 also ends up A to Z.
3. **Zoom shows its percentage in the middle of the screen, no side slider** (26 Dec 2026)
   - Bug in 1.3.0: PlayerScreen `onPinch` sets `hud` (the right-hand bar) and nothing clears it; Gestures.kt has no pinch-end call.
   - Pinch: big "135%" in the centre while zooming, fades about 1 s after the fingers lift. No bar. 100% = Fit; light tick at 100%.
   - Picking a size: the same centre text, with its name ("Fit · 100%", "Crop · 133%"); Stretch shows only its name (no single %).
     Replaces today's message, so nothing shows twice.
   - Brightness and volume keep their side bars. Their hide timer must restart on each swipe (a second quick swipe is
     cut short by the first one's timer today).
   - Tests: pinch in and out, text in the centre, gone after 2 s; brightness and volume bars also gone after 2 s.
4. **Volume and brightness sliders: coolest at the bottom, warmest at the top** (26 Dec 2026)
   - The bar is one fixed gradient, like a thermometer: every height has its own colour and the fill reveals it as the level
     rises. Not one flat colour that changes. The percentage number takes the colour at the current level.
   - Position 0 #4C8DFF, 0.25 #7CC4FA, 0.5 #AEE6F0 (volume 100 % / brightness 50 %), 0.64 #FFE08A, 0.76 #FFB054, 0.88 #FF7A3D,
     1 #FF3B30, blended in Oklab. With a lower boost limit 100 % keeps the light blue and the limit is the red top; with
     boost off (100 %) use the brightness scale.
   - Preview: `design/gen_slider_colours.py`. Shown to him; waiting for his yes.
