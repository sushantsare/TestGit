# Notes

Distribution: personal
AppArchetype: standard
Style: Material 3 Expressive
CardContrast: 1

## Backend (free tiers, ₹0)
- Supabase project ChatOne, ref `aismpcffbtextncjxslu`, region ap-south-1 (Mumbai). Schema: `backend/001_schema.sql` (applied 22 Dec 2026).
- Firebase project `chatone-9f92d` (Spark), used only for FCM. Firebase is initialised by hand from `app/google-services.json` (no google-services plugin).
- The app holds only the publishable key. Secrets (FCM service account, Google OAuth client secret) are set by Sushant in the dashboards, never in git.

## Encryption (as built)
- Each phone has one Tink hybrid key pair (DHKEM X25519 + HKDF-SHA256 + AES-256-GCM); the private keyset is wrapped by an Android Keystore key.
- Each message gets a random AES-256-GCM key; that key is wrapped for every member's public key (members ≤ 50), so groups need no shared group key and a member who leaves never gets later keys. The server stores only `{"v":1,"iv","ct","keys":{user_id: wrapped}}`.
- One device per account: signing in on a new phone publishes a new public key; messages sent before that cannot be read there (backup/restore in milestone 3 covers that).

## Dependency wiring
Application holder (`App`), not Hilt: AGP 9 + Hilt is unproven in this repo.

## Permission table
| Permission | Why it's needed | When it's asked | If denied |
|---|---|---|---|
| INTERNET, ACCESS_NETWORK_STATE | Send and receive messages; know when to retry | Never (normal permission) | — |
| POST_NOTIFICATIONS | Show new messages when the app is closed | Setup guide, step 2 (core) | Messages still arrive in the app; Settings shows how to turn them on |
| REQUEST_IGNORE_BATTERY_OPTIMIZATIONS | Phones that kill background apps would delay notifications | Setup guide, step 3 (core, skippable) | Notifications may come late on some phones |
| WAKE_LOCK, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE | Added by WorkManager (offline send queue) | Never (normal) | — |
| c2dm RECEIVE | Added by Firebase Messaging (push) | Never | — |
