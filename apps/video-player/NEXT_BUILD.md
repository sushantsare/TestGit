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
   - Playlists and Courses are removed as features (25 Dec 2026):
     - Playlists: the pages, "Add to playlist" in video menus and the walkthrough steps go; saved playlist data is
       left in the database unused (no destructive migration);
     - Courses: the page and the course features go (Mark as course, progress ring, Continue, course header);
       folders become ordinary folders again. Course flags in old installs are ignored, no crash on upgrade.
   - Network moves into Settings: a "Network" row (play a link, computers on Wi-Fi) opens the same Network page,
     now an inner page with Back. Link playing, recent links, shared computers (SMB), cleartext for user media and
     the user agent all stay.
   - Settings stays the gear at the top right on every screen size.
   - The resume button, pull-to-refresh and two-pane tablet folders stay.

5. **Settings: remove "Customize tabs"** (25 Dec 2026)
   - With no tabs, the Customize tabs row and its page go, together with its strings, the tab editor screen, the
     custom-tab pages and their walkthrough steps. Saved custom tabs in old installs are left unused (no crash on
     upgrade; a migration test covers it).

6. **App icon: no cookie, just the symbol, larger** (25 Dec 2026; no mockups wanted)
   - FINAL COLOUR (Sushant picked no. 5 of 12, 25 Dec): white symbol #FFFFFF on black #111111. Sheet:
     design/icon/icon-colours-1.3.png. Replaces emerald on cream.
   - Remove the 9-sided cookie shape. Keep only the video-library symbol, large: the drawn symbol is 46 of the 108
     units (glyph box 55, was 27), as on the sheet; inside the 72-unit visible circle on every mask.
   - INSIDE the app (About, and the same for setup intro and splash) there is no background behind the icon: just the
     symbol, black #000000 in light theme, white #FFFFFF in dark and pure black (Sushant, 26 Dec). It follows the app's
     theme setting, not only the phone's (splash can only follow the phone). The black background is for the launcher icon only.
   - The app's own green (Calm, seed #0F6B50) does not change; only the icon does.
   - Apply to every place the icon appears: launcher, themed (mono) icon, splash, About, setup intro, design SVGs.
     The notification icon already has no cookie. (The in-app resume button also loses its cookie: item 8.)

7. **App name at the top left of the home screen** (25 Dec 2026)
   - The home top bar shows "VidOne" at the top left, on the same line as the lens and gear icons on the right.
     Only the name: no icon, no subtitle, no "Library" title. (Settles the open "app name / page title" in item 3.)
   - Small single-row app bar, so the name and the icons share one centre line; same on tablets.

8. **Floating play (resume) button: Google's rounded square, and can be turned off** (25 Dec 2026)
   - Shape (Sushant changed it 26 Dec; was a circle): rounded square, FINAL SIZE 64 dp (he picked B of 56 / 64 / 80), 18 dp
     corners, 30 dp play icon, 16 dp from the edges and above the navigation bar. Material 3 `FloatingActionButton` with
     its own shadow and colours, only size and shape set (one token each). FabMotion and the long-press tip stay.
   - Colour (Sushant, 26 Dec): same as the selected pill (Folders): `primary` with an `onPrimary` triangle. Light theme: dark
     green with a light triangle. Dark and pure black: the pill is mint there, so the button is mint with the pill's dark
     triangle (a light one would not be readable). Was primaryContainer.
   - Settings: a switch "Floating play button" ("Resume your last video from the home screen"), on by default.
     Off = hidden everywhere it appears (home and folder pages); the bottom padding it needs goes too.
   - With it off, the last video is still first in Recent, so resuming stays possible.
   - Check: walkthrough turns the switch off, sees no button on home and in a folder, turns it back on.

