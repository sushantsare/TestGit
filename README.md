# BPSC TRE 4.0 Admin bot (@bpsctre4_admin_bot)

Admin bot for the Telegram channel https://t.me/bpsctrestet and its discussion group.
Runs free on Deno Deploy: commands arrive by webhook, the schedule is kept in Deno KV,
and a `Deno.cron` job runs every minute to post scheduled items and clean up.

## What it does
- **Posting:** send any message to the bot and tap "चैनल पर भेजें", or `/post text`, or reply `/post`
- **Quizzes:** `/quiz` with question, `A) … D)`, `उत्तर: B`, optional `व्याख्या:`; several quizzes separated by a blank line
- **Schedule (IST):** reply `/schedule 18:30` or `/schedule 21-12 7:00am`; `/queue`; `/unschedule 3`
- **Manage posts:** `/pin`, `/unpin`, `/delete`, `/edit` with a post link like `t.me/bpsctrestet/25`
- **Channel settings:** `/settitle`, `/setdesc`, reply `/setphoto`, `/invite name`, `/stats`
- **Group:** deletes links, other channels' promotion, foreign forwards and spam from members;
  3 warnings → 24 h mute; welcomes new members; admins reply `/mute [hours]`, `/unmute`, `/ban`, `/unban`, `/del`

Only the channel's owner (checked live with Telegram) can command the bot.

## Setup (once)
1. Deno Deploy → New app → this repo, branch `channel-bot`, entrypoint `main.ts`.
2. App settings → Environment variables → add `BOT_TOKEN` = the token BotFather gave for @bpsctre4_admin_bot.
3. Open `https://<your-app>.deno.net/setup` once. It should show `"webhook": "set"`.
4. Send `/help` to @bpsctre4_admin_bot.

Optional variables: `CHANNEL_ID` (default -1003935993266), `GROUP_ID` (default -1003904564608).

## Tests
`deno task test` — unit tests for the quiz/time/link parsers, plus an end-to-end run against a fake Telegram server (48 checks).
