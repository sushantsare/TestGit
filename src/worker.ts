// BPSC TRE 4.0 Admin bot (@bpsctre4_admin_bot) on Cloudflare Workers.
// Webhook for commands, D1 (SQLite) for the schedule, a Cron Trigger every minute.
// Secret: BOT_TOKEN. Binding: DB (D1).

import {
  type Entity,
  formatIST,
  parseMessageRef,
  parseQuizzes,
  parseWhenIST,
  type Quiz,
  spamReason,
  textAfterCommand,
} from "./lib.ts";

export interface Env {
  BOT_TOKEN: string;
  DB: D1Database;
  CHANNEL_ID?: string;
  GROUP_ID?: string;
  TG_API?: string; // only changed for local tests
  FB_PAGE_TOKEN?: string; // Facebook Page access token (secret)
  FB_PAGE_ID?: string;
  FB_API?: string; // only changed for local tests
}

// deno-lint-ignore no-explicit-any
type Any = any;

const CHANNEL_LINK = "https://t.me/bpsctrestet";
const OWN_USERNAMES = ["bpsctrestet", "bpsctre4_admin_bot"];
const WARN_LIMIT = 3;
const MUTE_HOURS_ON_LIMIT = 24;
const MAX_QUIZZES_AT_ONCE = 20; // Workers Free allows 50 outgoing calls per request
const DAY = 24 * 3600 * 1000;

type Job = {
  kind: "copy" | "quiz" | "text";
  parseMode?: string;
  fromChat?: number;
  msgId?: number;
  text?: string;
  preview: string;
  ownerChat: number;
};

class Bot {
  channel: number;
  group: number;
  api: string;
  constructor(public env: Env) {
    this.channel = Number(env.CHANNEL_ID ?? "-1003935993266");
    this.group = Number(env.GROUP_ID ?? "-1003904564608");
    this.api = env.TG_API ?? "https://api.telegram.org";
  }

  // ---------- storage ----------
  static schemaReady = false;
  async schema() {
    if (Bot.schemaReady) return;
    await this.env.DB.batch([
      this.env.DB.prepare("CREATE TABLE IF NOT EXISTS cache (k TEXT PRIMARY KEY, v TEXT NOT NULL, exp INTEGER NOT NULL)"),
      this.env.DB.prepare("CREATE TABLE IF NOT EXISTS jobs (id INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER NOT NULL, data TEXT NOT NULL)"),
      this.env.DB.prepare("CREATE TABLE IF NOT EXISTS dels (at INTEGER NOT NULL, chat INTEGER NOT NULL, msg INTEGER NOT NULL)"),
    ]);
    Bot.schemaReady = true;
  }
  async cacheGet<T>(k: string): Promise<T | null> {
    const r = await this.env.DB.prepare("SELECT v FROM cache WHERE k = ? AND exp > ?").bind(k, Date.now()).first<{ v: string }>();
    return r ? JSON.parse(r.v) as T : null;
  }
  async cacheSet(k: string, v: unknown, ttlMs = 3650 * DAY) {
    await this.env.DB.prepare("INSERT OR REPLACE INTO cache (k, v, exp) VALUES (?, ?, ?)").bind(k, JSON.stringify(v), Date.now() + ttlMs).run();
  }
  async cacheDel(k: string) {
    await this.env.DB.prepare("DELETE FROM cache WHERE k = ?").bind(k).run();
  }
  async deleteLater(chat: number, msg: number, afterMs: number) {
    await this.env.DB.prepare("INSERT INTO dels (at, chat, msg) VALUES (?, ?, ?)").bind(Date.now() + afterMs, chat, msg).run();
  }

  // ---------- Telegram ----------
  async tg(method: string, params: Record<string, unknown> = {}): Promise<Any> {
    const res = await fetch(`${this.api}/bot${this.env.BOT_TOKEN}/${method}`, {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify(params),
    });
    const j: Any = await res.json();
    if (!j.ok) throw new Error(j.description ?? `${method} failed`);
    return j.result;
  }
  async tgForm(method: string, form: FormData): Promise<Any> {
    const res = await fetch(`${this.api}/bot${this.env.BOT_TOKEN}/${method}`, { method: "POST", body: form });
    const j: Any = await res.json();
    if (!j.ok) throw new Error(j.description ?? `${method} failed`);
    return j.result;
  }
  reply(chatId: number, text: string, extra: Record<string, unknown> = {}) {
    return this.tg("sendMessage", { chat_id: chatId, text, disable_web_page_preview: true, ...extra });
  }

  // ---------- who may give orders ----------
  async isChannelOwner(userId: number): Promise<boolean> {
    const cached = await this.cacheGet<boolean>(`owner:${userId}`);
    if (cached !== null) return cached;
    let ok = false;
    try { ok = (await this.tg("getChatMember", { chat_id: this.channel, user_id: userId })).status === "creator"; } catch { ok = false; }
    await this.cacheSet(`owner:${userId}`, ok, 10 * 60 * 1000);
    return ok;
  }
  async isGroupAdmin(msg: Any): Promise<boolean> {
    if (msg.sender_chat && (msg.sender_chat.id === this.group || msg.sender_chat.id === this.channel)) return true;
    if (!msg.from) return false;
    const cached = await this.cacheGet<boolean>(`admin:${msg.from.id}`);
    if (cached !== null) return cached;
    let ok = false;
    try {
      const s = (await this.tg("getChatMember", { chat_id: this.group, user_id: msg.from.id })).status;
      ok = s === "creator" || s === "administrator";
    } catch { ok = false; }
    await this.cacheSet(`admin:${msg.from.id}`, ok, 10 * 60 * 1000);
    return ok;
  }

