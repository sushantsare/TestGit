# Notes

App name: VidOne · applicationId com.sushant.vidone (was com.sushant.videoplayer in 1.0.0 test builds)

Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
Icon: white play symbol on #111111 (no cookie); inside the app the bare symbol, black in light and white in dark
Licences: libVLC 3.7.8 (LGPL 2.1, org.videolan.android:libvlc-all, unmodified) and our FFmpeg audio library (LGPL 2.1); both named with source links in About → Licences
APKs: one per phone type (arm64-v8a, armeabi-v7a, x86_64); he gets arm64-v8a, the emulator uses x86_64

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

USB drives need no permission of their own: the drive's folder is read directly with All files access where the phone shows it, otherwise through Android's folder access (asked once per drive).

## Needs a real phone
- FFmpeg audio (AC3 / E-AC3 / DTS / TrueHD) on real files, Dolby passthrough to a soundbar
- SMB browsing on a real Windows PC share
- Pop-up window over other apps, PiP from a real video app switch
- Headphone unplug pause (wired and Bluetooth)
- Fingerprint unlock of the Private folder
- A real USB pen drive / card reader through OTG (the emulator uses Android's virtual disk)
- Heavy files on the backup engine (1080p/4K WMV, VC-1, 10-bit): smoothness and battery
- 5.1 sound tracks through real speakers and headphones on the backup engine

## Formats checked on the emulator (1.3.0, Android 17 and 16, phone and tablet)
Main engine: MP4, MKV, WebM, 3GP, 3G2, TS, MTS, F4V, AVI (Xvid) with H.264, 10-bit H.264, H.265, VP9, AV1, H.263, MPEG-4; sound AAC, MP3, AC3, E-AC3, DTS, TrueHD, FLAC, Opus.
Backup engine: WMV, ASF, RM, RMVB, DivX 3, FLV (old), VOB, MPG, MXF, OGV, OGM, MOV (ProRes, ALAC), AVI (MJPEG), MKV with WMA sound.
Slow to draw: Cinepak AVI (1990s). MPG and VOB files are listed without their length.
Samples: `app/src/androidTest/assets/formats` (made with FFmpeg); test: `FormatTest`.

Size: 1.2.1 was 16 MB for all phones; 1.3.0 is about 66 MB for arm64-v8a because of the backup engine.
Scrolling (release APK, software-drawn emulator): median 57–65 ms per frame; Android's own Settings app 117 ms on the same emulator.
