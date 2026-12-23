# Notes: OMR

Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
Category: study/content
Dials: expression 5 · motion 4 · density 5
CardContrast: 5

A digital answer sheet for paper question papers. No answer key and no score in the app, on purpose: he sends Claude the
response PDF and the question paper PDF, and Claude scores it.

## Permission table
| Permission | Why it's needed | When it's asked | If denied |
|---|---|---|---|
| POST_NOTIFICATIONS | "Paused, 1:12:40 left" after leaving a test; "Time up" when it ends with the screen off | First time a test is started (Android 13+) | Everything works; no notifications |
| DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION | Added by AndroidX, private to the app | never | – |

## Rules he set
- 5 options, E is a normal answer. Tapping the filled bubble clears it. Submit is final.
- Leaving the app or a call pauses; the power button does not; turning the phone does not. The screen stays on during a test.
- No warning before the end. At zero the sheet locks and submits itself.

## How the clock works
Time left = saved deadline − since-boot clock. It is never counted down, so tapping, sleep, process death or changing the
phone's clock cannot shift it. After a phone restart the wall clock is used. `TestEngine` owns the test; `Presence` decides pauses.

## Test hooks (debug builds)
`--ez skipSetup true`, `--ei seed <n>` past sheets, `--ei testSeconds <s>` starts a test (optional `--ei questions <n>`), `--es route <route>`.

## Signing
Permanent key: alias `omr`, held by Sushant (never in this repo). CI signs with it once the four `OMR_*` secrets exist; until then CI
output carries the test key and the delivered APK is signed separately. Certificate SHA-256: see `audit/signing-cert.txt`.
