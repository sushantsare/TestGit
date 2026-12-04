# Video Player — App Spec

## 1. Vision brief
- **App name:** Video Player · **Package:** `com.sushant.videoplayer`
- **Distribution: personal** (signed APK)
- **Pitch:** An ad-free, MX-Player-style video player that plays everything (phone, links, laptop shares) and doubles as a lecture-study tool.
- **Target user:** Sushant (exam aspirant who watches movies, WhatsApp videos and long class lectures).
- **Success goals:** opens to the library in < 1.5 s (cached); any video starts in ≤ 2 taps; resumes exactly where he stopped; never an ad; lecture bookmarks found again in seconds.

## 2. Features
### v1 (build now)
**Library**
- Tabs: Folders · All videos · Recent (top tabs on Home)
- Thumbnails, duration, size, resolution badge (HD/FHD/4K), resume progress bar, "NEW" dot for unwatched, watched tick
- Search (title), sort (name/date/size/duration/length, asc/desc), filter (watched/unwatched, resolution), grid/list toggle
- File actions: share, rename, move, delete (system confirm via MediaStore.createDeleteRequest / All-files), details (codec, bitrate, path), add to playlist, hide to Private folder
- Pull to refresh; background MediaStore + filesystem rescan; cached instantly
**Sources**
- Local storage (All files access)
- "Open with" / share-sheet entry for video files and URLs; back returns to the calling app
- Network stream: paste URL (HTTP/HTTPS progressive, HLS .m3u8, DASH .mpd, RTSP); history of URLs
- Windows shared folders (SMB2/3 via smbj): add server (host, share, user, password stored encrypted), browse, play, resume
**Player**
- Media3 ExoPlayer + FFmpeg audio/video decoder extension bundled in the APK (AC3, E-AC3, DTS, DTS-HD, TrueHD, plus common formats) — phone decoder first, FFmpeg fallback (EXTENSION_RENDERER_MODE_ON); if a track still can't decode (e.g. Dolby AC-4, DRM, damaged) keep video playing and show 'This audio (<format>) can't be played on this phone'; audio panel lists each track's real codec; HW→SW decoder switch (HW / HW+ / SW)
- Gestures: left vertical = brightness, right vertical = volume (to 200% boost), horizontal = seek with preview time, double-tap left/right = −/+10 s (configurable), pinch = zoom, long-press = hold-for-2x (release = normal)
- Speed 0.25×–4× (0.05 steps, presets), remembered per course folder
- Resume position per file (Room)
- Subtitles: embedded + external (auto-load same-name .srt/.ass/.vtt from folder, or pick file); style (size, colour, background, position), delay ±
- Audio tracks switch; audio delay slider (Bluetooth sync) ±
- Aspect: fit / fill / crop / 16:9 / 4:3 / original; pinch zoom & pan
- Rotation: auto by video aspect + rotate button (lock landscape / portrait / auto)
- Touch lock (lock icon; unlock by long-press on lock)
- PiP (auto on Home press, toggle in settings) with play/pause/skip actions
- Background play (MediaSessionService + media notification) and floating pop-up window (SYSTEM_ALERT_WINDOW, asked only when first used)
- Equalizer (presets + 5-band) + bass boost; volume boost to 200% (LoudnessEnhancer)
- Sleep timer (15/30/45/60 min, end of video)
- Auto-play next in folder; playlists (create, reorder, play all, shuffle, repeat one/all)
- A-B repeat
- Frame screenshot (saves PNG to Pictures/Video Player, no controls in frame)
- Skip silence toggle
- Post-playback: next / replay / back
**Study**
- Bookmarks with a note at current time; bookmark list per video in player sheet; tap to jump
- Course mode: any folder can be marked "Course" → course page with % done, "Continue: next lecture", lecture list with progress ticks, all bookmarks across the course
- Watched/unwatched (auto at ≥ 90%), mark manually
- Export bookmarks: .txt and PDF (video name, timestamp, note) via share sheet
**Private folder**
- PIN (4–6 digits) + fingerprint (BiometricPrompt); moves files into app-private storage (`.nomedia`, out of gallery); unhide restores original path; FLAG_SECURE on private screens
**Customizable tabs**
- Bottom bar (rail on tablets): Library fixed first, Settings fixed last, up to 3 middle slots (default Courses · Network · Playlists)
- Slot = built-in tab (Courses, Network, Playlists, Recent, Private) or custom tab (name ≤ 10 chars — fit calc: 5 items at 360dp ≈ 72dp each, labelMedium 12sp Manrope ≈ 6.4dp/char → 10 chars ≈ 64dp; icon from 40-icon Material Symbols grid; colour from 10 category colours)
- Settings → Customize tabs: add / rename / icon / colour / drag reorder / remove
- ⋮ → Add to tab on video, folder, playlist (many-to-many); custom tab list view or Course view
- Network/Playlists always reachable from Library ⋮ when not in the bar
**Android extras**
- "Continue watching" home-screen widget (Glance): last 3 videos with progress, tap = resume
- App shortcuts: Continue last video, Open URL, Private folder
**Settings**
- Player (player layout: Clean + Tools panel [default] / Everything on screen; gestures on/off, seek step, double-tap time, default speed, PiP, background play, decoder, auto-next), Subtitles (default style), Audio (EQ, boost limit), Library (hidden folders/exclude list, show hidden files, thumbnails), Appearance (Light / Dark / Pure black / System), Private folder (change PIN, biometric), Network servers, Diagnostics, About
- **About:** Video Player · version · Developer: Sushant Kumar · sushant.sare@gmail.com (name + email only)
**Diagnostics** — local crash handler (time, version, device, stack trace) + local usage counts; screen in Settings; export log file via share sheet; nothing leaves the phone