  // ---------- posting ----------
  sendQuiz(q: Quiz) {
    return this.tg("sendPoll", {
      chat_id: this.channel,
      question: q.question,
      options: q.options.map((text) => ({ text })),
      type: "quiz",
      correct_option_id: q.correct,
      is_anonymous: true,
      ...(q.explanation ? { explanation: q.explanation } : {}),
    });
  }
  async sendQuizzes(text: string): Promise<number> {
    const qs = parseQuizzes(text);
    if (qs.length > MAX_QUIZZES_AT_ONCE) throw new Error(`एक बार में ज़्यादा से ज़्यादा ${MAX_QUIZZES_AT_ONCE} क्विज़ भेजें (अभी ${qs.length} हैं)`);
    for (const q of qs) await this.mirror(await this.sendQuiz(q));
    return qs.length;
  }
  channelMessageId(msg: Any, arg: string | undefined): number | null {
    const fromArg = parseMessageRef(arg);
    if (fromArg) return fromArg;
    const r = msg.reply_to_message;
    if (!r) return null;
    const origin = r.forward_origin;
    if (origin?.type === "channel" && origin.chat?.id === this.channel) return origin.message_id;
    if (r.forward_from_chat?.id === this.channel) return r.forward_from_message_id;
    return null;
  }

  // ---------- private chat with the owner ----------
  async handlePrivate(msg: Any) {
    const chatId = msg.chat.id;
    const userId = msg.from?.id;
    if (!userId || !(await this.isChannelOwner(userId))) {
      await this.reply(chatId, `नमस्ते! 🙏 यह बॉट BPSC TRE 4.0 चैनल के एडमिन के लिए है।\nक्विज़, PYQs और अपडेट के लिए चैनल से जुड़ें: ${CHANNEL_LINK}`);
      return;
    }
    const text: string = msg.text ?? "";
    const entities: Entity[] = msg.entities ?? [];
    const cmdMatch = text.match(/^\/([a-z_]+)(?:@\w+)?/i);
    const cmd = cmdMatch ? cmdMatch[1].toLowerCase() : null;
    const arg = text.split("\n")[0].replace(/^\/\S+\s*/, "").trim();
    const ch = this.channel;

    try {
      if (!cmd) {
        await this.reply(chatId, "इसे चैनल पर भेजूँ?", {
          reply_to_message_id: msg.message_id,
          reply_markup: { inline_keyboard: [[
            { text: "📢 चैनल पर भेजें", callback_data: `post:${msg.message_id}` },
            { text: "❌ नहीं", callback_data: "cancel" },
          ]] },
        });
        return;
      }
      switch (cmd) {
        case "start":
        case "help":
          await this.reply(chatId, HELP);
          return;

        case "post": {
          if (msg.reply_to_message && !arg) {
            const r = msg.reply_to_message;
            if ((r.text ?? "").startsWith("/quiz")) await this.sendQuizzes(r.text);
            else await this.chCopy(chatId, r.message_id);
            await this.reply(chatId, "✅ चैनल पर भेज दिया");
            return;
          }
          const body = textAfterCommand(text, entities);
          if (!body.text.trim()) { await this.reply(chatId, "लिखें: /post आपका टेक्स्ट\nया किसी मैसेज पर reply करके /post"); return; }
          await this.chSend({ text: body.text, entities: body.entities, disable_web_page_preview: true });
          await this.reply(chatId, "✅ चैनल पर भेज दिया");
          return;
        }

        case "quiz": {
          const n = await this.sendQuizzes(text);
          await this.reply(chatId, `✅ ${n} क्विज़ चैनल पर भेज दिए`);
          return;
        }

        case "schedule": {
          const r = msg.reply_to_message;
          if (!r) { await this.reply(chatId, "जिस मैसेज या /quiz को शेड्यूल करना है, उस पर reply करके लिखें: /schedule 18:30"); return; }
          const at = parseWhenIST(arg, Date.now());
          if (!at) { await this.reply(chatId, "समय समझ नहीं आया। ऐसे लिखें: /schedule 18:30 या /schedule 21-12 7:00am"); return; }
          const isQuiz = (r.text ?? "").startsWith("/quiz");
          if (isQuiz) {
            const qs = parseQuizzes(r.text); // catch mistakes now, not at posting time
            if (qs.length > MAX_QUIZZES_AT_ONCE) throw new Error(`एक बार में ज़्यादा से ज़्यादा ${MAX_QUIZZES_AT_ONCE} क्विज़ शेड्यूल करें`);
          }
          const job: Job = isQuiz
            ? { kind: "quiz", text: r.text, preview: "📊 " + preview({ text: r.text.replace(/^\/quiz\s*/, "") }), ownerChat: chatId }
            : { kind: "copy", fromChat: chatId, msgId: r.message_id, preview: preview(r), ownerChat: chatId };
          const row = await this.env.DB.prepare("INSERT INTO jobs (at, data) VALUES (?, ?) RETURNING id").bind(at, JSON.stringify(job)).first<{ id: number }>();
          await this.reply(chatId, `🕒 शेड्यूल हो गया (#${row!.id})\n${formatIST(at)} बजे चैनल पर जाएगा\n${job.preview}`);
          return;
        }

        case "queue": {
          const { results } = await this.env.DB.prepare("SELECT id, at, data FROM jobs ORDER BY at LIMIT 50").all<{ id: number; at: number; data: string }>();
          const lines = results.map((j) => `#${j.id} • ${formatIST(j.at)}\n   ${(JSON.parse(j.data) as Job).preview}`);
          await this.reply(chatId, lines.length ? "🕒 शेड्यूल्ड पोस्ट:\n\n" + lines.join("\n") : "कोई पोस्ट शेड्यूल नहीं है");
          return;
        }

        case "unschedule": {
          const n = Number(arg.replace("#", ""));
          const del = n ? await this.env.DB.prepare("DELETE FROM jobs WHERE id = ? RETURNING id").bind(n).first() : null;
          await this.reply(chatId, del ? `❌ #${n} रद्द कर दिया` : "यह नंबर नहीं मिला। /queue से नंबर देखें");
          return;
        }

        case "pin": {
          const id = this.channelMessageId(msg, arg);
          if (!id) { await this.reply(chatId, "पोस्ट का लिंक दें: /pin t.me/bpsctrestet/25"); return; }
          await this.tg("pinChatMessage", { chat_id: ch, message_id: id });
          await this.reply(chatId, "📌 पिन कर दिया");
          return;
        }

        case "unpin": {
          const id = this.channelMessageId(msg, arg);
          await this.tg("unpinChatMessage", id ? { chat_id: ch, message_id: id } : { chat_id: ch });
          await this.reply(chatId, "पिन हटा दिया");
          return;
        }

        case "delete": {
          const id = this.channelMessageId(msg, arg);
          if (!id) { await this.reply(chatId, "पोस्ट का लिंक दें: /delete t.me/bpsctrestet/25"); return; }
          await this.tg("deleteMessage", { chat_id: ch, message_id: id });
          await this.reply(chatId, "🗑️ पोस्ट डिलीट कर दी");
          return;
        }

        case "edit": {
          const id = this.channelMessageId(msg, arg);
          const nl = text.indexOf("\n");
          if (!id || nl < 0) { await this.reply(chatId, "ऐसे लिखें:\n/edit t.me/bpsctrestet/25\nनया टेक्स्ट"); return; }
          const newText = text.slice(nl + 1);
          const newEntities = entities.filter((e) => e.offset > nl).map((e) => ({ ...e, offset: e.offset - nl - 1 }));
          try {
            await this.tg("editMessageText", { chat_id: ch, message_id: id, text: newText, entities: newEntities, disable_web_page_preview: true });
          } catch (err) {
            if (!/no text|there is no text/i.test((err as Error).message)) throw err;
            await this.tg("editMessageCaption", { chat_id: ch, message_id: id, caption: newText, caption_entities: newEntities });
          }
          await this.reply(chatId, "✏️ पोस्ट बदल दी");
          return;
        }

        case "settitle": {
          if (!arg) { await this.reply(chatId, "लिखें: /settitle नया नाम"); return; }
          await this.tg("setChatTitle", { chat_id: ch, title: arg.slice(0, 128) });
          await this.reply(chatId, "✅ चैनल का नाम बदल दिया");
          return;
        }

        case "setdesc": {
          const desc = textAfterCommand(text).text.trim();
          await this.tg("setChatDescription", { chat_id: ch, description: desc.slice(0, 255) });
          await this.reply(chatId, desc ? "✅ विवरण बदल दिया" : "✅ विवरण हटा दिया");
          return;
        }

        case "setphoto": {
          const r = msg.reply_to_message;
          const photo = r?.photo?.[r.photo.length - 1];
          const doc = r?.document?.mime_type?.startsWith("image/") ? r.document : null;
          const fileId = photo?.file_id ?? doc?.file_id;
          if (!fileId) { await this.reply(chatId, "किसी फोटो पर reply करके /setphoto लिखें"); return; }
          const f = await this.tg("getFile", { file_id: fileId });
          const bytes = await (await fetch(`${this.api}/file/bot${this.env.BOT_TOKEN}/${f.file_path}`)).arrayBuffer();
          const form = new FormData();
          form.append("chat_id", String(ch));
          form.append("photo", new Blob([bytes]), "photo.jpg");
          await this.tgForm("setChatPhoto", form);
          await this.reply(chatId, "✅ चैनल फोटो बदल दी");
          return;
        }

        case "invite": {
          const link = await this.tg("createChatInviteLink", { chat_id: ch, ...(arg ? { name: arg.slice(0, 32) } : {}) });
          await this.reply(chatId, `🔗 नया इनवाइट लिंक${arg ? ` (${arg})` : ""}:\n${link.invite_link}`);
          return;
        }

        case "stats": {
          const [c, g] = await Promise.all([
            this.tg("getChatMemberCount", { chat_id: ch }),
            this.tg("getChatMemberCount", { chat_id: this.group }).catch(() => "?"),
          ]);
          const q = await this.env.DB.prepare("SELECT COUNT(*) AS n FROM jobs").first<{ n: number }>();
          await this.reply(chatId, `📊 चैनल सब्सक्राइबर: ${c}\n👥 ग्रुप सदस्य: ${g}\n🕒 शेड्यूल्ड पोस्ट: ${q?.n ?? 0}`);
          return;
        }

        case "unban": {
          const uid = Number(arg);
          if (!uid) { await this.reply(chatId, "ग्रुप में उस व्यक्ति के मैसेज पर reply करके /unban लिखें, या यहाँ: /unban यूज़र-ID"); return; }
          await this.tg("unbanChatMember", { chat_id: this.group, user_id: uid, only_if_banned: true });
          await this.reply(chatId, "✅ बैन हटा दिया");
          return;
        }

        case "fb": {
          if (!this.fbReady()) { await this.reply(chatId, "Facebook पेज अभी जुड़ा नहीं है।"); return; }
          if (arg === "on" || arg === "off") {
            await this.cacheSet("fb:auto", arg === "on");
            await this.reply(chatId, arg === "on" ? "✅ हर चैनल पोस्ट अब Facebook पेज पर भी जाएगी" : "⏸️ Facebook पर अपने-आप पोस्ट बंद");
            return;
          }
          await this.reply(chatId, `Facebook पेज: जुड़ा हुआ ✅\nअपने-आप पोस्ट: ${(await this.fbAuto()) ? "चालू" : "बंद"}\n\n/fb on या /fb off\n/fbpost टेक्स्ट → सिर्फ़ Facebook पर`);
          return;
        }

        case "fbpost": {
          if (!this.fbReady()) { await this.reply(chatId, "Facebook पेज अभी जुड़ा नहीं है।"); return; }
          const r = msg.reply_to_message;
          if (r && !arg) {
            await this.crossPost(r);
          } else {
            const body = textAfterCommand(text).text.trim();
            if (!body) { await this.reply(chatId, "लिखें: /fbpost आपका टेक्स्ट\nया किसी मैसेज/फोटो पर reply करके /fbpost"); return; }
            await this.fb(`${this.env.FB_PAGE_ID}/feed`, { message: this.withFooter(body) });
          }
          await this.reply(chatId, "✅ Facebook पेज पर पोस्ट हो गई");
          return;
        }

        default:
          await this.reply(chatId, "यह कमांड नहीं पहचानी। /help देखें");
      }
    } catch (err) {
      await this.reply(chatId, `⚠️ नहीं हो पाया: ${(err as Error).message}`);
    }
  }

