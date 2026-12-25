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

3. **Search is a lens icon, not a search bar** (25 Dec 2026)
   - Now: Library opens with the full-width Material 3 search bar ("Search videos and folders").
   - Wanted: a plain magnifier (lens) icon in the top bar, next to the gear; tapping it opens the Search page as now.
     The home top bar becomes a normal app bar (app name / page title on the left, lens + gear on the right).

4. **No tab layout on the home screen** (25 Dec 2026; his answer the same day)
   - Remove the bottom navigation bar (Library · Courses · Network · Playlists) and, on tablets, the rail. Home is one
     screen: Library.
   - Keep the connected buttons at the top (Folders · All videos · Recent): they already cover All videos and Recent.
   - Omit the Courses, Network and Playlists pages. That also removes, in the same build:
     - Network: playing a typed link and browsing shared computers (SMB), recent links, the user-agent/cleartext setup
       stays only if something else plays links (nothing does → remove the smbj dependency and the network permission
       if nothing else needs it);
     - Playlists: "Add to playlist" in video menus, the playlist pages and the playlist tables' screens (data kept,
       unused — no destructive migration);
     - Courses page: course folders keep working inside Library (Mark as course, progress ring, Continue).
   - Settings stays the gear at the top right on every screen size.
   - The resume button, pull-to-refresh and two-pane tablet folders stay.

5. **Settings: remove "Customize tabs"** (25 Dec 2026)
   - With no tabs, the Customize tabs row and its page go, together with its strings, the tab editor screen, the
     custom-tab pages and their walkthrough steps. Saved custom tabs in old installs are left unused (no crash on
     upgrade; a migration test covers it).