**From MX Player Pro analysis (picked 4 Dec)**
- Kids lock: separate from touch lock; unlock by tapping the four screen corners clockwise; blocks every touch, gesture and the back button meanwhile
- Respect .nomedia: folders containing a .nomedia file are left out of the library (setting in Library, default on)
- "NEW" tag: badge on videos added in the last 7 days and not yet played (period setting in Library)
- Pause when headphones disconnect (wired or Bluetooth)
- Fade in on start and after a seek (short volume ramp; setting in Audio, default on)
- Resume-last button (MX style): big cookie-shaped accent FAB bottom-right; one tap resumes the last played video at its position; long-press shows "Resume · <title>"; on Library it appears only after the Continue-watching card scrolls out of view; inside folders it is always shown (Play all moves to a top-bar icon); hidden when nothing has been played yet
- Player layout "Everything on screen" = the MX-format design (mockups-mx-format/mx-05..07): top bar subtitle/audio/add bookmark/⋮; scrollable quick-tool chips (Speed, A-B, Sleep, Screenshot, Sound, Skip silence, Pop-up, Background); seek bar with bookmark dots; bottom row Lock · Previous · Play/Pause · Next · Rotate · Zoom (Play/Pause in the bottom row, not the centre, in this layout only). "Clean + Tools panel" stays the default and keeps the centre-only Play/Pause
- Bookmark dots on the seek bar: each bookmark shows as a small dot on the progress bar (both player layouts and the floating toolbar's bar); tapping a dot jumps there and shows its note briefly; dots sit above the wavy progress line with 48dp touch targets; TalkBack reads "Bookmark at 12:34, <note>"

### Later
- DLNA/UPnP auto-discovery, Chromecast, online subtitle search, cloud drives, Android TV layout

### Out of scope
- Ads, accounts/login, analytics leaving the phone, clipboard features (URL is typed or shared in, not read from clipboard)

## 3. Screen map
```
Splash → (first run) Permission intro → Home
Home [tabs: Folders | All videos | Recent]  + bottom nav: Library · Courses · Network · Playlists · Settings(More)
 ├─ Folder → Video list → Player
 │     └─ Folder menu → Mark as Course → Course page
 ├─ Search
 ├─ Video ⋮ → Details / Rename / Move / Delete / Add to playlist / Hide
 ├─ Courses → Course page → Player ; Course bookmarks → Export
 ├─ Network → Open URL (+history) ; SMB servers → Add server → Browse share → Player
 ├─ Playlists → Playlist → Player
 ├─ Private folder (from Library top bar lock icon) → PIN/biometric → Private list → Player
 └─ Settings → Player / Subtitles / Audio & EQ / Library / Appearance / Private / Diagnostics / About
Player (overlays/sheets): Speed · Subtitles · Audio tracks & delay · Aspect · Bookmarks · A-B · EQ · Sleep timer · More (screenshot, skip silence, decoder, PiP, pop-up, background)
```

## 4. Screen specs (summary; mockups are the visual source)
- **Home/Library:** top bar (title "Video Player", search, lock (private), ⋮ sort/view); tabs Folders / All videos / Recent; content list/grid; FAB "Open URL" not used — URL lives in Network tab. States: first-run permission card, scanning skeleton, empty ("No videos found" + rescan), permission denied (explain + Open settings).
- **Folder / video list:** folder name + count; "Continue" chip if a video in progress; rows: thumbnail with duration + progress bar, title (2 lines), size · resolution, ⋮.
- **Player:** full-screen dark. Two layouts chosen in Settings → Player → Player layout: **Clean + Tools panel** (default: back, title, ⋮ on top; centre Play/Pause only; seek bar; bottom row lock · Tools · speed chip … rotate · PiP · background; Tools opens a side panel (landscape) / bottom sheet (portrait) with 12 tools) or **Everything on screen** (described next). Top: back, title, subtitles, audio, ⋮. Centre: Play/Pause only (seek by swipe / double-tap; hidden ±10 s TalkBack actions). Bottom: seek bar with bookmarks as ticks and A-B markers, time, quick row (lock, speed, aspect, bookmark+, PiP, rotate). Gesture HUDs (brightness/volume/seek). Long-press "2× ▶▶" pill. Sheets slide from bottom (portrait) / right side (landscape).
- **Course page:** header with course name, progress ring %, "Continue: Lecture 7" button; lecture list with ticks/progress; Bookmarks tab; Export.
- **Network:** URL field + Play; recent URLs; Servers list + Add server form (name, host/IP, share, user, password, test connection). Error states: unreachable, wrong password, no Wi-Fi.
- **Playlists:** list, playlist detail with drag reorder.
- **Private:** PIN pad screen; private grid; empty state.
- **Settings / Diagnostics / About:** grouped lists.

## 5. Design system
Default signature style **Warm ledger** (cream paper, deep indigo ink, saffron accent, Manrope, rounded Material 3 cards) for library screens, with Light / Dark / Pure black. Player chrome is always dark (black with translucent indigo panels, saffron progress). Detailed tokens: `design/DESIGN_SPEC.md` (written by android-ui-designer). App icon: **Light gold · emerald cookie** (Material 3 Expressive, picked 4 Dec; replaces the red-pink clapper): light-gold glossy 9-point cookie, dark-emerald play triangle, two small sparkles, emerald radial background; themed icon = cookie + play silhouette. Source: design/icon/app-icon.svg.

## 6. Adaptive layout plan
- **Compact (<600dp):** bottom nav; single pane; library grid 2 cols / list.
- **Medium (600–839dp):** navigation rail; grid 3–4 cols; folder list + video list two-pane in landscape.
- **Expanded (≥840dp):** rail/drawer; list-detail (folders left, videos right); course page two-pane (lectures | bookmarks); max content width 1200dp.
- Player fills any window; sheets become side panels ≥600dp; PiP & split-screen & free-form resize handled; keyboard: Space play/pause, ←/→ seek, ↑/↓ volume, F fullscreen, [ ] speed, B bookmark; mouse hover shows controls, scroll = volume.
- State survives rotation/resize (ViewModel + SavedStateHandle; player in service).

## 7. Quality standards
- Accessibility: content descriptions on all icons/thumbnails, 4.5:1 contrast, 48dp targets, 200% font OK; gestures have button alternatives.
- Localization: all strings in resources (English only for now).
- Privacy & security: no data leaves phone except SMB/URL traffic he initiates; SMB passwords in EncryptedSharedPreferences / Keystore; private folder files in app-private storage, excluded from backup; FLAG_SECURE on private screens. MASVS **L2** for private folder pieces, L1 elsewhere.
- Performance: cold start < 1.5 s with cached library; thumbnails via Coil video frame decoder with disk cache; Paging for large libraries (10k+ videos); no background work except scan on demand and playback service.
- Reliability: plain-word errors with Retry; unsupported codec → auto switch to SW decoder then message; Room migrations planned from v1.
- Testing: play local MP4/MKV(HEVC+AC3)/AVI, SRT/ASS, HLS URL, SMB share; gestures; PiP; background; widget; private hide/unhide; delete/rename; phone portrait/landscape + tablet.
- Release: versionName 1.0.0, versionCode 1; targetSdk 36, minSdk 26; signing keys in GitHub secrets.

## 8. Analytics & crash reporting
Local only (default): crash handler + usage counts, Diagnostics screen with export. No Firebase.

## 9. Technical plan
- Kotlin, Jetpack Compose, Material 3, MVVM; **Hilt** (many screens and data sources)
- Media3: exoplayer, ui (PlayerView inside AndroidView or compose ui), session, exoplayer-hls, -dash, -rtsp, datasource; FFmpeg decoder extension (prebuilt `media3-decoder-ffmpeg` AAR built in CI or Jellyfin's `media3-ffmpeg-decoder` artifact)
- smbj for SMB + custom `DataSource`
- Room tables: `VideoEntry(id, uri, path, folder, title, durationMs, size, width, height, dateAdded, lastPositionMs, lastPlayedAt, watched, hidden)`, `Folder(path, isCourse, speed)`, `Bookmark(id, videoId, positionMs, note, createdAt)`, `Playlist(id, name)`, `PlaylistItem(playlistId, videoId, order)`, `UrlHistory(url, title, lastPlayedAt)`, `SmbServer(id, name, host, share, username, passwordRef)`, `NavTab(id, slot, type[BUILTIN|CUSTOM], builtinKey, name, icon, colorIndex, courseView)`, `TabItem(tabId, itemType[VIDEO|FOLDER|PLAYLIST], itemRef, order)`, `PrivateItem(id, privatePath, originalPath)`
- DataStore for settings; Glance widget; Coil 3 video thumbnails; BiometricPrompt; WorkManager only for optional rescan
- Permissions (asked in context with a short reason first): MANAGE_EXTERNAL_STORAGE (first run, explain), POST_NOTIFICATIONS (first background play), SYSTEM_ALERT_WINDOW (first pop-up use), FOREGROUND_SERVICE + FOREGROUND_SERVICE_MEDIA_PLAYBACK, INTERNET, ACCESS_NETWORK_STATE, USE_BIOMETRIC. If storage denied: library shows explanation + Open settings; "Open with" and URLs still work.

## 10. Fixed rules
- Full-fledged app, not a demo.
- About: Sushant Kumar · sushant.sare@gmail.com only.
- No clipboard features.
