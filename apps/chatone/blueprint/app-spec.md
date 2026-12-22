# ChatOne — app spec (v1)

## 1. Vision brief
- **App name:** ChatOne
- **Package:** com.sushant.chatone
- **Pitch:** A private, end-to-end encrypted chat app for Sushant's friends and groups: chats, groups, photos, videos, voice notes and documents. Runs entirely on free tiers (₹0).
- **Target users:** Sushant and about 50–100 friends, classmates and study-group members. Used alongside WhatsApp.
- **Success goals:** messages arrive instantly and notifications are reliable even when the app is closed; finding and messaging a friend takes 3 taps or fewer; media never fills the free limits; opens in under 1.5 s.
- Distribution: personal
- AppArchetype: standard
- Style: Material 3 Expressive
- Security level: MASVS L2 (messages about other people, chat lock, encryption)
- Dependency wiring: Application holder (App class); Hilt is unproven with AGP 9 in this repo
- CardContrast: 1

## 2. Features

### v1
**Accounts & profiles**
- Sign in with Google (Credential Manager), email + password, or an email 6-digit code (Supabase Auth)
- Profile: photo, display name, unique @username (changeable once every 30 days), bio, joined date
- One active device per account: signing in elsewhere signs the old device out (session check + FCM token replaced)
- Delete account: profile removed; their messages show as "Deleted account"

**Finding people**
- Search by @username; QR code per profile (show + scan); invite link `chatone://u/<username>` (https fallback page optional)
- "Hide me from search" privacy toggle
- Strangers' first messages land in **Message requests** (Accept / Delete / Block)