  // ---------- buttons ----------
  async handleCallback(cb: Any) {
    const chatId = cb.message?.chat?.id;
    if (!(await this.isChannelOwner(cb.from.id))) {
      await this.tg("answerCallbackQuery", { callback_query_id: cb.id, text: "सिर्फ़ एडमिन के लिए" });
      return;
    }
    try {
      if (cb.data === "cancel") {
        await this.tg("deleteMessage", { chat_id: chatId, message_id: cb.message.message_id });
        await this.tg("answerCallbackQuery", { callback_query_id: cb.id });
        return;
      }
      const m = String(cb.data).match(/^post:(\d+)$/);
      if (m) {
        await this.chCopy(chatId, Number(m[1]));
        await this.tg("editMessageText", { chat_id: chatId, message_id: cb.message.message_id, text: "✅ चैनल पर भेज दिया" });
        await this.tg("answerCallbackQuery", { callback_query_id: cb.id, text: "भेज दिया" });
      }
    } catch (err) {
      await this.tg("answerCallbackQuery", { callback_query_id: cb.id, text: "⚠️ " + (err as Error).message, show_alert: true });
    }
  }

  // ---------- discussion group ----------
  async warn(msg: Any, reason: string) {
    const user = msg.from;
    const key = `warn:${user.id}`;
    const count = ((await this.cacheGet<number>(key)) ?? 0) + 1;
    if (count >= WARN_LIMIT) {
      await this.cacheDel(key);
      await this.tg("restrictChatMember", {
        chat_id: this.group, user_id: user.id, permissions: { can_send_messages: false },
        until_date: Math.floor(Date.now() / 1000) + MUTE_HOURS_ON_LIMIT * 3600,
      });
      const m = await this.reply(this.group, `🔇 ${displayName(user)} को ${MUTE_HOURS_ON_LIMIT} घंटे के लिए म्यूट किया गया (${WARN_LIMIT} चेतावनी पूरी)।`);
      await this.deleteLater(this.group, m.message_id, 5 * 60 * 1000);
    } else {
      await this.cacheSet(key, count, 7 * DAY);
      const m = await this.reply(this.group, `⚠️ ${displayName(user)}, आपका मैसेज हटाया गया (${reason})। इस ग्रुप में लिंक/प्रचार मना है। चेतावनी ${count}/${WARN_LIMIT}`);
      await this.deleteLater(this.group, m.message_id, 60 * 1000);
    }
  }

