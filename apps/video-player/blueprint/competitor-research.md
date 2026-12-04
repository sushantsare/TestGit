# Competitor research — Android video players (Nov 2026)

| App | Strengths | Complaints / pitfalls |
|---|---|---|
| MX Player (his reference) | Gesture controls (brightness/volume/seek), folder list, HW+SW decoding, subtitles, multi-audio | Too many ads (top theme), UI hard to navigate, slow performance, subtitle styling buried deep in settings, regressions in "return to gallery" navigation |
| VLC | Plays everything, free, ad-free, open source, network streams | Dated, cluttered UI |
| Next Player (open source, Media3) | Material 3, folder picker, track selection, swipe gestures, PiP, background play, no ads or excess permissions | Still in development, limited ASS styling |
| Just Player (Media3) | Bluetooth A/V sync, touch lock (long tap), post-playback actions (delete/skip next), file-chooser shortcut | No media library (file-chooser only), video-only |
| MPV / Nova / BSPlayer | Quality scaling, pop-up play, background play | Niche or older-looking UIs |

## Patterns to copy
- Folder-first library with thumbnails + duration + resume progress bar
- Left/right half vertical swipes, horizontal seek, double-tap skip
- Bottom sheet for speed / tracks / subtitles; top bar for title + few actions
- PiP on home press; media notification for background play

## Pitfalls to avoid
- Any ads or upsell banners
- Hiding subtitle settings deep in menus — put them in the player's quick sheet
- Breaking "back returns to where I came from" (Open-with → back must return to the calling app)
- Slow first scan — show cached library instantly, refresh in the background

## Tech
- Jetpack Media3 ExoPlayer (latest 1.10.x+), media3-ui, FFmpeg decoder extension, MediaSessionService for background play, Media3 HLS/DASH/RTSP modules
- SMB: smbj (SMB2/3) with a custom DataSource
