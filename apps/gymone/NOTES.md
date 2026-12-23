# GymOne notes

- Distribution: personal (APK, only Sushant). AppArchetype: standard. Style: Material 3 Expressive. Category: health/fitness.
- Dials: expression 7, motion 6, density 4. CardContrast: 3. English only (his choice), so screen text sits in the screens.
- Approved design: `blueprint/vision-notes.md` and `blueprint/mockups/`.
- Models: `app/src/main/assets/models/<exercise id>.mp4` (600×750 H.264, one repetition, keyframe every 5 frames). Adding a file is enough; without one the body picture of that part shows. The films come from `models-src/ex.py` (poses and equipment), `rig.py` (body, camera, lights), `all.py` (renders everything), `enc.py` (makes the films); `phases.py` writes `ui/components/Films.kt` (length and step words).
- Drive backup uses Android's file screen (Storage Access Framework), so there is no Google sign-in, API key or internet permission.
- Signing: CI signs with the test debug key. The APK he gets is re-signed with the permanent key, which is not in this repo.

| Permission | Why | When asked | If denied |
|---|---|---|---|
| POST_NOTIFICATIONS | morning reminder | setup page 3 or the reminder switch | reminder stays off, everything else works |
| USE_EXACT_ALARM / SCHEDULE_EXACT_ALARM (up to Android 12L) | reminder at the exact minute, and the rest timer while another app is open | never (install time) | reminder may come a few minutes late |
| RECEIVE_BOOT_COMPLETED | reminder still works after a restart | never (install time) | n/a |
| VIBRATE | rest timer is over | never (install time) | n/a |