  async handleGroup(msg: Any) {
    if (msg.is_automatic_forward) return;
    const gr = this.group;
    if (msg.new_chat_members) {
      await this.tg("deleteMessage", { chat_id: gr, message_id: msg.message_id }).catch(() => {});
      for (const u of msg.new_chat_members) {
        if (u.is_bot) continue;
        const w = await this.reply(gr, `👋 ${displayName(u)}, BPSC TRE 4.0 चर्चा ग्रुप में स्वागत है!\nयहाँ विषय से जुड़े सवाल पूछें। लिंक और प्रचार मना है।\n📢 चैनल: ${CHANNEL_LINK}`);
        await this.deleteLater(gr, w.message_id, 5 * 60 * 1000);
      }
      return;
    }
    if (msg.left_chat_member) {
      await this.tg("deleteMessage", { chat_id: gr, message_id: msg.message_id }).catch(() => {});
      return;
    }
    const text: string = msg.text ?? msg.caption ?? "";
    const admin = await this.isGroupAdmin(msg);

    const cmdMatch = text.match(/^\/(mute|unmute|ban|unban|del)(?:@\w+)?\b\s*(\S*)/i);
    if (cmdMatch && admin) {
      const cmd = cmdMatch[1].toLowerCase();
      const target = msg.reply_to_message;
      await this.tg("deleteMessage", { chat_id: gr, message_id: msg.message_id }).catch(() => {});
      if (!target?.from || target.from.is_bot || target.sender_chat) return;
      const uid = target.from.id;
      try {
        if (cmd === "del") {
          await this.tg("deleteMessage", { chat_id: gr, message_id: target.message_id });
        } else if (cmd === "mute") {
          const hours = Number(cmdMatch[2]) || 24;
          await this.tg("restrictChatMember", { chat_id: gr, user_id: uid, permissions: { can_send_messages: false }, until_date: Math.floor(Date.now() / 1000) + hours * 3600 });
          const m = await this.reply(gr, `🔇 ${displayName(target.from)} को ${hours} घंटे के लिए म्यूट किया गया।`);
          await this.deleteLater(gr, m.message_id, 5 * 60 * 1000);
        } else if (cmd === "unmute") {
          await this.tg("restrictChatMember", {
            chat_id: gr, user_id: uid, use_independent_chat_permissions: false,
            permissions: { can_send_messages: true, can_send_audios: true, can_send_documents: true, can_send_photos: true, can_send_videos: true, can_send_video_notes: true, can_send_voice_notes: true, can_send_polls: true, can_send_other_messages: true, can_add_web_page_previews: true, can_invite_users: true },
          });
          const m = await this.reply(gr, `🔊 ${displayName(target.from)} अब मैसेज भेज सकते हैं।`);
          await this.deleteLater(gr, m.message_id, 5 * 60 * 1000);
        } else if (cmd === "ban") {
          await this.tg("banChatMember", { chat_id: gr, user_id: uid });
          await this.tg("deleteMessage", { chat_id: gr, message_id: target.message_id }).catch(() => {});
          const m = await this.reply(gr, `🚫 ${displayName(target.from)} को ग्रुप से बैन किया गया।`);
          await this.deleteLater(gr, m.message_id, 5 * 60 * 1000);
        } else if (cmd === "unban") {
          await this.tg("unbanChatMember", { chat_id: gr, user_id: uid, only_if_banned: true });
        }
      } catch (err) {
        const m = await this.reply(gr, `⚠️ ${(err as Error).message}`);
        await this.deleteLater(gr, m.message_id, 60 * 1000);
      }
      return;
    }
    if (admin || !msg.from || msg.from.is_bot) return;

    const fwd = msg.forward_origin;
    const foreign = fwd && (fwd.type === "channel" || fwd.type === "chat") && fwd.chat?.id !== this.channel;
    const reason = foreign
      ? "दूसरे चैनल/ग्रुप से फॉरवर्ड"
      : spamReason(text, [...(msg.entities ?? []), ...(msg.caption_entities ?? [])], OWN_USERNAMES);
    if (reason) {
      await this.tg("deleteMessage", { chat_id: gr, message_id: msg.message_id }).catch(() => {});
      await this.warn(msg, reason);
    }
  }