9. **Floating play button hides and returns with scrolling, smoothly** (25 Dec 2026)
   - Now (bug in 1.2.0/1.2.1): the soft animation (FabMotion) exists, but no list tells the button about scrolling:
     ResumeFab is called with a constant `visible`, so it never moves.
   - Wanted: scrolling down through the list hides it; scrolling up brings it back at once. Always shown at the very
     top and when the list is too short to scroll. On Folders, All videos, Recent, list and grid, and folder pages.
   - Feel: FabMotion. Grow 60 -> 100 % with fade, 250 ms decelerate; leave 180 ms accelerate; no bounce, shadow moves
     with it. A scroll reversal mid-animation continues from the current size, never restarts. Direction changes under
     ~12 dp are ignored so a small finger wobble doesn't make it flicker. Driven in the draw layer (graphicsLayer),
     so the list doesn't re-layout and scrolling stays at full frame rate.
   - Check: a unit test for the scroll logic; e2e with 200 videos: swipe down -> button gone, swipe up -> back, at the
     top -> shown; a recording of both directions stepped frame by frame, and gfxinfo jank not worse than without it.

10. **No end screen: play the next video, or leave the player** (25 Dec 2026, as MX Player does)
   - Now: when nothing plays next, `EndedOverlay` covers the player with Replay / Next / Back.
   - Wanted: a next video in the list → it plays (as now). No next video → the player closes by itself and returns to
     the screen the video was opened from (home, or the folder), with the normal fade. Remove EndedOverlay and its
     strings.
   - Also closes (nothing should play next): "Play the next video" off in Settings, Cancel tapped on the Up next card,
     and sleep timer "end of video". Repeat one keeps repeating. The Up next card stays.
   - The finished video is saved as watched before closing. Opened from another app (file manager, share): closes back
     to that app. Picture-in-picture and pop-up: the small window closes. Background sound: playback and its
     notification stop. A playback error still shows its message, never closes silently.
   - Check: e2e — two short videos: the first ends → second plays; the second ends → library is on screen, no player
     activity left, no sound, watched mark set; the same with auto-next off, Cancel, sleep at end, and in PiP.

11. **Home count line: add the total size, and make the row tighter** (25 Dec 2026)
   - Now: "7 folders · 125 videos" without a size; the row is as tall as its two 48 dp icon buttons plus 8 dp above,
     so there is a loose band between the Folders/All videos/Recent buttons and the first folder.
   - Wanted: "7 folders · 125 videos · 48.6 GB" (All videos: "125 videos · 48.6 GB", the sort order moves out of the
     line, it is in the Sort sheet). Size = the visible folders only, so it matches what is on screen.
   - Tighter: no extra gap above the row, row about 40 dp tall with the text centred on the Sort and List/Grid icons,
     and only ~4 dp to the first folder. Touch areas of the two icons stay 48 dp (they may overlap the gap).
   - The Sort and List/Grid icons move up together with the text (Sushant confirmed): one row, one shared centre line,
     never left behind at the old height. Check: text centre and both icon centres are within 1 dp of each other.
   - Long text shrinks to fit one line at large fonts, never cut: the size is the last part and must stay readable.
   - Same on All videos, list and grid, phone and tablet. Check: first folder starts at least 12 dp higher than in 1.2.1.

