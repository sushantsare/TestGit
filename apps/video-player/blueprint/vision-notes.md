# Video Player — vision notes

**Distribution: personal** (APK on his phone / shared as APK)

## His vision (word for word)
"I want my own video player app."

## Interview answers
### Platform & purpose
- Platform: Android phone (tablet/landscape still supported by the adaptive plan)
- Main uses (all four): videos saved on phone; online links/streams; videos on laptop / Wi-Fi; lecture / class videos
- Reference app he likes: MX Player
- App name: **Video Player** (he picked this after two rounds of name ideas)
- Language: English only

### Home & library
- Home: tabs — Folders + All videos + Recent
- Private/hidden folder: yes, with PIN / fingerprint lock (hidden videos don't show in the phone gallery)

### Player controls (must-haves)
- Swipe gestures (left = brightness, right = volume, sideways = seek, double-tap = skip 10 s)
- Playback speed + resume where stopped
- Subtitles (.srt etc.) + audio track switching
- Background play + pop-up window

### Study tools (all chosen)
- Bookmarks with a note
- A-B repeat
- Screenshot of a frame
- Watched / unwatched + progress bar

### Network
- He said "you decide" → decided: Windows shared folders (SMB) + paste/share a URL (incl. HLS .m3u8, DASH). DLNA auto-discovery = later.

### Permissions & files
- Storage: **All files access** (he chose this over videos-only) — auto-loads subtitles from any folder
- File actions: delete, rename, move, share (Android confirms deletes)
- Rotation: auto by video shape + rotate button override
- Diagnostics: keep on phone only (local crash log + usage stats in Settings)

## Features picked from research (all 12 → v1)
1. Every format (FFmpeg decoders: MKV, HEVC, AC3/DTS…)
2. Picture-in-picture + touch lock
3. Zoom & aspect ratio (fit/fill/crop/pinch)
4. "Open with" from other apps + search/sort/filter
5. Volume boost to 200% + equalizer
6. Bluetooth audio delay fix (audio sync slider)
7. Auto-play next in folder + playlists
8. Sleep timer + "Continue watching" home-screen widget
9. Hold for 2x speed
10. Course mode (lecture folder as a course: % done, next lecture, bookmarks list)
11. Skip silence
12. Export bookmarks (text/PDF list with timestamps + notes)

## Rejected
- Names: Chalchitra, Drishya, Chitrapat, Pardaa, Nazara, Darshan (don't suggest again)
- Network: DLNA in v1 (later)
- Ads of any kind

## Design picks
- Style: **Warm ledger** kept (light / dark / pure black); player always dark (he said "everything is correct")
- He asked why there is a Courses tab → explained course mode; he proposed **customizable tabs** and approved this shape:
  - Bottom bar max 5: Library (fixed first) + Settings (fixed last) + 3 slots
  - Slots default to Courses · Network · Playlists; each slot can be a built-in tab (Courses, Network, Playlists, Recent, Private…) or his own tab
  - Own tab: name max 10 characters, icon from ~40-icon grid, colour choice
  - Settings → Customize tabs: add, rename, change icon/colour, drag to reorder, remove (fewer than 5 allowed)
  - ⋮ → "Add to tab" on any video, folder or playlist; an item can be in several tabs
  - Custom tab can switch to "Course view" (% done, Continue next lecture)
  - Removed built-ins (Network, Playlists) stay reachable from Library ⋮
- Icon: liked the clapper idea (#6 of batch 1) but not its colours; rejected the Warm-ledger colour set (cream/saffron/indigo/peach clappers) with "nope"; wanted Classic movie + Bright & bold → picked **Red-pink pop clapper** (red→pink gradient, black clapper body, white play, black/white stripes). Locked. Saved as design/icon/app-icon.svg
- Rejected icon ideas: Play on paper, Saffron play, Reel & play, Bookmark play, Play & progress; clapper in Cream/Saffron/Indigo/Peach/Classic red/Black & gold/Purple & gold
- Layouts: Home = **1 · Folder list** (rejected Folder cards, Shelves); Inside folder = **List with big thumbnails** default (grid via toggle); Player = **2 · Clean + Tools panel** (rejected MX-style everything-on-screen and Study rail)
- Mockups review: he asked for a **Player layout setting** — Settings → Player → Player layout: "Clean + Tools panel" (default, his earlier pick) or "Everything on screen" (MX-style). User chooses.
- Player centre: he noticed swipe/double-tap already seek → **only Play/Pause in the centre**; −10/+10 buttons removed (rejected keeping them / making them a setting). Hidden ±10 s accessibility actions stay for TalkBack. Media notification keeps its ±10 buttons (no gestures there).
- Audio formats: asked why MX Player showed "AC3 not supported" → explained licensing removal + custom codec packs; our app bundles FFmpeg audio decoders (AC3, E-AC3, DTS, DTS-HD, TrueHD) in the APK; phone decoder first, FFmpeg fallback; unplayable cases (Dolby AC-4 without device decoder, DRM, damaged files) → keep video playing + clear message naming the format; audio panel shows each track's real format.
- 28 Nov: asked to redraw the whole UI as **Material 3 Expressive**. Drew it keeping Warm ledger colours + clapper icon: search-bar app bar, big emphasized headlines, connected button groups (Folders/All/Recent), grouped/segmented list cards, expressive shapes (cookie/clover/sunny) for folder icons and play buttons, wavy progress bars, floating toolbar in the player, side panels as rounded sheets. Files: mockups-expressive/, expressive-1..4 sheets. Awaiting his review. Build is paused (code half-written, nothing pushed).
- 4 Dec: had the official MX Player Pro 1.93.4 APK reverse-engineered (report doc "MX Player Pro APK — Reverse-engineering report"). From its features he **picked**: Kids lock, Respect .nomedia, "NEW" tag, Pause on headphone unplug, Fade in on start/seek. **Not picked**: subtitle translation, smart previous. **Skipped the question** (undecided, may ask again): subtitle jump, preview while seeking, remember tracks per video, online subtitle search, settings backup, decoder per file type, Android TV layout. Not suggested: MX Share, status saver, cleaner, torrents, cloud drives, passthrough, deinterlace.
- 4 Dec: from MX's UI (read from its layouts) he **picked bookmark dots on the seek bar**. Not picked: gesture-tutorial step in setup guide, "Fields" choice for list rows.
- 4 Dec: asked for the final look "in MX Player's format" in Material 3 Expressive, plus MX's bottom-right **play-last-media button** (wanted). Drew mockups-mx-format/ (7 screens): library + resume FAB (cookie shape, accent, long-press shows the video name), folder with the same FAB (Play all moved to a top-bar icon), pure black library, MX-style player (top bar subtitle/audio/bookmark/⋮; scrollable quick-tool chips row; seek bar with bookmark dots; bottom row lock · previous · play/pause · next · rotate · zoom), bookmark-dot tap with note, portrait player. Awaiting his review of each element.
- 4 Dec answers: resume button appears on Library only after the Continue card scrolls away; MX-style player has Play/Pause in the bottom row with Previous/Next; in folders resume button replaces Play all (Play all → top-bar icon); MX-style player replaces the old "Everything on screen" option, Clean + Tools panel stays default.
- 4 Dec: asked for a new **Material 3 Expressive icon with a cookie shape** (replacing the red-pink clapper). Batch A (pink cookies) → "more"; batch B (pink/sunset cookies) → "more"; steer: different colours + more depth. Batch C: liked **Golden cookie**, asked for variations. Picked **#6 "Light gold · emerald"**: light-gold glossy 9-point cookie with a dark-emerald play triangle, two small sparkles, emerald radial-gradient background. Saved as design/icon/app-icon.svg (+ app-icon-mono.svg). Rejected: red-pink clapper (old pick), all batch A/B icons, other golden variants (midnight, royal purple, pure black, sunny 12-point, gold ring).
