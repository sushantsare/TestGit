# VidOne 1.2.0 build plan (started 23 Dec 2026, "build" from Sushant)

Branch: build/video-player/v1 (worktree /home/claude/vp). Mockup reference: apps/vidone-vision on build/vidone-vision/mock-1.
Defaults (he didn't answer): card contrast = mockup level; signing stays debug key (installs over 1.1.1); no merge/tag.

## Items (fix list 1–26) — status
1. [x] New icon Emerald on cream #0F6B50/#FBF3E2 (launcher, mono, splash, About, setup intro, notification 24-viewport)
2. [x] Settings → gear top-right (phone), last rail item bottom (tablet); bottom bar Library+Courses+Network+Playlists
3. [x] Insets on every screen (player exempt)
4. [x] Redesign: Google Sans/Flex, Calm tonal_spot colours (seed #0F6B50), Material Symbols (drop icons-extended), ShortNavigationBar, WideNavigationRail, AppBarWithSearch/flexible bars, connected ToggleButtons, LoadingIndicator, segmented lists, no "NEW" pills
5. [x] Resume FAB FabMotion (grow 0.6→1 + fade 250ms decel, exit 180ms accel, shadow with it)
6. [x] Setup Next button: M3E shapes ≥5 sides fewest→most, full turn per step, circle last
7. [x] Player tips at top under top bar
8. [x] Swipeable snackbars
9. [x] Pull-to-refresh contained LoadingIndicator + haptic tick, silent when nothing new
10. [x] Queue = visible list (folder, all videos, play all, continue card)
11. [x] network_security_config cleartext for user media
12. [x] PiP auto-enter + sourceRectHint
13. [x] Window size via containerSize, not LocalConfiguration
14. [x] Thumbnail disk cache
15. [x] SMB: no runBlocking in open()
16. [x] bcprov 1.85 / guava 33.7.2 constraints
17. [x] ClipData on all shares
18. [x] Hard-coded strings → resources; plurals
19. [x] User agent VidOne/<ver>; drop requestLegacyExternalStorage
20. [x] Tidy unused resources / UseKtx / primitive state
21. [x] 10k-video large library test
22. [x] Remember audio+subtitle track per video
23. [x] Timeline thumbnail preview while dragging
24. [x] "Up next" card last 10 s with Cancel
25. [x] Remove duplicates (player lock/speed/background, MX subs+audio, tools subs/audio, bookmark/AB, audio delay, MX chips vs panel, course Continue vs FAB, folder search = folder-scoped)
26. [x] No Continue-watching row; resume FAB = single resume (hidden on course folders)
