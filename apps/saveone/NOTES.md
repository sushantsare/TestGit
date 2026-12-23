# SaveOne (com.sushant.saveone)

Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
CardContrast: 1

Successor of Saveo (`apps/saveo`, com.sushant.saveo). New app ID, so it installs beside Saveo; the guide's
"Bring over your Saveo saves" step (and Settings › Bring over Saveo saves) copies Saveo's saves in.

## Permission table
| Permission | Why it's needed | When it's asked | If denied |
|---|---|---|---|
| Folder access (system folder picker, Android 11+) — not a permission | Read each WhatsApp `.Statuses` folder (WhatsApp, Business, Dual) and the old Saveo folders for the import | "Connect" in the guide's Connect WhatsApp step or Settings › WhatsApp folders; "Photos"/"Videos" in Bring over Saveo saves | Statuses tab shows "Connect WhatsApp to start"; Saved tab works |
| READ_EXTERNAL_STORAGE (Android 8–10 only, maxSdk 29) | Read the WhatsApp status folders on old Android | "Allow access" on the Connect step | Same as above; "Open settings" if blocked |
| WRITE_EXTERNAL_STORAGE (Android 8–9 only, maxSdk 28) | Save copies into Pictures/SaveOne, Movies/SaveOne | Together with the read permission above | Saving to Gallery fails with a message |
| POST_NOTIFICATIONS (Android 13+) | "New status alerts" | When the user switches New status alerts on (after a one-line reason) — never in the guide | Alerts stay off; the row shows "Notifications are blocked · open settings" |
| USE_BIOMETRIC | App lock (fingerprint / face, PIN fallback) | System sheet when App lock is turned on and when opening the app | Phone PIN works |
| WAKE_LOCK, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE (removed) | Added by WorkManager: 15-minute check (alerts, auto-save, keep statuses) and the daily clean-up, resumed after restart | Install-time | — |

Removed with `tools:node="remove"`: INTERNET, ACCESS_NETWORK_STATE, FOREGROUND_SERVICE, USE_FINGERPRINT.

## Notes
- Photo + music statuses are MP4 videos: detected by MIME type, saved as videos with sound.
- Missing-status features (3.0.0): live watching every 3 s while open; files still being written show "Saving…"
  and can't be saved yet; Keep statuses (Off/3/7/14 days, default 7) keeps private copies in `files/kept/`;
  Folder check (Settings › WhatsApp folders, and hidden Diagnostics) lists every file with shown/skipped + reason.
- Navigation: BackHandler + Crossfade over a `Screen` enum (no NavHost), so the predictive-pop NavHost rule doesn't apply.
- Settings live in DataStore (`settings`, plus `device_state` excluded from backups). Kept copies, vault and bin are excluded from backups.
- Hidden Diagnostics: tap the version chip in About 5 times.
- Test hooks: `Prefs.testDir` makes the scanner read `<dir>/<SOURCE>/` (instrumented tests); debug builds also take
  `--ez skipSetup true`, `--ei seed N`, `--es route home|saved|settings|about|bin|folders|check` (e2e.sh).
- Release key: GitHub secrets `SAVEONE_KEYSTORE_B64`, `SAVEONE_KEYSTORE_PASSWORD`, `SAVEONE_KEY_ALIAS`, `SAVEONE_KEY_PASSWORD` (never in git).
- Release cert SHA-256: 1bf0e37245ca7726b49064c6bb60c8d46f2b8a6a0596459f4ce0fcaef37500cd