  // ---------- every minute ----------
  async tick() {
    await this.schema();
    const now = Date.now();
    const { results } = await this.env.DB.prepare("SELECT id FROM jobs WHERE at <= ? ORDER BY at LIMIT 5").bind(now).all<{ id: number }>();
    for (const { id } of results) {
      // Claim first so a job can never be posted twice
      const row = await this.env.DB.prepare("DELETE FROM jobs WHERE id = ? RETURNING data").bind(id).first<{ data: string }>();
      if (!row) continue;
      const job = JSON.parse(row.data) as Job;
      try {
        if (job.kind === "quiz") await this.sendQuizzes(job.text!);
        else if (job.kind === "text") await this.chSend({ text: job.text, disable_web_page_preview: true, ...(job.parseMode ? { parse_mode: job.parseMode } : {}) });
        else await this.chCopy(job.fromChat!, job.msgId!);
      } catch (err) {
        await this.reply(job.ownerChat, `⚠️ शेड्यूल्ड पोस्ट #${id} नहीं जा पाई: ${(err as Error).message}\n${job.preview}`).catch(() => {});
      }
    }
    const dels = await this.env.DB.prepare("DELETE FROM dels WHERE at <= ? RETURNING chat, msg").bind(now).all<{ chat: number; msg: number }>();
    for (const d of dels.results.slice(0, 20)) await this.tg("deleteMessage", { chat_id: d.chat, message_id: d.msg }).catch(() => {});
    await this.env.DB.prepare("DELETE FROM cache WHERE exp <= ?").bind(now).run();
  }

  // ---------- Facebook Page ----------
  fbReady(): boolean { return !!(this.env.FB_PAGE_TOKEN && this.env.FB_PAGE_ID); }
  async fbAuto(): Promise<boolean> { return (await this.cacheGet<boolean>("fb:auto")) ?? true; }

  async fb(path: string, params: Record<string, string> | FormData): Promise<Any> {
    const api = this.env.FB_API ?? "https://graph.facebook.com";
    let body: BodyInit;
    if (params instanceof FormData) { params.append("access_token", this.env.FB_PAGE_TOKEN!); body = params; }
    else body = new URLSearchParams({ ...params, access_token: this.env.FB_PAGE_TOKEN! });
    const res = await fetch(`${api}/${path}`, { method: "POST", body });
    const j: Any = await res.json();
    if (j.error) throw new Error("Facebook: " + (j.error.message ?? "error"));
    return j;
  }

  withFooter(text: string): string {
    const t = text.trim();
    return t.includes("t.me/bpsctrestet") ? t : `${t}${t ? "\n\n" : ""}📢 टेलीग्राम चैनल: ${CHANNEL_LINK}`;
  }

  async fbPhoto(fileId: string, caption: string): Promise<string> {
    const f = await this.tg("getFile", { file_id: fileId });
    const bytes = await (await fetch(`${this.api}/file/bot${this.env.BOT_TOKEN}/${f.file_path}`)).arrayBuffer();
    const form = new FormData();
    form.append("caption", caption);
    form.append("source", new Blob([bytes]), "photo.jpg");
    return (await this.fb(`${this.env.FB_PAGE_ID}/photos`, form)).post_id ?? "";
  }

