// BPSC TRE 4.0 Admin bot (@bpsctre4_admin_bot)
// Runs on Deno Deploy: webhook for commands, Deno KV for the schedule, Deno.cron every minute.
// Only one secret is needed: the BOT_TOKEN environment variable.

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

const TOKEN = Deno.env.get("BOT_TOKEN") ?? "";
const API = Deno.env.get("TG_API") ?? "https://api.telegram.org"; // only changed for local tests
const CHANNEL_ID = Number(Deno.env.get("CHANNEL_ID") ?? "-1003935993266"); // BPSC TRE 4.0 (t.me/bpsctrestet)
const GROUP_ID = Number(Deno.env.get("GROUP_ID") ?? "-1003904564608"); // linked discussion group
const CHANNEL_LINK = "https://t.me/bpsctrestet";
const OWN_USERNAMES = ["bpsctrestet", "bpsctre4_admin_bot"];
const WARN_LIMIT = 3;
const MUTE_HOURS_ON_LIMIT = 24;

const KV_PATH = Deno.env.get("KV_PATH"); // only set for local tests
const kv = KV_PATH ? await Deno.openKv(KV_PATH) : await Deno.openKv();

// deno-lint-ignore no-explicit-any
type Any = any;

// ---------- Telegram API ----------

async function tg(method: string, params: Record<string, unknown> = {}): Promise<Any> {
  const res = await fetch(`${API}/bot${TOKEN}/${method}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(params),
  });
  const j = await res.json();
  if (!j.ok) throw new Error(j.description ?? `${method} failed`);
  return j.result;
}

async function tgForm(method: string, form: FormData): Promise<Any> {
  const res = await fetch(`${API}/bot${TOKEN}/${method}`, { method: "POST", body: form });
  const j = await res.json();
  if (!j.ok) throw new Error(j.description ?? `${method} failed`);
  return j.result;
}

async function reply(chatId: number, text: string, extra: Record<string, unknown> = {}) {
  return await tg("sendMessage", { chat_id: chatId, text, disable_web_page_preview: true, ...extra });
}

async function hookSecret(): Promise<string> {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("bpsctre4:" + TOKEN));
  return [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("").slice(0, 48);
}

// ---------- Who may give orders ----------

async function isChannelOwner(userId: number): Promise<boolean> {
  const cached = await kv.get<boolean>(["isOwner", userId]);
  if (cached.value !== null) return cached.value;
  let ok = false;
  try {
    const m = await tg("getChatMember", { chat_id: CHANNEL_ID, user_id: userId });
    ok = m.status === "creator";
  } catch { ok = false; }
  await kv.set(["isOwner", userId], ok, { expireIn: 10 * 60 * 1000 });
  return ok;
}

async function isGroupAdmin(msg: Any): Promise<boolean> {
  if (msg.sender_chat && (msg.sender_chat.id === GROUP_ID || msg.sender_chat.id === CHANNEL_ID)) return true;
  if (!msg.from) return false;
  const cached = await kv.get<boolean>(["isAdmin", msg.from.id]);
  if (cached.value !== null) return cached.value;
  let ok = false;
  try {
    const m = await tg("getChatMember", { chat_id: GROUP_ID, user_id: msg.from.id });
    ok = m.status === "creator" || m.status === "administrator";
  } catch { ok = false; }
  await kv.set(["isAdmin", msg.from.id], ok, { expireIn: 10 * 60 * 1000 });
  return ok;
}

// ---------- Delayed deletes (welcome and warning messages) ----------

async function deleteLater(chatId: number, messageId: number, afterMs: number) {
  await kv.set(["del", Date.now() + afterMs, chatId, messageId], true);
}

// ---------- Posting ----------

async function sendQuiz(q: Quiz) {
  return await tg("sendPoll", {
    chat_id: CHANNEL_ID,
    question: q.question,
    options: q.options.map((text) => ({ text })),
    type: "quiz",
    correct_option_id: q.correct,
    is_anonymous: true,
    ...(q.explanation ? { explanation: q.explanation } : {}),
  });
}

function channelMessageId(msg: Any, arg: string | undefined): number | null {
  const fromArg = parseMessageRef(arg);
  if (fromArg) return fromArg;
  const r = msg.reply_to_message;
  if (!r) return null;
  const origin = r.forward_origin;
  if (origin?.type === "channel" && origin.chat?.id === CHANNEL_ID) return origin.message_id;
  if (r.forward_from_chat?.id === CHANNEL_ID) return r.forward_from_message_id;
  return null;
}

function preview(m: Any): string {
  const t = (m.text ?? m.caption ?? "").replace(/\s+/g, " ").trim();
  const kind = m.photo ? "📷 " : m.video ? "🎬 " : m.document ? "📄 " : m.poll ? "📊 " : m.audio || m.voice ? "🎵 " : "";
  return (kind + (t.length > 50 ? t.slice(0, 50) + "…" : t)).trim() || kind.trim() || "(मीडिया)";
}

type Job = {
  at: number;
  kind: "copy" | "quiz";
  fromChat?: number;
  msgId?: number;
  text?: string;
  preview: string;
  ownerChat: number;
};

async function runJob(job: Job) {
  if (job.kind === "quiz") {
    for (const q of parseQuizzes(job.text!)) await sendQuiz(q);
  } else {
    await tg("copyMessage", { chat_id: CHANNEL_ID, from_chat_id: job.fromChat, message_id: job.msgId });
  }
}

// ---------- Help ----------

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
(कई क्विज़ एक साथ: हर क्विज़ के बीच एक खाली लाइन)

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

🛡️ ग्रुप (ग्रुप में किसी के मैसेज पर reply करके)
• /mute [घंटे]  • /unmute  • /ban  • /unban  • /del
• लिंक, दूसरे चैनल का प्रचार और स्पैम अपने-आप डिलीट; ${WARN_LIMIT} चेतावनी के बाद ${MUTE_HOURS_ON_LIMIT} घंटे म्यूट
• नए सदस्यों का स्वागत अपने-आप`;

// ---------- Private chat with the owner ----------

async function handlePrivate(msg: Any) {
  const chatId = msg.chat.id;
  const userId = msg.from?.id;
  if (!userId || !(await isChannelOwner(userId))) {
    await reply(chatId, `नमस्ते! 🙏 यह बॉट BPSC TRE 4.0 चैनल के एडमिन के लिए है।\nक्विज़, PYQs और अपडेट के लिए चैनल से जुड़ें: ${CHANNEL_LINK}`);
    return;
  }
  await kv.set(["ownerChat"], chatId);

  const text: string = msg.text ?? "";
  const entities: Entity[] = msg.entities ?? [];
  const cmdMatch = text.match(/^\/([a-z_]+)(?:@\w+)?/i);
  const cmd = cmdMatch ? cmdMatch[1].toLowerCase() : null;
  const firstLine = text.split("\n")[0];
  const arg = firstLine.replace(/^\/\S+\s*/, "").trim();

  try {
    if (!cmd) {
      // Any ordinary message: offer to post it.
      await reply(chatId, "इसे चैनल पर भेजूँ?", {
        reply_to_message_id: msg.message_id,
        reply_markup: {
          inline_keyboard: [[
            { text: "📢 चैनल पर भेजें", callback_data: `post:${msg.message_id}` },
            { text: "❌ नहीं", callback_data: "cancel" },
          ]],
        },
      });
      return;
    }

    switch (cmd) {
      case "start":
      case "help":
        await reply(chatId, HELP);
        return;

      case "post": {
        if (msg.reply_to_message && !arg) {
          const r = msg.reply_to_message;
          if ((r.text ?? "").startsWith("/quiz")) {
            for (const q of parseQuizzes(r.text)) await sendQuiz(q);
          } else {
            await tg("copyMessage", { chat_id: CHANNEL_ID, from_chat_id: chatId, message_id: r.message_id });
          }
          await reply(chatId, "✅ चैनल पर भेज दिया");
          return;
        }
        const body = textAfterCommand(text, entities);
        if (!body.text.trim()) { await reply(chatId, "लिखें: /post आपका टेक्स्ट\nया किसी मैसेज पर reply करके /post"); return; }
        await tg("sendMessage", { chat_id: CHANNEL_ID, text: body.text, entities: body.entities, disable_web_page_preview: true });
        await reply(chatId, "✅ चैनल पर भेज दिया");
        return;
      }

      case "quiz": {
        const quizzes = parseQuizzes(text);
        for (const q of quizzes) await sendQuiz(q);
        await reply(chatId, `✅ ${quizzes.length} क्विज़ चैनल पर भेज दिए`);
        return;
      }

      case "schedule": {
        const r = msg.reply_to_message;
        if (!r) { await reply(chatId, "जिस मैसेज या /quiz को शेड्यूल करना है, उस पर reply करके लिखें: /schedule 18:30"); return; }
        const at = parseWhenIST(arg, Date.now());
        if (!at) { await reply(chatId, "समय समझ नहीं आया। ऐसे लिखें: /schedule 18:30 या /schedule 21-12 7:00am"); return; }
        const isQuiz = (r.text ?? "").startsWith("/quiz");
        if (isQuiz) parseQuizzes(r.text); // check now, so mistakes show up today and not at posting time
        const job: Job = isQuiz
          ? { at, kind: "quiz", text: r.text, preview: "📊 " + preview({ text: r.text.replace(/^\/quiz\s*/, "") }), ownerChat: chatId }
          : { at, kind: "copy", fromChat: chatId, msgId: r.message_id, preview: preview(r), ownerChat: chatId };
        const n = ((await kv.get<number>(["jobSeq"])).value ?? 0) + 1;
        await kv.atomic().set(["jobSeq"], n).set(["job", n], job).commit();
        await reply(chatId, `🕒 शेड्यूल हो गया (#${n})\n${formatIST(at)} बजे चैनल पर जाएगा\n${job.preview}`);
        return;
      }

      case "queue": {
        const lines: string[] = [];
        const jobs: [number, Job][] = [];
        for await (const e of kv.list<Job>({ prefix: ["job"] })) jobs.push([e.key[1] as number, e.value]);
        jobs.sort((a, b) => a[1].at - b[1].at);
        for (const [n, j] of jobs) lines.push(`#${n} • ${formatIST(j.at)}\n   ${j.preview}`);
        await reply(chatId, lines.length ? "🕒 शेड्यूल्ड पोस्ट:\n\n" + lines.join("\n") : "कोई पोस्ट शेड्यूल नहीं है");
        return;
      }

      case "unschedule": {
        const n = Number(arg.replace("#", ""));
        const e = await kv.get<Job>(["job", n]);
        if (!n || !e.value) { await reply(chatId, "यह नंबर नहीं मिला। /queue से नंबर देखें"); return; }
        await kv.delete(["job", n]);
        await reply(chatId, `❌ #${n} रद्द कर दिया`);
        return;
      }

      case "pin": {
        const id = channelMessageId(msg, arg);
        if (!id) { await reply(chatId, "पोस्ट का लिंक दें: /pin t.me/bpsctrestet/25"); return; }
        await tg("pinChatMessage", { chat_id: CHANNEL_ID, message_id: id });
        await reply(chatId, "📌 पिन कर दिया");
        return;
      }

      case "unpin": {
        const id = channelMessageId(msg, arg);
        await tg("unpinChatMessage", id ? { chat_id: CHANNEL_ID, message_id: id } : { chat_id: CHANNEL_ID });
        await reply(chatId, "पिन हटा दिया");
        return;
      }

      case "delete": {
        const id = channelMessageId(msg, arg);
        if (!id) { await reply(chatId, "पोस्ट का लिंक दें: /delete t.me/bpsctrestet/25"); return; }
        await tg("deleteMessage", { chat_id: CHANNEL_ID, message_id: id });
        await reply(chatId, "🗑️ पोस्ट डिलीट कर दी");
        return;
      }

      case "edit": {
        const id = channelMessageId(msg, arg);
        const nl = text.indexOf("\n");
        if (!id || nl < 0) { await reply(chatId, "ऐसे लिखें:\n/edit t.me/bpsctrestet/25\nनया टेक्स्ट"); return; }
        const newText = text.slice(nl + 1);
        const newEntities = entities
          .filter((e) => e.offset > nl)
          .map((e) => ({ ...e, offset: e.offset - nl - 1 }));
        try {
          await tg("editMessageText", { chat_id: CHANNEL_ID, message_id: id, text: newText, entities: newEntities, disable_web_page_preview: true });
        } catch (err) {
          if (!/no text|there is no text/i.test((err as Error).message)) throw err;
          await tg("editMessageCaption", { chat_id: CHANNEL_ID, message_id: id, caption: newText, caption_entities: newEntities });
        }
        await reply(chatId, "✏️ पोस्ट बदल दी");
        return;
      }

      case "settitle": {
        if (!arg) { await reply(chatId, "लिखें: /settitle नया नाम"); return; }
        await tg("setChatTitle", { chat_id: CHANNEL_ID, title: arg.slice(0, 128) });
        await reply(chatId, "✅ चैनल का नाम बदल दिया");
        return;
      }

      case "setdesc": {
        const desc = textAfterCommand(text).text.trim();
        await tg("setChatDescription", { chat_id: CHANNEL_ID, description: desc.slice(0, 255) });
        await reply(chatId, desc ? "✅ विवरण बदल दिया" : "✅ विवरण हटा दिया");
        return;
      }

      case "setphoto": {
        const r = msg.reply_to_message;
        const photo = r?.photo?.[r.photo.length - 1];
        const doc = r?.document?.mime_type?.startsWith("image/") ? r.document : null;
        const fileId = photo?.file_id ?? doc?.file_id;
        if (!fileId) { await reply(chatId, "किसी फोटो पर reply करके /setphoto लिखें"); return; }
        const f = await tg("getFile", { file_id: fileId });
        const bytes = await (await fetch(`${API}/file/bot${TOKEN}/${f.file_path}`)).arrayBuffer();
        const form = new FormData();
        form.append("chat_id", String(CHANNEL_ID));
        form.append("photo", new Blob([bytes]), "photo.jpg");
        await tgForm("setChatPhoto", form);
        await reply(chatId, "✅ चैनल फोटो बदल दी");
        return;
      }

      case "invite": {
        const link = await tg("createChatInviteLink", { chat_id: CHANNEL_ID, ...(arg ? { name: arg.slice(0, 32) } : {}) });
        await reply(chatId, `🔗 नया इनवाइट लिंक${arg ? ` (${arg})` : ""}:\n${link.invite_link}`);
        return;
      }

      case "stats": {
        const [ch, gr] = await Promise.all([
          tg("getChatMemberCount", { chat_id: CHANNEL_ID }),
          tg("getChatMemberCount", { chat_id: GROUP_ID }).catch(() => "?"),
        ]);
        let queued = 0;
        for await (const _ of kv.list({ prefix: ["job"] })) queued++;
        await reply(chatId, `📊 चैनल सब्सक्राइबर: ${ch}\n👥 ग्रुप सदस्य: ${gr}\n🕒 शेड्यूल्ड पोस्ट: ${queued}`);
        return;
      }

      case "unban": {
        const uid = Number(arg);
        if (!uid) { await reply(chatId, "ग्रुप में उस व्यक्ति के मैसेज पर reply करके /unban लिखें, या यहाँ: /unban यूज़र-ID"); return; }
        await tg("unbanChatMember", { chat_id: GROUP_ID, user_id: uid, only_if_banned: true });
        await reply(chatId, "✅ बैन हटा दिया");
        return;
      }

      default:
        await reply(chatId, "यह कमांड नहीं पहचानी। /help देखें");
    }
  } catch (err) {
    await reply(chatId, `⚠️ नहीं हो पाया: ${(err as Error).message}`);
  }
}

// ---------- Buttons ----------

async function handleCallback(cb: Any) {
  const userId = cb.from.id;
  const chatId = cb.message?.chat?.id;
  if (!(await isChannelOwner(userId))) {
    await tg("answerCallbackQuery", { callback_query_id: cb.id, text: "सिर्फ़ एडमिन के लिए" });
    return;
  }
  try {
    if (cb.data === "cancel") {
      await tg("deleteMessage", { chat_id: chatId, message_id: cb.message.message_id });
      await tg("answerCallbackQuery", { callback_query_id: cb.id });
      return;
    }
    const m = String(cb.data).match(/^post:(\d+)$/);
    if (m) {
      await tg("copyMessage", { chat_id: CHANNEL_ID, from_chat_id: chatId, message_id: Number(m[1]) });
      await tg("editMessageText", { chat_id: chatId, message_id: cb.message.message_id, text: "✅ चैनल पर भेज दिया" });
      await tg("answerCallbackQuery", { callback_query_id: cb.id, text: "भेज दिया" });
    }
  } catch (err) {
    await tg("answerCallbackQuery", { callback_query_id: cb.id, text: "⚠️ " + (err as Error).message, show_alert: true });
  }
}

// ---------- Discussion group ----------

function displayName(u: Any): string {
  return [u.first_name, u.last_name].filter(Boolean).join(" ") || u.username || "साथी";
}

async function warn(msg: Any, reason: string) {
  const user = msg.from;
  const key = ["warn", user.id];
  const count = ((await kv.get<number>(key)).value ?? 0) + 1;
  if (count >= WARN_LIMIT) {
    await kv.delete(key);
    await tg("restrictChatMember", {
      chat_id: GROUP_ID,
      user_id: user.id,
      permissions: { can_send_messages: false },
      until_date: Math.floor(Date.now() / 1000) + MUTE_HOURS_ON_LIMIT * 3600,
    });
    const m = await reply(GROUP_ID, `🔇 ${displayName(user)} को ${MUTE_HOURS_ON_LIMIT} घंटे के लिए म्यूट किया गया (${WARN_LIMIT} चेतावनी पूरी)।`);
    await deleteLater(GROUP_ID, m.message_id, 5 * 60 * 1000);
  } else {
    await kv.set(key, count, { expireIn: 7 * 24 * 3600 * 1000 });
    const m = await reply(GROUP_ID, `⚠️ ${displayName(user)}, आपका मैसेज हटाया गया (${reason})। इस ग्रुप में लिंक/प्रचार मना है। चेतावनी ${count}/${WARN_LIMIT}`);
    await deleteLater(GROUP_ID, m.message_id, 60 * 1000);
  }
}

async function handleGroup(msg: Any) {
  if (msg.is_automatic_forward) return; // the channel's own posts arriving in the group

  // Join / leave notices
  if (msg.new_chat_members) {
    await tg("deleteMessage", { chat_id: GROUP_ID, message_id: msg.message_id }).catch(() => {});
    for (const u of msg.new_chat_members) {
      if (u.is_bot) continue;
      const w = await reply(GROUP_ID, `👋 ${displayName(u)}, BPSC TRE 4.0 चर्चा ग्रुप में स्वागत है!\nयहाँ विषय से जुड़े सवाल पूछें। लिंक और प्रचार मना है।\n📢 चैनल: ${CHANNEL_LINK}`);
      await deleteLater(GROUP_ID, w.message_id, 5 * 60 * 1000);
    }
    return;
  }
  if (msg.left_chat_member) {
    await tg("deleteMessage", { chat_id: GROUP_ID, message_id: msg.message_id }).catch(() => {});
    return;
  }

  const text: string = msg.text ?? msg.caption ?? "";
  const admin = await isGroupAdmin(msg);

  // Admin commands, given as a reply to someone's message
  const cmdMatch = text.match(/^\/(mute|unmute|ban|unban|del)(?:@\w+)?\b\s*(\S*)/i);
  if (cmdMatch && admin) {
    const cmd = cmdMatch[1].toLowerCase();
    const target = msg.reply_to_message;
    await tg("deleteMessage", { chat_id: GROUP_ID, message_id: msg.message_id }).catch(() => {});
    if (!target?.from || target.from.is_bot || target.sender_chat) return;
    const uid = target.from.id;
    try {
      if (cmd === "del") {
        await tg("deleteMessage", { chat_id: GROUP_ID, message_id: target.message_id });
      } else if (cmd === "mute") {
        const hours = Number(cmdMatch[2]) || 24;
        await tg("restrictChatMember", { chat_id: GROUP_ID, user_id: uid, permissions: { can_send_messages: false }, until_date: Math.floor(Date.now() / 1000) + hours * 3600 });
        const m = await reply(GROUP_ID, `🔇 ${displayName(target.from)} को ${hours} घंटे के लिए म्यूट किया गया।`);
        await deleteLater(GROUP_ID, m.message_id, 5 * 60 * 1000);
      } else if (cmd === "unmute") {
        await tg("restrictChatMember", {
          chat_id: GROUP_ID, user_id: uid, use_independent_chat_permissions: false,
          permissions: { can_send_messages: true, can_send_audios: true, can_send_documents: true, can_send_photos: true, can_send_videos: true, can_send_video_notes: true, can_send_voice_notes: true, can_send_polls: true, can_send_other_messages: true, can_add_web_page_previews: true, can_invite_users: true },
        });
        const m = await reply(GROUP_ID, `🔊 ${displayName(target.from)} अब मैसेज भेज सकते हैं।`);
        await deleteLater(GROUP_ID, m.message_id, 5 * 60 * 1000);
      } else if (cmd === "ban") {
        await tg("banChatMember", { chat_id: GROUP_ID, user_id: uid });
        await tg("deleteMessage", { chat_id: GROUP_ID, message_id: target.message_id }).catch(() => {});
        const m = await reply(GROUP_ID, `🚫 ${displayName(target.from)} को ग्रुप से बैन किया गया।`);
        await deleteLater(GROUP_ID, m.message_id, 5 * 60 * 1000);
      } else if (cmd === "unban") {
        await tg("unbanChatMember", { chat_id: GROUP_ID, user_id: uid, only_if_banned: true });
      }
    } catch (err) {
      const m = await reply(GROUP_ID, `⚠️ ${(err as Error).message}`);
      await deleteLater(GROUP_ID, m.message_id, 60 * 1000);
    }
    return;
  }

  if (admin || !msg.from || msg.from.is_bot) return;

  // Ordinary members: remove forwards from other chats, links and spam
  const fwd = msg.forward_origin;
  const forwardedFromElsewhere = fwd && !(fwd.type === "channel" && fwd.chat?.id === CHANNEL_ID);
  const reason = forwardedFromElsewhere && (fwd.type === "channel" || fwd.type === "chat")
    ? "दूसरे चैनल/ग्रुप से फॉरवर्ड"
    : spamReason(text, [...(msg.entities ?? []), ...(msg.caption_entities ?? [])], OWN_USERNAMES);
  if (reason) {
    await tg("deleteMessage", { chat_id: GROUP_ID, message_id: msg.message_id }).catch(() => {});
    await warn(msg, reason);
  }
}

// ---------- Scheduler (every minute) ----------

async function tick() {
  const now = Date.now();
  for await (const e of kv.list<Job>({ prefix: ["job"] })) {
    const job = e.value;
    if (job.at > now) continue;
    // Claim the job first so it can never be posted twice
    const claimed = await kv.atomic().check(e).delete(e.key).commit();
    if (!claimed.ok) continue;
    try {
      await runJob(job);
    } catch (err) {
      await reply(job.ownerChat, `⚠️ शेड्यूल्ड पोस्ट #${String(e.key[1])} नहीं जा पाई: ${(err as Error).message}\n${job.preview}`).catch(() => {});
    }
  }
  for await (const e of kv.list({ prefix: ["del"] })) {
    const [, at, chatId, messageId] = e.key as [string, number, number, number];
    if (at > now) break; // keys are sorted by time
    await tg("deleteMessage", { chat_id: chatId, message_id: messageId }).catch(() => {});
    await kv.delete(e.key);
  }
}

Deno.cron("channel-bot-tick", "* * * * *", tick);

// ---------- HTTP ----------

Deno.serve(async (req) => {
  const url = new URL(req.url);
  if (!TOKEN) return new Response("BOT_TOKEN is not set", { status: 500 });
  const secret = await hookSecret();

  if (url.pathname === "/setup") {
    // Points Telegram at this app. Safe to open any number of times.
    const hook = `${url.origin}/hook/${secret}`;
    const r = await tg("setWebhook", {
      url: hook,
      secret_token: secret,
      allowed_updates: ["message", "callback_query"],
      drop_pending_updates: true,
    });
    const me = await tg("getMe");
    return Response.json({ ok: r, bot: "@" + me.username, webhook: "set" });
  }

  if (url.pathname === `/hook/${secret}` && req.method === "POST") {
    if (req.headers.get("x-telegram-bot-api-secret-token") !== secret) return new Response("forbidden", { status: 403 });
    const update = await req.json();
    try {
      if (update.callback_query) await handleCallback(update.callback_query);
      const msg = update.message;
      if (msg?.chat?.type === "private") await handlePrivate(msg);
      else if (msg?.chat?.id === GROUP_ID) await handleGroup(msg);
    } catch (err) {
      console.error("update failed", err);
    }
    return new Response("ok");
  }

  return new Response("BPSC TRE 4.0 Admin bot is running ✅");
});
