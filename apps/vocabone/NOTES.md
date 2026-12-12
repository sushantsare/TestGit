# Notes

Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
Dials: expression 5 · motion 4 · density 5

## Permission table
| Permission | Why it's needed | When it's asked | If denied |
|---|---|---|---|
| INTERNET | Auto-fill looks up the typed word in the Free Dictionary API and Datamuse | Never asked (normal permission) | — |
| POST_NOTIFICATIONS (Android 13+) | Daily revision reminder | Setup guide last page ("Allow notifications"), or when turning on Reminder in Settings | Reminder stays off; everything else works |

## Known decisions
- Dependency wiring: template's manual Application container (proven) instead of Hilt (spec said Hilt; the shared catalog has no Hilt yet).
- Search uses LIKE over normalized columns (fast for thousands of words) instead of FTS4.
- Setup guide has 7 pages: the 6 approved pages + the mandatory "Your look" page (theme + Pure black) before the reminder page.
| WAKE_LOCK, ACCESS_NETWORK_STATE, RECEIVE_BOOT_COMPLETED | Added by WorkManager (reminder and offline auto-fill jobs) | Never asked (normal permissions) | — |
| FOREGROUND_SERVICE | Removed (WorkManager adds it; the app never runs a foreground service) | — | — |