12. **⋮ menus match the new app** (25 Dec 2026; follows from items 4 and 5)
   - Video ⋮ (home, folder, All videos, Recent, search): remove "Add to tab" and "Playlist". Left, as one plain list
     (the row of four big buttons goes, only two would remain): Play · Share · Mark as watched / not watched · Rename ·
     Move to folder · Hide in private folder · Details · Delete.
   - Folder ⋮: remove "Mark as a course", "Add to tab", "Add all to playlist". Left: Play all (or list/grid inside the
     folder) · Hide folder · **Bookmarks** (new, only when the folder has some).
   - Why Bookmarks: the page with a folder's saved bookmarks and its PDF/text export is reachable only through the course
     view today; without this row, removing courses would lose it.
   - Selecting several videos: remove the "Add to playlist" icon (Select all · Share · Delete stay).
   - Same clean-up elsewhere: strings that mention courses, playlists or tabs (setup guide "course progress", Clear
     history "Bookmarks and playlists stay", speed panel's course note, empty states), per-course speed memory, unused
     strings/icons/DAO calls. "Name" sort must use natural order (Lecture 2 before Lecture 10), since course folders got
     that order automatically.
   - Check: walkthrough opens the ⋮ menu from every place and compares the exact list of options; no text in the app
     contains "course", "playlist" or "tab" as a feature.

13. **Player seek bar: slim straight line with a round dot, no wave, never grows** (25 Dec 2026)
   - Now: LinearWavyProgressIndicator with an upright knob; the wave distracts while watching.
   - Wanted (option 5 of the comparison, in its resting look): 4 dp straight line, accent for the played part and
     translucent white for the rest, no gap, a 12 dp round dot at the position. It looks exactly the same while touched
     or dragged: no thicker line, no bigger dot, no handle, no animation.
   - Touch area stays large (48 dp tall) although the line is thin. Both layouts, portrait and landscape.
   - Unchanged: bookmark dots, A-B marks, tap to jump, preview frame and time while dragging.
   - Bookmark dots must stay distinguishable from the position dot (different colour and smaller).
   - Thumbnail progress lines (also wavy today) become straight too (Sushant, 25 Dec): 4 dp line, no dot.
   - Check: screenshots of the bar at rest and mid-drag show the same line and dot size.

14. **Player controls rearranged: plain icons in the corners, no floating bar** (25 Dec 2026)
   Screenshot of 1.2.1: design/player-1.2.1-landscape-feedback.png. Applies to the Clean layout, portrait and landscape.
   - Remove the dark floating toolbar at the bottom. Every icon sits straight on the video, no pill, circle or tile
     behind it, like the two top-right icons today (white glyph, soft shadow, 48 dp touch area).
   - Top left: plain back arrow (item 2), title, folder and position.
   - Top right, left to right: Add bookmark, then Tools (sliders icon) in the corner.
   - Bottom left corner: Lock (the padlock now in the toolbar; "child's lock" read as this one). Kids lock is removed (item 15).
   - Bottom right corner, left to right: Zoom / fit, Rotate, Picture-in-picture.
   - Moved into the Tools panel: Subtitles & audio (first tile) and Speed (second tile, shows the current speed, tinted
     when not 1x). Both leave the main screen, so nothing appears twice.
   - Tools panel order: Subtitles & audio, Speed, Bookmarks, Sound, Screenshot, Sleep timer, Skip silence, Background,
     Pop-up, Repeat one.
   - Seek bar (item 13) with both times sits just above the bottom row.
   - Play/Pause leaves the middle of the video: it sits under the seek bar, centred on the screen in the bottom row, as
     a plain glyph without its green circle (Sushant, 25 Dec). A little larger than its neighbours (about 40 dp glyph,
     56 dp touch area). Nothing is left in the middle of the picture.
   - Everything inside the system bars and cutout (item 1). Up next card must clear the new bottom row. Long titles end
     with an ellipsis before the bookmark icon.
   - The MX style layout keeps its own arrangement, only with plain icons.
   - Check: screenshots in portrait, landscape and tablet on a bright and a dark video frame; every icon readable; action
     inventory shows each action once.

15. **Kids lock removed for now** (25 Dec 2026)
   - Remove the Kids lock tile (Clean and MX style), its locked state, the four-corner unlock, strings, icon if unused,
     and its unit and walkthrough tests. It may come back later: the code stays in git history (1.2.1).
   - The normal Lock (padlock, bottom left) and the private folder's PIN are separate and stay.

16. **USB storage: pen drives, card readers, USB hard drives** (25 Dec 2026)
   - Today: not supported. Scanner.kt only reads MediaStore, and Android normally leaves USB drives out of it (AOSP advises
     phone makers against indexing them), so a plugged-in drive shows nothing.
   - Detect plug and unplug while the app is open and on resume: StorageManager.registerStorageVolumeCallback (API 30+),
     ACTION_MEDIA_MOUNTED / UNMOUNTED / EJECT / BAD_REMOVAL receiver on older versions. No new permission.
   - Home, Folders view: while a drive is connected, one USB card sits on top of the folder list (USB icon, drive name,
     free / total size when known). Gone when unplugged. Not mixed into "All videos" or the count line.
   - Reading the drive, in this order:
     a) direct path (StorageVolume.getDirectory(), All files access) where the phone exposes it;
     b) otherwise Android's folder picker opened at that drive (StorageVolume.createOpenDocumentTreeIntent, API 29+;
        plain ACTION_OPEN_DOCUMENT_TREE below), with a one-line reason first. Take the persistable read grant and reuse it
        for the same drive (by volume UUID); if it no longer works after replugging, ask again, never a silent empty page.
   - USB page (inner page with Back): folders and videos of the drive, same rows, list/grid and sort as Library, built
     folder by folder off the main thread (DocumentsContract queries, not DocumentFile loops). Only folders and videos
     shown. Loading, empty, access refused and drive removed states.
   - Playback straight from the drive, no copying: next / previous in the folder, Up next, subtitles beside the video,
     thumbnails, resume position and Recent. Saved positions use volume UUID + relative path so they survive replugging.
     A USB entry in Recent with the drive out says "Connect the USB drive".
   - Drive pulled out while playing: save the position, close the player cleanly, snackbar "USB drive removed". No crash.
   - Menu on USB videos: Play, Share, Mark watched, Details. Read only: no rename, move, hide or delete on the drive.
   - Same path covers SD cards the phone does not index. SD cards it does index stay in the normal library.
   - Tests: unit tests for key/UUID mapping and the read order; e2e with an emulator virtual disk (`sm set-virtual-disk
     true`, partition as public, push clips) on Android 17 and 16: appears, browse, play, next, eject while playing.
   - Needs real phone: a pen drive through OTG (FAT32 and exFAT), replug, pull out while playing.

