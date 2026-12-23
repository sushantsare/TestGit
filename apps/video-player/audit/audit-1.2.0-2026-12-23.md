# VidOne 1.2.0 · re-audit · 23 Dec 2026

Source: `apps/video-player` @ 9fecb72 (branch build/video-player/v1). Evidence: CI results on `builds/video-player`
(T1–T19, walkthrough on Android 17 / 16 phone and Android 17 tablet, e2e incl. back gestures, Roborazzi, OSV, lint XML).
Previous audit: audit-1.1.1 (grade C, 23 items). Checklist: android-app-improver, Dec 2026 edition.

## Grade: A (was C) · 0 critical · no regressions

| Area | 1.1.1 | 1.2.0 |
|---|---|---|
| Crashes / ANRs (T3 monkey, T13 5,000 videos, T9 process death, T10 offline, T14 config) | 0 | 0 |
| Walkthrough, every page (phone 17, phone 16, tablet 17) | pass | pass (3 × 3 tests) |
| Back gestures (fade, no app exit from inside pages, player double-back, sound stops) | pass | pass |
| Cold start, release APK, median of 10 (T6) | 767 ms | 808 ms (milestones now logged: T6-trace) |
| Lint / detekt / ktlint / design tokens | 0 errors · 73 warnings | 0 errors · 16 warnings · 0 · 0 · 0 errors |
| OSV (T17) | bcprov 1.79, guava 33.3.1 | no issues |
| StrictMode (T4) / leaks (T5) | 0 / 0 | 0 / 0 |

## The 26 fix-list items
All built and checked (see BUILD_1.2.0.md): new icon set; Settings as gear / last rail item; insets; Google Sans + Flex,
Calm engine colours, Material Symbols (icons-extended dropped); short navigation bar, wide rail, search app bar, flexible
app bars, connected toggle buttons, loading indicators, segmented lists, "2 new" text; soft resume button; morphing setup
button; player tips under the top bar; swipeable snackbars; contained pull-to-refresh with haptic tick; queue = visible
list; cleartext for user media; PiP auto-enter + source rect; window-size reads; thumbnail disk cache; SMB without
blocking; bcprov/guava; ClipData shares; strings/plurals; user agent; tidy (unused resources, KTX, primitive states);
10k-video test; per-video track memory (DataStore); timeline frames; Up next card; duplicates removed; no Continue row.

## Still open (minor, not failures)
- 16 lint warnings left: ObsoleteSdkInt 6, widget attributes for API 31+ 3, PrivateResource 2, PluralsCandidate 1
  ("%d of %d done"), ExportedService 1 (media session, needed), AGP version notice 1, VectorPath 1, UnusedResources 1.
- 4 wording notes from the token check (error messages) — reviewed, fine.
- Signing: still the debug key (installs over 1.1.1); release key secrets not in GitHub yet.

## Needs a real phone
http:// link, picture-in-picture glide from Home (Android 16/17), shared folder on Wi-Fi (SMB), AC3/DTS audio on
Bluetooth, haptic tick feel on pull-to-refresh, Hindi text in Google Sans.

Scorecard categories adapted from the MIT-licensed hamen/material-3-skill.
