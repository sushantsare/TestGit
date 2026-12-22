# Competitor research — chat app (Dec 2026)

## Apps looked at
- **WhatsApp**: groups, HD media, files up to 2 GB, polls, events, member tags, text stickers, event reminders (Jan 2026), anonymous polls / @all mentions / new group from existing chat (Aug 2026), chat lock, view-once, voice-note transcripts, a Calls tab.
- **Telegram**: usernames, large groups, file sharing, member tags, per-chat "disable sharing" (Mar 2026), checklists, welcome messages, AI editor/summaries, a big Android redesign with a bottom bar (Feb 2026), ownership transfer when the owner leaves.
- **Signal**: usernames instead of phone numbers, privacy-first approach, pinned messages with time limits (Jan 2026), group member labels (Mar 2026), view-once media, call links, encrypted backups, a "name not verified" warning against phishing.

## Common complaints in user reviews (2026)
1. Notifications that don't arrive reliably: the most-cited complaint. → FCM high-priority push plus a battery-optimisation guide.
2. Storage bloat ("48 GB, can't tell what's in it"). → Storage manager screen, auto-download controls.
3. Spam from phone-number discovery; apps that need explicit contact requests get fewer complaints. → Username/QR/link discovery, plus message requests from strangers.
4. Confusing message-deletion controls (Telegram). → Clear "Delete for me / for everyone".
5. Chat history lost after updates or a phone change. → Backup / restore.
6. Short video limits frustrate users. → Explain the 2-minute limit clearly and offer "send as document".

## Layout patterns
- Home: chat list (avatar, name, last message preview, time, unread badge), search at the top, a new-chat button at the bottom right.
- Navigation: bottom bar (Chats / Groups or Updates / Settings); Telegram moved to a bottom bar in 2026.
- Chat screen: messages, an input bar at the bottom with attach + mic/send, long-press menu (reply, react, forward, edit, delete, pin).
- Tablet: list on the left, open chat on the right (Signal redesigned for this in Aug 2026).
