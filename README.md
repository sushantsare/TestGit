# BPSC TRE 4.0 Admin bot (@bpsctre4_admin_bot)

Admin bot for the Telegram channel https://t.me/bpsctrestet and its discussion group.
Runs free on **Cloudflare Workers**: commands arrive by webhook, the schedule is kept in
**D1** (SQLite), and a Cron Trigger runs every minute to post scheduled items and clean up.

## What it does
- **Posting:** send any message to the bot and tap "चैनल पर भेजें", or `/post text`, or reply `/post`
- **Quizzes:** `/quiz` with question, `A) … D)`, `उत्तर: B`, optional `व्याख्या:`; up to 20 quizzes separated by blank lines
- **Schedule (IST):** reply `/schedule 18:30` or `/schedule 21-12 7:00am`; `/queue`; `/unschedule 3`
- **Manage posts:** `/pin`, `/unpin`, `/delete`, `/edit` with a post link like `t.me/bpsctrestet/25`
- **Channel settings:** `/settitle`, `/setdesc`, reply `/setphoto`, `/invite name`, `/stats`
- **Group:** deletes links, other channels' promotion, foreign forwards and spam from members;
  3 warnings → 24 h mute; welcomes new members; admins reply `/mute [hours]`, `/unmute`, `/ban`, `/unban`, `/del`

Only the channel's owner (checked live with Telegram) can command the bot.

## Setup (once)
1. Cloudflare dashboard → Workers & Pages → Create → Import a repository → `sushantsare/testgit`,
   branch `channel-bot`. Deploy command: `npx wrangler deploy` (the D1 database is created on first deploy).
2. Worker → Settings → Variables and Secrets → add secret `BOT_TOKEN` = the BotFather token for @bpsctre4_admin_bot.
3. Open `https://bpsctre4-admin-bot.<your-subdomain>.workers.dev/setup` once. It should show `"webhook": "set"`.
4. Send `/help` to @bpsctre4_admin_bot.

Optional variables: `CHANNEL_ID` (default -1003935993266), `GROUP_ID` (default -1003904564608).

## Tests
`npm test` — parser unit tests plus 66 end-to-end checks that run the Worker locally (`wrangler dev`)
against a fake Telegram server, including the every-minute scheduler.

## Claude's command queue (works with your laptop off)
Claude pushes a JSON file to `commands/` on this branch. The **Channel commands** GitHub Action
sends it to the Worker's private `/agent` entry point (key derived from `BOT_TOKEN`), and writes the
outcome to `commands/results/`. Needs the repository secret `BOT_TOKEN` (Settings → Secrets and
variables → Actions). Example:

```json
{ "actions": [
  { "action": "post", "text": "<b>आज का क्विज़</b>", "parseMode": "HTML" },
  { "action": "quiz", "text": "प्रश्न?\nA) …\nB) …\nउत्तर: B" },
  { "action": "schedule", "at": "21-12 07:00", "text": "सुप्रभात!" },
  { "action": "post", "file": "commands/files/notes.pdf", "caption": "नोट्स" }
] }
```
Actions: post, quiz, group, schedule, queue, unschedule, pin, unpin, delete, edit, settitle, setdesc,
setphoto, invite, stats, notify.

## Facebook Page (BPSC TRE 4.0)
Every channel post (yours or the bot's) is copied to the Facebook Page: text as a post, photos as photos,
PDFs/videos as text with the Telegram link, quizzes as a text question with the answer in the first comment.
Needs Worker secret `FB_PAGE_TOKEN` and variable `FB_PAGE_ID`. Owner commands: `/fb`, `/fb on|off`, `/fbpost`.
Agent actions: `fb` {text | file}, `fbauto` {on}.