  /** Copy one Telegram message (channel post) to the Facebook Page. Returns the Facebook post id. */
  async crossPost(msg: Any, link?: string): Promise<string> {
    const page = this.env.FB_PAGE_ID!;
    const text: string = msg.text ?? msg.caption ?? "";
    if (msg.poll) {
      const letters = "ABCDEFGHIJ";
      const q = msg.poll;
      const body = `📊 ${q.question}\n\n${q.options.map((o: Any, i: number) => `${letters[i]}) ${o.text}`).join("\n")}\n\nअपना उत्तर कमेंट करें 👇`;
      const post = await this.fb(`${page}/feed`, { message: this.withFooter(body) });
      if (typeof q.correct_option_id === "number") {
        const ans = `✅ सही उत्तर: ${letters[q.correct_option_id]}) ${q.options[q.correct_option_id].text}${q.explanation ? "\n💡 " + q.explanation : ""}`;
        await this.fb(`${post.id}/comments`, { message: ans });
      }
      return post.id;
    }
    if (msg.photo) return await this.fbPhoto(msg.photo[msg.photo.length - 1].file_id, this.withFooter(text));
    if (msg.document || msg.video || msg.audio || msg.voice || msg.animation) {
      const name = msg.document?.file_name ? `📄 ${msg.document.file_name}\n` : "";
      const where = link ? `\n\n📥 टेलीग्राम पर देखें/डाउनलोड करें: ${link}` : "";
      return (await this.fb(`${page}/feed`, { message: this.withFooter(`${text ? text + "\n\n" : ""}${name}`.trim() + where) })).id;
    }
    if (!text.trim()) return "";
    return (await this.fb(`${page}/feed`, { message: this.withFooter(text) })).id;
  }

  /** Mirror one channel post to Facebook. Accepts a full message, or a message id the bot just posted. */
  async mirror(m: Any): Promise<void> {
    if (!this.fbReady() || !(await this.fbAuto())) return;
    let msg = m;
    try {
      if (typeof m === "number") {
        // copyMessage only returns an id: forward the new post to the owner quietly to read it, then remove the copy
        const owner = await this.ownerChatId();
        msg = await this.tg("forwardMessage", { chat_id: owner, from_chat_id: this.channel, message_id: m, disable_notification: true });
        await this.tg("deleteMessage", { chat_id: owner, message_id: msg.message_id }).catch(() => {});
        msg = { ...msg, message_id: m };
      }
      if (!(msg.text || msg.caption || msg.photo || msg.poll || msg.document || msg.video || msg.audio)) return;
      const link = `${CHANNEL_LINK}/${msg.message_id}`;
      const id = await this.crossPost(msg, link);
      if (id) await this.cacheSet(`fbpost:${msg.message_id}`, id, 90 * DAY);
    } catch (err) {
      const link = `${CHANNEL_LINK}/${typeof m === "number" ? m : m?.message_id}`;
      await this.reply(await this.ownerChatId(), `⚠️ Facebook पर पोस्ट नहीं हो पाई (${link}): ${(err as Error).message}`).catch(() => {});
    }
  }

  async handleChannelPost(msg: Any) {
    if (msg.chat?.id !== this.channel) return;
    await this.mirror(msg);
  }

  /** Post to the channel through these helpers so Facebook gets a copy too. */
  async chSend(params: Record<string, unknown>): Promise<Any> {
    const m = await this.tg("sendMessage", { chat_id: this.channel, ...params });
    await this.mirror(m);
    return m;
  }
  async chCopy(fromChat: number, messageId: number): Promise<number> {
    const r = await this.tg("copyMessage", { chat_id: this.channel, from_chat_id: fromChat, message_id: messageId });
    await this.mirror(r.message_id);
    return r.message_id;
  }

  // ---------- Claude's private entry point (/agent) ----------
  // Same powers as the owner's commands, as a JSON list of actions.
  async agentSecret(): Promise<string> {
    const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("agent:" + this.env.BOT_TOKEN));
    return [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
  }

  async ownerChatId(): Promise<number> {
    const cached = await this.cacheGet<number>("ownerChat");
    if (cached) return cached;
    const admins: Any[] = await this.tg("getChatAdministrators", { chat_id: this.channel });
    const owner = admins.find((a) => a.status === "creator");
    if (!owner) throw new Error("channel owner not found");
    await this.cacheSet("ownerChat", owner.user.id);
    return owner.user.id;
  }

  async agentAction(a: Any): Promise<unknown> {
    const ch = this.channel;
    const ref = (v: unknown) => {
      const id = parseMessageRef(v == null ? undefined : String(v));
      if (!id) throw new Error("message id or link needed");
      return id;
    };
    const opt = (pm?: string) => (pm ? { parse_mode: pm } : {});
    switch (a.action) {
      case "post": {
        if (a.fromChat && a.msgId) return await this.chCopy(a.fromChat, a.msgId);
        if (!a.text) throw new Error("text needed");
        return (await this.chSend({ text: a.text, disable_web_page_preview: a.preview !== true, ...opt(a.parseMode) })).message_id;
      }
      case "quiz":
        return await this.sendQuizzes(String(a.text ?? "").startsWith("/quiz") ? a.text : "/quiz\n" + a.text);
      case "group":
        return (await this.tg("sendMessage", { chat_id: this.group, text: a.text, disable_web_page_preview: true, ...opt(a.parseMode) })).message_id;
      case "schedule": {
        const at = typeof a.at === "number" ? a.at : (parseWhenIST(String(a.at ?? ""), Date.now()) ?? Date.parse(String(a.at)));
        if (!at || Number.isNaN(at) || at <= Date.now()) throw new Error(`bad or past time: ${a.at}`);
        const owner = await this.ownerChatId();
        let job: Job;
        if (a.fromChat && a.msgId) job = { kind: "copy", fromChat: a.fromChat, msgId: a.msgId, preview: a.preview ?? "(file)", ownerChat: owner };
        else if (a.quiz) {
          const t = String(a.quiz).startsWith("/quiz") ? a.quiz : "/quiz\n" + a.quiz;
          parseQuizzes(t);
          job = { kind: "quiz", text: t, preview: "📊 " + preview({ text: String(a.quiz) }), ownerChat: owner };
        } else if (a.text) job = { kind: "text", text: a.text, parseMode: a.parseMode, preview: preview({ text: a.text }), ownerChat: owner };
        else throw new Error("schedule needs text, quiz or a file");
        const row = await this.env.DB.prepare("INSERT INTO jobs (at, data) VALUES (?, ?) RETURNING id").bind(at, JSON.stringify(job)).first<{ id: number }>();
        return { id: row!.id, at: formatIST(at) };
      }
      case "queue": {
        const { results } = await this.env.DB.prepare("SELECT id, at, data FROM jobs ORDER BY at LIMIT 50").all<{ id: number; at: number; data: string }>();
        return results.map((j) => ({ id: j.id, at: formatIST(j.at), preview: (JSON.parse(j.data) as Job).preview }));
      }
      case "unschedule":
        return !!(await this.env.DB.prepare("DELETE FROM jobs WHERE id = ? RETURNING id").bind(Number(a.id)).first());
      case "pin": return await this.tg("pinChatMessage", { chat_id: ch, message_id: ref(a.id), disable_notification: a.silent === true });
      case "unpin": return await this.tg("unpinChatMessage", a.id ? { chat_id: ch, message_id: ref(a.id) } : { chat_id: ch });
      case "delete": return await this.tg("deleteMessage", { chat_id: a.chat === "group" ? this.group : ch, message_id: ref(a.id) });
      case "edit":
        try {
          return await this.tg("editMessageText", { chat_id: ch, message_id: ref(a.id), text: a.text, disable_web_page_preview: true, ...opt(a.parseMode) });
        } catch (err) {
          if (!/no text/i.test((err as Error).message)) throw err;
          return await this.tg("editMessageCaption", { chat_id: ch, message_id: ref(a.id), caption: a.text, ...opt(a.parseMode) });
        }
      case "settitle": return await this.tg("setChatTitle", { chat_id: a.chat === "group" ? this.group : ch, title: String(a.text).slice(0, 128) });
      case "setdesc": return await this.tg("setChatDescription", { chat_id: a.chat === "group" ? this.group : ch, description: String(a.text ?? "").slice(0, 255) });
      case "setphoto": {
        if (!a.fileId) throw new Error("fileId of an uploaded photo needed");
        const f = await this.tg("getFile", { file_id: a.fileId });
        const bytes = await (await fetch(`${this.api}/file/bot${this.env.BOT_TOKEN}/${f.file_path}`)).arrayBuffer();
        const form = new FormData();
        form.append("chat_id", String(a.chat === "group" ? this.group : ch));
        form.append("photo", new Blob([bytes]), "photo.jpg");
        return await this.tgForm("setChatPhoto", form);
      }
      case "invite": return (await this.tg("createChatInviteLink", { chat_id: ch, ...(a.name ? { name: String(a.name).slice(0, 32) } : {}) })).invite_link;
      case "stats": {
        const [c, g] = await Promise.all([
          this.tg("getChatMemberCount", { chat_id: ch }),
          this.tg("getChatMemberCount", { chat_id: this.group }).catch(() => null),
        ]);
        return { channel: c, group: g };
      }
      case "notify": return (await this.reply(await this.ownerChatId(), String(a.text))).message_id;
      case "fb": {
        if (!this.fbReady()) throw new Error("Facebook is not connected yet (FB_PAGE_TOKEN / FB_PAGE_ID)");
        if (a.fileId && a.fromChat) {
          // an uploaded file: photos go up as photos, other files as text with the Telegram link if given
          const photoLike = /\.(jpe?g|png|webp)$/i.test(String(a.preview ?? "")) || a.isPhoto;
          if (photoLike) return await this.fbPhoto(a.fileId, this.withFooter(String(a.caption ?? a.text ?? "")));
        }
        if (!a.text) throw new Error("text needed");
        return (await this.fb(`${this.env.FB_PAGE_ID}/feed`, { message: a.footer === false ? String(a.text) : this.withFooter(String(a.text)) })).id;
      }
      case "fbcheck": {
        if (!this.fbReady()) throw new Error("Facebook is not connected yet");
        const api = this.env.FB_API ?? "https://graph.facebook.com";
        const get = async (q: string) => (await (await fetch(`${api}/${q}${q.includes("?") ? "&" : "?"}access_token=${encodeURIComponent(this.env.FB_PAGE_TOKEN!)}`)).json() as Any);
        const me = await get("me?fields=id,name");
        const page = await get(`${this.env.FB_PAGE_ID}?fields=id,name`);
        const t = String(this.env.FB_PAGE_TOKEN ?? "");
        return { me: me.error ? me.error.message : me, page: page.error ? page.error.message : page, pageId: this.env.FB_PAGE_ID, tokenLength: t.length, tokenHasSpaces: /\s/.test(t), tokenQuoted: /["']/.test(t) };
      }
      case "fbauto": await this.cacheSet("fb:auto", a.on !== false); return a.on !== false;
      default: throw new Error(`unknown action: ${a.action}`);
    }
  }

  async hookSecret(): Promise<string> {
    const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("bpsctre4:" + this.env.BOT_TOKEN));
    return [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("").slice(0, 48);
  }
}

function preview(m: Any): string {
  const t = (m.text ?? m.caption ?? "").replace(/\s+/g, " ").trim();
  const kind = m.photo ? "📷 " : m.video ? "🎬 " : m.document ? "📄 " : m.poll ? "📊 " : m.audio || m.voice ? "🎵 " : "";
  return (kind + (t.length > 50 ? t.slice(0, 50) + "…" : t)).trim() || "(मीडिया)";
}

function displayName(u: Any): string {
  return [u.first_name, u.last_name].filter(Boolean).join(" ") || u.username || "साथी";
}

const HELP = `🤖 BPSC TRE 4.0 एडमिन बॉट

📢 पोस्ट
• कोई भी मैसेज/फोटो/PDF/वीडियो मुझे भेजें → "चैनल पर भेजें" बटन दबाएँ
• /post टेक्स्ट → सीधे चैनल पर
• किसी मैसेज पर reply करके /post → वही मैसेज चैनल पर

📊 क्विज़ (Telegram quiz)
/quiz
प्रश्न यहाँ लिखें
A) विकल्प 1
B) विकल्प 2
C) विकल्प 3
D) विकल्प 4
उत्तर: B
व्याख्या: (ज़रूरी नहीं)
(कई क्विज़ एक साथ, ज़्यादा से ज़्यादा ${MAX_QUIZZES_AT_ONCE}: हर क्विज़ के बीच एक खाली लाइन)

🕒 शेड्यूल (भारतीय समय)
• किसी मैसेज या /quiz पर reply करके: /schedule 18:30 या /schedule 21-12 7:00am
• /queue → सभी शेड्यूल्ड पोस्ट
• /unschedule नंबर → रद्द करें

📌 पोस्ट मैनेज (लिंक जैसे t.me/bpsctrestet/25, या चैनल से फॉरवर्ड किए मैसेज पर reply)
• /pin लिंक   • /unpin लिंक (या सिर्फ /unpin = सबसे ऊपर वाला)
• /delete लिंक
• /edit लिंक  (अगली लाइन में नया टेक्स्ट)

⚙️ चैनल
• /settitle नया नाम
• /setdesc नया विवरण
• फोटो पर reply करके /setphoto
• /invite नाम → नया इनवाइट लिंक
• /stats → सब्सक्राइबर संख्या

📘 Facebook पेज
• हर चैनल पोस्ट अपने-आप Facebook पेज पर भी (क्विज़ का उत्तर पहले कमेंट में)
• /fb → स्थिति   • /fb on / /fb off
• /fbpost टेक्स्ट → सिर्फ़ Facebook पर (या किसी मैसेज पर reply करके)

🛡️ ग्रुप (ग्रुप में किसी के मैसेज पर reply करके)
• /mute [घंटे]  • /unmute  • /ban  • /unban  • /del
• लिंक, दूसरे चैनल का प्रचार और स्पैम अपने-आप डिलीट; ${WARN_LIMIT} चेतावनी के बाद ${MUTE_HOURS_ON_LIMIT} घंटे म्यूट
• नए सदस्यों का स्वागत अपने-आप`;

export default {
  async fetch(req: Request, env: Env): Promise<Response> {
    if (!env.BOT_TOKEN) return new Response("BOT_TOKEN is not set yet", { status: 500 });
    const bot = new Bot(env);
    const url = new URL(req.url);
    const secret = await bot.hookSecret();

    if (url.pathname === "/setup") {
      // Points Telegram at this Worker. Safe to open any number of times.
      await bot.schema();
      await bot.tg("setWebhook", {
        url: `${url.origin}/hook/${secret}`,
        secret_token: secret,
        allowed_updates: ["message", "callback_query", "channel_post"],
        drop_pending_updates: true,
      });
      const me = await bot.tg("getMe");
      return Response.json({ ok: true, bot: "@" + me.username, webhook: "set" });
    }


    if (url.pathname === "/agent" && req.method === "POST") {
      if (req.headers.get("x-agent-key") !== (await bot.agentSecret())) return new Response("forbidden", { status: 403 });
      await bot.schema();
      const body: Any = await req.json();
      const actions: Any[] = Array.isArray(body) ? body : body.actions ?? [];
      const results: Any[] = [];
      for (const a of actions.slice(0, 20)) {
        try { results.push({ action: a.action, ok: true, result: await bot.agentAction(a) }); }
        catch (err) { results.push({ action: a.action, ok: false, error: (err as Error).message }); }
      }
      return Response.json({ ok: results.every((r) => r.ok), results });
    }

    if (url.pathname === `/hook/${secret}` && req.method === "POST") {
      if (req.headers.get("x-telegram-bot-api-secret-token") !== secret) return new Response("forbidden", { status: 403 });
      const update: Any = await req.json();
      try {
        await bot.schema();
        if (update.callback_query) await bot.handleCallback(update.callback_query);
        const msg = update.message;
        if (update.channel_post) await bot.handleChannelPost(update.channel_post);
        if (msg?.chat?.type === "private") await bot.handlePrivate(msg);
        else if (msg?.chat?.id === bot.group) await bot.handleGroup(msg);
      } catch (err) {
        console.error("update failed", err);
      }
      return new Response("ok");
    }

    return new Response("BPSC TRE 4.0 Admin bot is running ✅");
  },

  async scheduled(_event: ScheduledController, env: Env, ctx: ExecutionContext) {
    if (!env.BOT_TOKEN) return;
    ctx.waitUntil(new Bot(env).tick());
  },
};
