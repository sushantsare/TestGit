# Notes

Distribution: personal
AppArchetype: standard
Style: Warm ledger

## Permission table
| Permission | Why it's needed | When it's asked | If denied |
|---|---|---|---|
| POST_NOTIFICATIONS | splitting progress, "ready" and "post next part" reminders | setup guide step 3 (the one core permission); Home banner "Turn on" later | splitting still works; a banner on Home explains progress won't show |
| FOREGROUND_SERVICE, _DATA_SYNC, _MEDIA_PROCESSING | keep splitting long videos when the app is closed (WorkManager foreground worker) | never (normal permissions) | — |
| USE_BIOMETRIC | optional app lock | when the App lock switch is turned on | lock can't be turned on; a snackbar says to set up a screen lock |
| WAKE_LOCK, ACCESS_NETWORK_STATE, RECEIVE_BOOT_COMPLETED | added by WorkManager (resumes splitting / reminders after a restart) | never | — |

No storage permission: videos come from the system photo picker or "Share to SplitOne"; parts live in app-private storage.

## Real-phone checks
- WhatsApp's share screen: "My status" is at the top of WhatsApp's contact picker; SplitOne can't open the Status screen directly.
- Share-in from apps whose links expire (some file managers): if splitting is resumed after a phone restart the source may be unreadable → Retry asks to pick again.
