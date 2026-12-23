# VidOne 1.2.0 build plan (started 23 Dec 2026, "build" from Sushant)

Branch: build/video-player/v1 (worktree /home/claude/vp). Mockup reference: apps/vidone-vision on build/vidone-vision/mock-1.
Defaults (he didn't answer): card contrast = mockup level; signing stays debug key (installs over 1.1.1); no merge/tag.

## Items (fix list 1–26) — status
1. [ ] New icon Emerald on cream #0F6B50/#FBF3E2 (launcher, mono, splash, About, setup intro, notification 24-viewport)
2. [ ] Settings → gear top-right (phone), last rail item bottom (tablet); bottom bar Library+Courses+Network+Playlists
3. [ ] Insets on every screen (player exempt)
4. [ ] Redesign: Google Sans/Flex, Calm tonal_spot colours (seed #0F6B50), Material Symbols (drop icons-extended), ShortNavigationBar, WideNavigationRail, AppBarWithSearch/flexible bars, connected ToggleButtons, LoadingIndicator, segmented lists, no "NEW" pills
5. [ ] Resume FAB FabMotion (grow 0.6→1 + fade 250ms decel, exit 180ms accel, shadow with it)
6. [ ] Setup Next button: M3E shapes ≥5 sides fewest→most, full turn per step, circle last
7. [ ] Player tips at top under top bar
8. [ ] Swipeable snackbars
9. [ ] Pull-to-refresh contained LoadingIndicator + haptic tick, silent when nothing new
10. [ ] Queue = visible list (folder, all videos, play all, continue card)
11. [ ] network_security_config cleartext for user media
12. [ ] PiP auto-enter + sourceRectHint
13. [ ] Window size via containerSize, not LocalConfiguration
14. [ ] Thumbnail disk cache
15. [ ] SMB: no runBlocking in open()
16. [ ] bcprov 1.85 / guava 33.7.2 constraints
17. [ ] ClipData on all shares
18. [ ] Hard-coded strings → resources; plurals
19. [ ] User agent VidOne/<ver>; drop requestLegacyExternalStorage
20. [ ] Tidy unused resources / UseKtx / primitive state
21. [ ] 10k-video large library test
22. [ ] Remember audio+subtitle track per video
23. [ ] Timeline thumbnail preview while dragging
24. [ ] "Up next" card last 10 s with Cancel
25. [ ] Remove duplicates (player lock/speed/background, MX subs+audio, tools subs/audio, bookmark/AB, audio delay, MX chips vs panel, course Continue vs FAB, folder search = folder-scoped)
26. [ ] No Continue-watching row; resume FAB = single resume (hidden on course folders)
