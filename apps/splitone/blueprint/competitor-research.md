# SplitOne — competitor research (Dec 2026)

WhatsApp Status video limit: 90 seconds (WhatsApp Help Center; raised from 30 → 60 s in 2024, 60 → 90 s in 2025). Supported: 3GP, AVI, FLV, MKV, MOV, MP4.

## Leading apps
| App | Key features | Notes |
|---|---|---|
| VeeCut: Long Video Splitter (Play) | Segments for Shorts, Reels, WhatsApp Status, Facebook, TikTok | Multi-platform presets |
| Video Splitter for WhatsApp (Promising Apps, Play) | WhatsApp split 15/30 s, custom split, trim, audio→video status, background music | Reviews praise simplicity; still advertises 30 s limits (outdated) |
| Story Split (2026 rebuild) | Presets, split, share every part at once, 9:16 convert, join/reorder/speed/music editor | Rebuilt because of "freezing halfway"; ads before advanced editor |
| SliceIt | Split on device, no quality loss, platform presets | Preset row was hard to find (fixed) |
| 30s Status Clips | Presets per platform (30/60/90), custom 5–60 s, 1–5 s overlap | Premium IAP |
| Ezy Split | 30/60 s auto split, "continuous playback", clips in perfect order | |
| Long Video for WhatsApp | Keeps parts in correct order in the album, jump to WhatsApp after splitting | Paid |

## Common patterns
- Pick video → choose preset → Split → list of parts → share.
- "No watermark", "no quality loss", "no time limit" are standard claims.
- Many still default to 30 s — outdated against the 90 s limit (an opening for SplitOne).

## Common complaints / pitfalls to avoid
- Freezing or crashing midway on long videos (do splitting in a foreground-service worker, resumable).
- Watermarks, ads, paywalls.
- Parts saved out of order / hard to post in order (SplitOne's guided "Post next part" fixes this).
- Re-encoding that drops quality or takes ages (cut losslessly at keyframes; re-encode only when the badge is on).
- Outdated 30 s limits.