17. **Maximum format support: a second playback engine as automatic backup** (25 Dec 2026)
   - Today (1.2.1): Media3 1.11.1 for files + the phone's video decoders + our FFmpeg library, which decodes AUDIO only
     (AC3, E-AC3, DTS, TrueHD...). Gaps: containers Media3 has no reader for (WMV/ASF, RM/RMVB, VOB variants...), old AVI
     codecs, and video codecs the phone lacks (MPEG-2, VC-1/WMV, DivX/Xvid variants, 10-bit H.264, Theora, RealVideo).
     Those end in "This file type isn't supported".
   - Add libVLC (org.videolan.android:libvlc-all, LGPL-2.1, 3.7.6 seen on Maven Central on 25 Dec; re-check the version,
     16 KB page alignment and compileSdk 37 fit first). Preferred over libmpv: official Maven release, clear licence.
     Not nextlib: GPL-3.0 and it covers few video codecs.
   - Order: Media3 stays the main engine (battery, HDR, smoothness). libVLC takes over by itself when Media3 reports an
     unsupported container, unsupported or failing decoder, OR when it would play only sound or only picture because one
     track is unsupported (check Tracks for unsupported selected groups: today that fails silently). Same position, no
     error screen, no question. Remember the engine per file so next time it opens directly.
   - A true error only after both engines fail, in plain words: damaged file, copy-protected (DRM), missing, no permission.
   - One player interface over both engines: same controls, seek bar, gestures, speed, subtitles and audio track choice,
     A-B, resume, Up next, PiP, background, notification, sleep timer. Anything the backup engine cannot do (skip silence,
     for example) is hidden for that video, never a dead button.
   - Decoder setting: Auto (default) / Hardware / Software; Software may use the backup engine. Details shows container,
     video codec, audio codec and which engine is used.
   - Finding files: MediaStore skips types it does not know, so with All files access also walk storage for the extended
     list (add rm, rmvb, asf, divx, f4v, mts, 3g2, mxf, ogm, dat...) and merge without duplicates; respect .nomedia and hidden
     folders. Thumbnails and durations for them come from the backup engine. Extend "Open with" filters. Same for USB.
   - Size: the APK grows a lot. Build a per-phone APK (arm64-v8a) for delivery to keep it down; record before/after size.
     Load libVLC only when needed so cold start does not change.
   - Licences page: libVLC (LGPL) and FFmpeg notices with source links.
   - Scope read: sound INSIDE videos, every type. Not a music library: audio files belong to Tarang.
   - Test matrix, generated with FFmpeg in CI where it can encode, small free samples otherwise: containers mp4 mkv avi
     mov wmv/asf flv ts m2ts mpg vob ogv 3gp webm rmvb x video H.264 8/10-bit, H.265 8/10-bit, VP8, VP9, AV1, MPEG-1/2,
     MPEG-4/Xvid, WMV1/2/3, VC-1, Theora, MJPEG, ProRes, RealVideo x audio AAC MP3 AC3 E-AC3 DTS TrueHD FLAC ALAC Opus Vorbis
     WMA PCM AMR MP2 Cook. Each must show picture AND sound, seek, and resume. Publish the pass/fail table with the APK.

