# VidOne — improvement list for the next build (after 1.2.1)

Nothing here is built until Sushant says "build". Reference screenshot: design/mx-pro-player-reference.png (MX Player Pro,
landscape). Take the ideas, not the exact UI.

1. **Player respects the status bar and navigation bar while the controls show** (24 Dec 2026)
   - Now: the player always hides the system bars (`hide(systemBars())`, show-by-swipe), and the controls are only
     padded for the camera cutout, so with controls up the top bar can sit where the clock and notification icons go.
   - Wanted (as in MX Pro): controls hidden → bars hidden (immersive, the video fills the screen). Controls shown → the
     status bar (time, notification icons, battery) and the navigation bar / gesture handle come back with them, and
     every control is laid out inside `systemBars + displayCutout` insets — top bar below the status bar, bottom row
     above the gesture handle, nothing in the cutout strip in landscape. Bars and controls fade in and out together.
   - Same in MX style and Clean layout, portrait and landscape, phone and tablet; lock and kids lock keep the bars
     hidden. PiP and pop-up unaffected.
   - Check: walkthrough screenshots of the player with controls showing (gesture nav and 3-button nav, portrait and
     landscape) show the clock/icons above the top bar and the handle below the bottom row.

2. **Plain back arrow over the video** (24 Dec 2026)
   - Now: the back arrow sits in a tonal circle (`PIcon(..., tonal = true)`).
   - Wanted: just the arrow glyph, like the other top-bar icons — white with a soft shadow so it reads on bright
     frames, 48 dp touch area, same ripple. Apply the same to every icon laid over the video (no circles).

Optional ideas from the same screenshot (only if he picks them):
   a. Right-hand time shows the time left ("-01:05"); tapping it switches between time left and total length.
   b. Decoder label in the top bar (MX's "HW+"): shows the decoder in use (hardware / software / FFmpeg audio) and
      opens a small switch for it.
