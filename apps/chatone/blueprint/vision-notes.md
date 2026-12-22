# Chat app — vision notes

Distribution: personal (APK for himself and friends)
AppArchetype: standard
Size: large → interview floor 50 questions

## Original vision (his words, from chat)
"So, is it possible to make a chatting app like based on this feature?" (MQTT/PeerJS idea from the UNO No Mercy file)
"how will one user be able to find other user? Like creating account or something like that?"
"this can be a possible chat app for me, I guess, specifically for my friends and the groups. Is it also possible to send photos and videos over there?"
"Then in the same way, I guess document formats can also be sent."
"I don't want to spend a single penny on it."

## Agreed in discussion
- ₹0 cost, no credit card: Supabase Free (Auth, Postgres+RLS, Realtime, Storage, Edge Functions) + FCM; HiveMQ Serverless optional
- Accounts: Google / email sign-in (no phone OTP — SMS costs money), unique @username, display name, photo
- Find people: username search, QR code, invite link; option to hide from search
- 1:1 and group chats; offline delivery; push notifications when closed
- Media: photos (compressed), videos (720p, length cap), voice notes, documents (~20–25 MB cap); server copy deleted once all members downloaded + expiry
- End-to-end encryption

## Q&A
### Q0 Distribution
- Personal use (APK)

### Users & purpose
- About 50–100 users in total; anyone with the APK can sign up
- Main uses: group chats with friends, 1:1 chats, sharing study material, photos and videos
- Sits beside WhatsApp (a private space for his circle), not a replacement

### Messages
- Reply, edit + delete for everyone (ANY time, no window), emoji reactions, forward
- Sent/delivered/read ticks, typing indicator, online/last seen — ALWAYS visible (no per-user hiding)
- Text formatting (bold/italic/strike/mono), link previews
- No stickers, no GIFs, no Status/Stories, no calls (maybe later)
- Offline send: queued with a clock icon, sent automatically

### Groups
- Up to 50 members; anyone can create a group
- Admins: add/remove members, make admins, "only admins can send", edit name/photo/info
- Joining: admin adds, invite link, QR code; link joins need admin approval
- Polls: multiple answers, anonymous option, end time
- Disappearing messages in groups: admins only

### Media
- Video max 2 minutes; photos compressed with an HD option; multi-photo send; in-app camera; voice notes; documents (~25 MB)
- Auto-download: Settings with per-type toggles for Wi-Fi and mobile data separately. Defaults: Wi-Fi all, mobile data photos only
- Save to Gallery: user chooses in Settings
- Server copy expires after 7 days if not downloaded; the sender keeps their own copy

### Feature picks (from research)
- Pin/mute/archive chats, search in messages, @mentions, pinned messages
- Block (Report dropped — no owner tools), message requests from strangers, starred messages, shared media/files tab per chat
- Polls, app lock (fingerprint), CHAT LOCK (his words: "chat should be visible, but when user clicks it, if the chat has been locked, it should ask for the fingerprint or the password or pin"), view-once media, disappearing messages (custom timer)
- Storage manager, notification health check, scheduled messages (up to 30 days ahead), backup & restore
- Rejected: stickers, GIF search, Status, calls (later), owner tools, Report, screenshot alerts

### Accounts
- Google, email + password, email magic code
- Profile: photo, display name, @username, bio, joined date
- Username can change once every 30 days
- Anyone can DM; strangers land in message requests
- One device per account; signing in on a new phone signs the old one out, and history comes from backup
- Account deletion: profile removed, messages show "Deleted account"

### Screens
- Home: one list + filter chips (All / Unread / Groups / Personal)
- Bottom bar: Chats · Starred · Settings
- Message requests row and Archived row at the top of the chat list

### Notifications
- Sender + text (Settings can hide the text); actions: reply, mark read, mute
- Locked chats: "New message" only, no name/text
- Separate sounds for chats and groups
- Setup guide asks for notification permission + battery-optimisation exemption; camera/mic/photos asked on first use

### Backup
- Both: encrypted backup to own Google Drive (auto + manual) AND export to a local file
- Media in backup: user chooses (text only by default)

### Look & feel
- Name: ChatOne. English only. Reference look: Google Messages
- Chat wallpapers, bubble colour choice, font size setting, compact mode
- Style (Warm ledger / M3 Expressive) to be asked with pictures

### Other
- Phones portrait only, tablets rotate; phones + tablets
- Screenshot blocking: user toggle per chat; no screenshot alerts
- Crash logs kept on the phone only (Diagnostics export)

### Design picks
- Style: Material 3 Expressive (Warm ledger not chosen for this app)
- Icon: 7a 'Two friends talking' in Saffron on cream (two bubbles, #E68A1E back / #C4511A front on #FFF1DD). Rejected: options 1–6, 8–12, warm variants 7b–7f
- App colours: warm saffron seed matching the icon (Expressive style)
- Home layout: C "Pinned row" (pinned chats as big rounded avatars on top, Requests + Archived as two tiles, filter chips, list). Rejected: A Rounded groups, B Search bar on top
- Chat layout: B "With faces" (small avatar beside friends' messages in groups, + button outside the input box, filled send/mic circle). Rejected: A Clean, C Wallpaper (wallpapers still exist as a setting)
- Element review (all 34 screens): everything kept as designed. Kept on purpose: QR icon on Home + New chat + Settings card; Search icon in chat top bar; camera icon inside the message box; Profile card AND Profile row in Settings; Privacy policy in About
- Copy text: he explicitly asked for "Copy" in the long-press menu (exception to the no-clipboard rule, ChatOne only). Long-press menu = Reply, Copy, Forward, Star, Pin, Info, Edit (own messages), Delete
- Prototype: published (artifact 3c044777-0465-4f91-bd1b-1f74495b0055); flow approved
- Build gate (5 Dec 2026): he said 'I'll tell when to build' — NOT approved yet; wait for his explicit 'build'

## Backend setup (22 Dec 2026, done in his browser)
- Supabase: signed in with GitHub; org "sushantsare's Org" (Free); project "ChatOne", ref aismpcffbtextncjxslu, region ap-south-1 (Mumbai), Data API on, auto-grant off, auto-RLS on. (An earlier Sydney project pbcwglgmydtlvqdybguc was deleted, empty, at his request for speed)
- Supabase URL: https://aismpcffbtextncjxslu.supabase.co · publishable key: sb_publishable_QfaWRUo_9rZVbetMaoSelg_S-G5vaaa (safe to ship in the app). Secret key NOT copied (stays in dashboard / edge-function env)
- Firebase: project "ChatOne" id chatone-9f92d (number 346859612000), Spark plan, Gemini off, Analytics off; Android app com.sushant.chatone registered (nickname ChatOne)
- Still to do: google-services.json into the repo; Google sign-in OAuth client (needs release SHA-1, done at build); Supabase Google provider (he pastes the client secret himself)
- google-services.json saved to handoff/chat-app/config/ (complete, valid JSON)
- Card contrast: level 1 (the norm) picked 22 Dec 2026