**Chats**
- 1:1 and group chats (groups up to 50)
- Text with formatting (*bold*, _italic_, ~strike~, `mono`), link previews (fetched by the sender's phone, sent encrypted)
- Reply (quote), emoji reactions, forward, edit and delete for everyone (no time limit; shows "edited" / "This message was deleted"), delete for me
- Ticks (sent / delivered / read), typing indicator, online / last seen — always visible, no hide option
- @mentions in groups (notify even if muted); pinned messages per chat
- Starred messages (Starred tab)
- Offline queue: messages show a clock icon and send automatically on reconnect
- Search: across all chats and inside a chat (local, on decrypted data)
- Pin, mute (8 h / 1 week / always), archive chats
- Shared media tab per chat: Media / Docs / Links
- Block users
- "Copy text" action in the long-press menu (he explicitly asked for it; exception to his no-clipboard rule)

**Groups**
- Anyone can create; name, photo, description
- Admin powers: add/remove members, make/remove admins, "Only admins can send", edit group info, approve join requests
- Join via admin add, invite link, or group QR; link/QR joins need admin approval; admins can reset the link
- Polls: multiple answers option, anonymous option, end time
- Disappearing messages (admins only in groups)
- If the last admin leaves, the oldest member becomes admin

**Media & files**
- Photos: compressed (~1600 px, quality 80) by default with an HD toggle (~2560 px); several at once (up to 30); in-app camera (CameraX)
- Video: max 2 minutes, transcoded to 720p H.264 (Media3 Transformer); longer videos are rejected with a clear message
- Voice notes: hold to record, slide to cancel, lock to keep recording; Opus/AAC; playback speeds 1× / 1.5× / 2×
- Documents: any type, max 25 MB; preview card (icon, name, size, PDF page count); open in another app; a warning before opening APK files
- View-once photos and videos
- Auto-download settings: per type (photos, voice, video, documents) separately for Wi-Fi and mobile data. Defaults: Wi-Fi all; mobile data photos only
- "Show media in Gallery" toggle (saves to Pictures/ChatOne and Movies/ChatOne); off = app-private storage
- Sender always keeps their original copy
- Server copy deleted once all recipients confirm download; otherwise expires after 7 days ("File expired — ask sender to resend")

**Privacy & security**
- End-to-end encryption: per-device X25519 key pair (Tink / Android Keystore); 1:1 = sealed per-message keys; groups = a shared group key, rotated when a member leaves. The server only stores ciphertext plus metadata
- Files are encrypted on the phone before upload (AES-GCM, key sent inside the encrypted message)
- App lock (biometric, device PIN fallback; lock after 0 / 1 / 5 / 30 min)
- Chat lock: locked chats stay visible in the list; opening one asks for biometric/device PIN; notifications for locked chats say "New message" only
- Screenshot blocking: per-chat toggle (FLAG_SECURE on that chat), always on for view-once media viewing
- Disappearing messages: custom timer (any duration, e.g. 1 hour – 1 year)

**Scheduled messages**
- Schedule up to 30 days ahead; stored encrypted on the server and released by a Supabase pg_cron job, so they send even if the phone is off
- List of scheduled messages per chat (edit time / send now / cancel)

**Notifications**
- FCM high-priority data messages → local notification with sender + text (Settings: hide text), grouped per chat (MessagingStyle)
- Actions: Reply (inline), Mark as read, Mute chat
- Separate sounds for chats and groups (notification channels)
- **Notification health check:** detects notifications off, battery optimisation on, background restricted, and OEM auto-start lists (Xiaomi / Realme / Vivo / Oppo / Samsung guides); shows fixes

**Backup & restore**
- Encrypted backup (passphrase or key) to the user's Google Drive app-data folder: auto daily / weekly / monthly / off + manual
- Export / import an encrypted backup file to/from local storage (SAF)
- Include media toggle (default off)
- On a new sign-in, offer restore before showing chats

**Storage manager**
- Total used, per chat, largest files, file type breakdown; select and delete

**Settings**
- Account, Privacy (hide from search, blocked list, app lock, screenshot default), Chats (wallpaper, bubble colour, font size, compact mode, theme light/dark/system + Pure black), Notifications, Storage & data (auto-download matrix, show in Gallery, storage manager), Backup, Notification health check, About

### Later
- Voice / video calls (needs a TURN relay)
- Linked devices

### Out of scope (rejected)
- Stickers, GIF search, Status/Stories, Report, owner/admin tools for the app, screenshot alerts, Hindi UI, multiple simultaneous devices

## 3. Screen map
```
Splash/first-launch animation → Setup guide (welcome → notifications permission → battery exemption → backup intro)
  → Sign in (Google / Email+password / Email code) → Create profile (photo, name, @username) → Restore backup? 
Main (bottom bar: Chats · Starred · Settings)
  Chats list
    ├─ Search (users by @username + messages)
    ├─ Message requests → Request preview (Accept / Delete / Block)
    ├─ Archived chats
    ├─ New chat FAB → New chat sheet (Search username · Scan QR · My QR / invite link · New group)
    │     └─ New group → pick members → name/photo → Group chat
    └─ Chat (1:1 or group)
         ├─ Attach sheet (Camera · Gallery · Document · Poll[group]) → Media preview/compose
         ├─ Chat info (1:1: profile, media tab, mute, lock, disappearing, screenshot block, wallpaper, block, clear)
         │     (group: members, admins, invite link/QR, join requests, settings, leave)
         ├─ Pinned messages · Scheduled messages · Search in chat
         └─ Media viewer / Video player / Document open
  Starred messages
  Settings → Profile · Privacy · Chats & appearance · Notifications · Storage & data (→ Storage manager) · Backup · Notification health check · About (tap version ×5 → Diagnostics)
Lock screen (app lock / chat lock)
```

## 4. Screen specs (summary; mockups are the visual source)
- **Chats list:** top bar (title "ChatOne", search icon, QR icon) · filter chips All / Unread / Groups / Personal · "Message requests (n)" row · "Archived" row · chat rows (avatar, name, lock icon if locked, last message preview or "Locked chat", time, unread badge, mute/pin icons) · FAB "New chat" bottom-right. States: empty ("Find friends by username or QR" + 2 buttons), loading skeleton, offline banner "Waiting for network".
- **Chat:** top bar (back, avatar, name, "online / last seen / typing…", menu) · pinned message strip · message list (bubbles, date chips, reply quotes, reactions, ticks, edited label, media cards, poll cards, voice player) · input bar (attach, text field, camera, mic ↔ send). Long-press: reply, react, forward, star, pin, edit (own), delete, info. States: new chat empty ("Say hi 👋"), request pending, blocked banner, "Only admins can send" bar, expired file card.
- **Starred:** list of starred messages grouped by chat; empty state.
- **Settings:** grouped list as in §2.
- Others follow the M3 list-detail and sheet patterns.

## 5. Design system
Filled in by android-ui-designer; detailed source: `design/DESIGN_SPEC.md`. Reference look: Google Messages. Pure black option required. App icon: picked in Phase 5, Step 2.

## 6. Adaptive layout plan
- Compact (<600dp): bottom bar, single pane; phones locked to portrait.
- Medium (600–839dp): navigation rail; chat list + chat in two panes when landscape.
- Expanded (≥840dp): rail; list-detail (chat list 360dp | chat), chat info as a third side sheet; max bubble width 520dp; hardware keyboard: Enter sends, Shift+Enter new line, Ctrl+F search. Tablets rotate with state kept.

## 7. Quality standards
- Accessibility: TalkBack labels, 4.5:1 contrast, 48dp targets, works at 140% / 200% font.
- English only; all strings in resources.
- Privacy & security: the server holds account email, username, profile, public keys, encrypted messages (until delivered + disappearing rules), encrypted files (until downloaded / 7 days), FCM token. No keys in the APK besides the Supabase anon key (safe with RLS). Message content is never logged.
- Performance: cold start <1.5 s; paging message lists; images loaded with Coil.
- Reliability: Room migrations planned; outbox with WorkManager retry; idempotent message IDs (client UUID) so duplicates are ignored.
- Testing: sign-in, find + message a user, group create/join/approve, media send/receive offline→online, notification when killed, chat lock, backup/restore, phone + tablet + landscape.
- Release: versionCode/versionName scheme; targetSdk 36; signing keys in GitHub secrets.

## 8. Analytics & crash reporting
Local only: crash handler + local usage counters; hidden Diagnostics (About → version ×5) with export. No message content in logs.

## 9. Technical plan
- minSdk 26, targetSdk 36; Kotlin, Jetpack Compose, Material 3, MVVM, Application-holder DI, Room, WorkManager, DataStore, Coil, CameraX, Media3, Tink, BiometricPrompt, Credential Manager, ML Kit barcode scanning (QR), supabase-kt (Auth, Postgrest, Realtime, Storage, Functions), Firebase Messaging, Google Drive REST (appDataFolder).
- **Backend (all free, no card):** Supabase Free (Postgres + RLS, Realtime for live delivery + typing/presence, Storage for encrypted files, Edge Functions for FCM push + cleanup, pg_cron for scheduled messages and expiry). FCM (Spark plan). Live transport = Supabase Realtime (HiveMQ not needed). Keep-alive: the app pings weekly so the free project doesn't pause; the free-tier pause risk is noted in About → Diagnostics.
- **Tables:** profiles, devices (public key, fcm token), chats, chat_members (role, muted, last_read), messages (id uuid, chat_id, sender, ciphertext, type, reply_to, edited_at, deleted, expires_at, scheduled_at), receipts, reactions, attachments (path, size, pending_downloads), join_requests, blocks, polls/poll_votes (encrypted payload), message_requests.
- **Room (local):** decrypted messages, chats, users, attachments, outbox, starred, drafts, search FTS.
- **Permissions:** POST_NOTIFICATIONS (setup guide), battery-optimisation exemption (setup guide), CAMERA / RECORD_AUDIO / READ_MEDIA_* (photo picker preferred; asked on first use with a short reason), USE_BIOMETRIC.
- Fixed rules: full-fledged; About = Sushant Kumar · sushant.sare@gmail.com; no clipboard features; first-launch animation + setup guide (fresh installs only, no "What's new"); no privacy/offline claim lines outside permission screens; Pure black option.
- **One-time setup needed from Sushant before build:** create a free Supabase project and a free Firebase project (google-services.json), and enable Google sign-in. I'll give step-by-step instructions at build time.
