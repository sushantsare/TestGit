# SaveOne 3.0.0 audit · 22 Dec 2026 (pipeline mode, round 1/3)

Grade **A-** · score 96% (no Critical left) · evidence: builds/saveone CI run for 3.0.0, walkthrough screenshots (phone API 37 + 36, pixel_tablet), e2e audit.

## Tool results
| ID | Result |
|---|---|
| T1 lint | 0 errors after fix (4 LocalContext resource lookups → stringResource); 17 warnings: style only (UseKtx, Modifier parameter order, newer Gradle patch) |
| T2/T3 walkthrough + monkey | walkthrough PASS on phone 17, phone 16, tablet; monkey 5000 events: 0 crashes, 0 ANRs (2 "no focused window" ANRs seen on one loaded emulator run before the splash cap) |
| T4 StrictMode | 2 disk reads in Share (FileProvider) → moved to IO |
| T5 LeakCanary | 0 leaks |
| T6 cold start | median 993 ms |
| T7 jank | 0% |
| T9–T11, T13, T14 | 0 crashes |
| T12 upgrade | N/A (new app ID); Saveo data moves via Bring over Saveo saves |
| T15 APK | permissions = table, v2 signature, 16 KB aligned |
| Card contrast | ΔL* light 4.1, dark 6.0, pure black 9.3 (page #000000) |

## Fixed in this round
- CRASH: deselecting a tile — the bouncy selection spring overshot below 0 dp padding (STAB1). Clamped.
- Snackbars queued behind each other for 30+ s; now each new message replaces the old one, and swipe-to-dismiss works per message.
- Selection toolbar showed as a tall blob mid-animation → plain vibrant pill Surface.
- Theme label "Follow phone" truncated → "Auto".
- Splash could stay up during a slow first scan (input ANR) → capped at 700 ms, skeleton tiles cover the rest.
- Files WhatsApp touched this very moment are held as "Saving…" for one scan.

## Remaining (minor)
- On tablets the snackbar spans both panes.
- Lint style warnings (UseKtx etc.).

## Needs a real phone
WhatsApp folder picker on Android 11+, Dual WhatsApp folder, Bring over Saveo saves (folder picks), sharing/reposting to WhatsApp, fingerprint lock, 15-minute background check with alerts.
