# Notes

App name: VidOne · applicationId com.sushant.vidone (was com.sushant.videoplayer in 1.0.0 test builds)

Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
Icon: #6 "Light gold · emerald" (gold 9-point cookie, emerald play, emerald radial background)

## Permission table
| Permission | Why it's needed | When it's asked | If denied |
|---|---|---|---|
| MANAGE_EXTERNAL_STORAGE (Android 11+) / READ+WRITE_EXTERNAL_STORAGE (Android 8–10) | Find every video and its subtitle files, respect .nomedia, rename / move / delete, Private folder | Setup guide step 2 (skippable), and the Allow card on Library | Library shows the Allow card; links, streams and SMB still work |
| POST_NOTIFICATIONS | Media notification for background play | The first time background play is switched on (in the player or Settings) | Background play still works; no notification controls |
| FOREGROUND_SERVICE + FOREGROUND_SERVICE_MEDIA_PLAYBACK | Keep playing with the screen off or in the pop-up window | Never asked (normal permission) | — |
| SYSTEM_ALERT_WINDOW | Pop-up (floating) player over other apps | The first tap on Pop-up, with a one-line reason and an Open Settings button | Pop-up option explains and offers PiP instead |
| USE_BIOMETRIC | Fingerprint unlock for the Private folder | Never asked (normal); used only if switched on in Settings | PIN only |
| INTERNET, ACCESS_NETWORK_STATE, WAKE_LOCK | Links, live streams, Windows shared folders (SMB); keep Wi-Fi awake while streaming | Never asked (normal) | — |
| VIBRATE, USE_FINGERPRINT, RECEIVE_BOOT_COMPLETED | Added by libraries, not needed | Removed with tools:node="remove" | — |

Freeze fixed in 1.1.0: no GPU shadow on concave (cookie) shapes — a circle casts the resume button shadow.

## Needs a real phone
- FFmpeg audio (AC3 / E-AC3 / DTS / TrueHD) on real files, Dolby passthrough to a soundbar
- SMB browsing on a real Windows PC share
- Pop-up window over other apps, PiP from a real video app switch
- Headphone unplug pause (wired and Bluetooth)
- Fingerprint unlock of the Private folder