**Mock screens for this list** (26 Dec 2026): design/mockups-1.3/*.jpg, 18 screens, waiting for Sushant's comments. Placement
chosen there: Settings has a "Home screen" group with the Floating play button switch and the Network row.

18. **Settings: theme option "Follow phone" is renamed "System"** (26 Dec 2026)
   - System · Light · Dark. Same behaviour, only the label (`theme_system`); also in the setup guide if shown there.

19. **Cards one full step stronger against the page** (26 Dec 2026, Sushant: "contrast of the cards to 1 more")
   - `CardContrast: 5` on the house 1-10 scale (one full step; 1.2.1 is level 1). A quarter step (level 2) is hardly visible.
   - Every container role moves to the next tone; page colours stay (light #F6FAF6, dark #0B0F0D, pure black #000000):
     light Low #E8F0EA, cards #E2EAE4, High #DAE5DE, Highest #D2DDD5;
     dark Low #141B18, cards #19211D, High #1E2823, Highest #252E29, Bright #2C3630;
     pure black Low #1A1A1A, cards #262626, High/Variant #313131, Highest #3A3A3A, Bright/outlineVariant #404040.
   - Card vs page dL*: light 3.8 -> 5.9, dark 5.0 -> 7.8, pure black 9.3 -> 15.2. Text on cards stays above 4.5:1.
   - No contrast slider. Record the level in DESIGN_SPEC.md. Check with the card-contrast audit on every page.

20. **Cards to the exact Material 3 Expressive list spec** (26 Dec 2026, Sushant felt they were not)
   - Source: androidx compose material3 `ListTokens.kt` / `ListItem.kt` (androidx-main, read 26 Dec 2026).
   - Already right: SegmentedListItem, 16 dp outer corners, 4 dp inner corners, 2 dp gap.
   - Fix: pictures get 8 dp corners (now `VpShapes.thumb` 18, `thumbSmall` 14); video picture 114 x 64 (now 120 x 68); folder
     picture stays 56 x 56; row icons in segmented lists 20 dp (now 24), touch areas stay 48; padding 16 sides, 10 top and
     bottom, 12 between; rows at least 56 / 72 / 88 dp (folder rows 76, video rows 84). Connected buttons 40 dp tall (now
     44), 48 dp touch; chips 8 dp corners (now 14). Pressed / selected row grows to 16 dp corners.
   - Remove custom values from Shape.kt / Dimens.kt that duplicate these; use the component's defaults.
   - LIGHT COLOURS, DECIDED (Sushant, 26 Dec: "the full Google one"): light cards on a tinted page. Page/background and top
     bar #E2EAE4; cards, unselected pills, text fields #F6FAF6; bottom sheets #E8F0EA; switch-off track #D2DDD5. This
     replaces item 19's light values (same strength, swapped). Dark and pure black keep item 19. Check text on the tinted
     page stays at least 4.5:1 and that dialogs, snackbars, setup guide and empty states follow the swap.
   - The floating play button is Google's rounded square too (item 8).
   - Drawings: scratch `gen_spec.py`; comparison design/cards-google-comparison.jpg.

**Design direction: decided** (26 Dec 2026). Sushant prefers design/mockups-1.3 over the creative concept "Tapes"
(design/concept-tapes/, rejected, keep only as reference, don't offer again).
