// End-to-end check: runs main.ts against a fake Telegram server and sends it real-shaped updates.
// deno run -A e2e_test.ts   (starts `wrangler dev` locally against a fake Telegram server)
const CH = -1003935993266, GR = -1003904564608, OWNER = 111, STRANGER = 222, MEMBER = 333;
const calls: { method: string; body: any }[] = [];
let msgSeq = 1000;
let fbFail = false;

const mock = Deno.serve({ port: 8099, onListen() {} }, async (req) => {
  const url = new URL(req.url);
  if (url.pathname.startsWith("/file/")) return new Response(new Uint8Array([1, 2, 3]));
  if (url.pathname.startsWith("/graph/")) {
    const rest = url.pathname.slice(7);
    const ct0 = req.headers.get("content-type") ?? "";
    let b: any = {};
    if (ct0.includes("multipart")) { const f = await req.formData(); b = Object.fromEntries([...f.keys()].map((k) => [k, String(f.get(k)).slice(0, 300)])); }
    else b = Object.fromEntries(new URLSearchParams(await req.text()));
    calls.push({ method: "fb:" + rest, body: b });
    if (fbFail) return Response.json({ error: { message: "Invalid token" } });
    return Response.json(rest.endsWith("/photos") ? { id: "ph1", post_id: "123_ph1" } : { id: "123_" + (++msgSeq) });
  }
  const method = url.pathname.split("/").pop()!;
  let body: any = {};
  const ct = req.headers.get("content-type") ?? "";
  if (ct.includes("json")) body = await req.json();
  else if (ct.includes("form")) { const f = await req.formData(); body = Object.fromEntries([...f.keys()].map((k) => [k, String(f.get(k)).slice(0, 20)])); }
  calls.push({ method, body });
  const ok = (result: unknown) => Response.json({ ok: true, result });
  switch (method) {
    case "getChatMember": {
      const status = body.user_id === OWNER ? "creator" : body.chat_id === GR && body.user_id === 444 ? "administrator" : "member";
      return ok({ status });
    }
    case "getChatMemberCount": return ok(body.chat_id === CH ? 15 : 2);
    case "sendMessage": return ok({ message_id: ++msgSeq, chat: { id: body.chat_id }, text: body.text });
    case "sendPoll": return ok({ message_id: ++msgSeq, chat: { id: body.chat_id }, poll: { question: body.question, options: body.options, correct_option_id: body.correct_option_id, explanation: body.explanation } });
    case "copyMessage": return ok({ message_id: ++msgSeq });
    case "createChatInviteLink": return ok({ invite_link: "https://t.me/+fake" });
    case "getFile": return ok({ file_path: "photos/x.jpg" });
    case "getMe": return ok({ username: "bpsctre4_admin_bot" });
    case "getChatAdministrators": return ok([{ status: "creator", user: { id: OWNER } }]);
    case "forwardMessage": return ok({ message_id: ++msgSeq, chat: { id: body.chat_id }, photo: [{ file_id: "small" }, { file_id: "fwdbig" }], caption: "फोटो कैप्शन" });
    case "editMessageText": if (body.message_id === 77) return Response.json({ ok: false, description: "Bad Request: there is no text in the message to edit" }); return ok(true);
    default: return ok(true);
  }
});

const persist = await Deno.makeTempDir();
const proc = new Deno.Command("npx", {
  args: ["wrangler", "dev", "--local", "--test-scheduled", "--port", "8787", "--persist-to", persist,
    "--var", "TG_API:http://localhost:8099", "--var", "BOT_TOKEN:TEST:TOKEN",
    "--var", "FB_PAGE_TOKEN:FBTOKEN", "--var", "FB_PAGE_ID:123", "--var", "FB_API:http://localhost:8099/graph"],
  stdout: "piped", stderr: "piped", env: { WRANGLER_SEND_METRICS: "false" },
}).spawn();
for (let i = 0; i < 60; i++) { try { const r = await fetch("http://localhost:8787/"); await r.text(); if (r.ok) break; } catch { /* starting */ } await new Promise((r) => setTimeout(r, 1000)); }
async function sql(q: string) {
  const p = new Deno.Command("npx", { args: ["wrangler", "d1", "execute", "DB", "--local", "--persist-to", persist, "--command", q], stdout: "piped", stderr: "piped" });
  const o = await p.output(); if (!o.success) throw new Error(new TextDecoder().decode(o.stderr));
}
const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("bpsctre4:TEST:TOKEN"));
const secret = [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("").slice(0, 48);
let uid = 1;
async function send(update: any) {
  const r = await fetch(`http://localhost:8787/hook/${secret}`, { method: "POST", headers: { "x-telegram-bot-api-secret-token": secret }, body: JSON.stringify({ update_id: uid++, ...update }) });
  await r.text();
}
const pm = (from: number, text: string, extra: any = {}) => ({ message: { message_id: ++msgSeq, chat: { id: from, type: "private" }, from: { id: from, first_name: "U" }, text, ...extra } });
const gm = (from: any, text: string, extra: any = {}) => ({ message: { message_id: ++msgSeq, chat: { id: GR, type: "supergroup" }, from, text, ...extra } });
function take(): { method: string; body: any }[] { return calls.splice(0); }
const results: [string, boolean, string][] = [];
function check(name: string, cond: boolean, detail = "") { results.push([name, cond, detail]); }
const replies = (cs: any[]) => cs.filter((c) => c.method === "sendMessage").map((c) => c.body.text).join(" | ");

// setup page and wrong secret
let r = await fetch("http://localhost:8787/setup"); const setupJson = await r.json(); take();
check("/setup registers webhook", setupJson.webhook === "set");
r = await fetch(`http://localhost:8787/hook/${secret}`, { method: "POST", body: "{}" }); await r.text();
check("webhook rejects missing secret header", r.status === 403);

await send(pm(STRANGER, "/post hack")); let c = take();
check("stranger cannot post", !c.some((x) => x.body.chat_id === CH && x.method !== "getChatMember") && replies(c).includes("एडमिन के लिए"), replies(c));

await send(pm(OWNER, "/help")); c = take();
check("/help", replies(c).includes("BPSC TRE 4.0 एडमिन बॉट"));

await send(pm(OWNER, "/post नमस्ते दोस्तों", { entities: [{ type: "bot_command", offset: 0, length: 5 }, { type: "bold", offset: 6, length: 6 }] })); c = take();
const post = c.find((x) => x.method === "sendMessage" && x.body.chat_id === CH);
check("/post text", post?.body.text === "नमस्ते दोस्तों" && post.body.entities[0].offset === 0, JSON.stringify(post?.body));

await send(pm(OWNER, "/post", { reply_to_message: { message_id: 55, photo: [{ file_id: "p" }] } })); c = take();
check("/post as reply copies", c.some((x) => x.method === "copyMessage" && x.body.message_id === 55 && x.body.chat_id === CH));

await send(pm(OWNER, "आज का नोट्स PDF")); c = take();
const offer = c.find((x) => x.method === "sendMessage");
check("plain message offers buttons", !!offer?.body.reply_markup?.inline_keyboard);
const postData = offer?.body.reply_markup.inline_keyboard[0][0].callback_data;
await send({ callback_query: { id: "cb1", from: { id: OWNER }, data: postData, message: { message_id: 9, chat: { id: OWNER } } } }); c = take();
check("button posts to channel", c.some((x) => x.method === "copyMessage" && x.body.chat_id === CH));
await send({ callback_query: { id: "cb2", from: { id: STRANGER }, data: postData, message: { message_id: 9, chat: { id: STRANGER } } } }); c = take();
check("stranger button refused", !c.some((x) => x.method === "copyMessage"));

const quizText = "/quiz\nबिहार की राजधानी?\nA) गया\nB) पटना\nउत्तर: B\n\nRTE वर्ष?\nA) 2005\nB) 2009\nउत्तर: B\nव्याख्या: 2009 में पारित";
await send(pm(OWNER, quizText)); c = take();
const polls = c.filter((x) => x.method === "sendPoll");
check("/quiz sends 2 quizzes", polls.length === 2 && polls[0].body.type === "quiz" && polls[0].body.correct_option_id === 1 && polls[1].body.explanation === "2009 में पारित", JSON.stringify(polls.map((p) => p.body)));
await send(pm(OWNER, "/quiz\nप्रश्न?\nA) एक\nB) दो")); c = take();
check("/quiz error message", replies(c).includes("उत्तर"), replies(c));

await send(pm(OWNER, "/schedule 23:59", { reply_to_message: { message_id: 60, text: "कल का क्विज़" } })); c = take();
check("/schedule copy", replies(c).includes("#1"), replies(c));
await send(pm(OWNER, "/schedule 21-12 7am", { reply_to_message: { message_id: 61, text: quizText } })); c = take();
check("/schedule quiz", replies(c).includes("#2") && replies(c).includes("07:00"), replies(c));
await send(pm(OWNER, "/schedule kal", { reply_to_message: { message_id: 62, text: "x" } })); c = take();
check("/schedule bad time", replies(c).includes("समझ नहीं"));
await send(pm(OWNER, "/queue")); c = take();
check("/queue lists both", replies(c).includes("#1") && replies(c).includes("#2"), replies(c));
await send(pm(OWNER, "/unschedule 2")); c = take();
check("/unschedule", replies(c).includes("रद्द"));
await send(pm(OWNER, "/unschedule 99")); c = take();
check("/unschedule unknown", replies(c).includes("नहीं मिला"));

await send(pm(OWNER, "/pin https://t.me/bpsctrestet/25")); c = take();
check("/pin link", c.some((x) => x.method === "pinChatMessage" && x.body.message_id === 25));
await send(pm(OWNER, "/pin", { reply_to_message: { message_id: 70, forward_origin: { type: "channel", chat: { id: CH }, message_id: 31 } } })); c = take();
check("/pin forwarded", c.some((x) => x.method === "pinChatMessage" && x.body.message_id === 31));
await send(pm(OWNER, "/unpin")); c = take();
check("/unpin top", c.some((x) => x.method === "unpinChatMessage" && !x.body.message_id));
await send(pm(OWNER, "/delete t.me/bpsctrestet/26")); c = take();
check("/delete", c.some((x) => x.method === "deleteMessage" && x.body.chat_id === CH && x.body.message_id === 26));
await send(pm(OWNER, "/edit t.me/bpsctrestet/27\nनया टेक्स्ट")); c = take();
check("/edit text", c.some((x) => x.method === "editMessageText" && x.body.text === "नया टेक्स्ट"));
await send(pm(OWNER, "/edit 77\nनया कैप्शन")); c = take();
check("/edit falls back to caption", c.some((x) => x.method === "editMessageCaption" && x.body.caption === "नया कैप्शन"));
await send(pm(OWNER, "/settitle BPSC TRE 4.0")); c = take();
check("/settitle", c.some((x) => x.method === "setChatTitle" && x.body.title === "BPSC TRE 4.0"));
await send(pm(OWNER, "/setdesc पहली लाइन\nदूसरी लाइन")); c = take();
check("/setdesc multiline", c.some((x) => x.method === "setChatDescription" && x.body.description === "पहली लाइन\nदूसरी लाइन"));
await send(pm(OWNER, "/setphoto", { reply_to_message: { message_id: 80, photo: [{ file_id: "s" }, { file_id: "big" }] } })); c = take();
check("/setphoto uploads", c.some((x) => x.method === "getFile" && x.body.file_id === "big") && c.some((x) => x.method === "setChatPhoto"));
await send(pm(OWNER, "/invite YouTube")); c = take();
check("/invite", replies(c).includes("https://t.me/+fake"));
await send(pm(OWNER, "/stats")); c = take();
check("/stats", replies(c).includes("15") && replies(c).includes("1"), replies(c));
await send(pm(OWNER, "/unban 555")); c = take();
check("/unban by id", c.some((x) => x.method === "unbanChatMember" && x.body.user_id === 555));
await send(pm(OWNER, "/foo")); c = take();
check("unknown command", replies(c).includes("/help"));

// Group
await send(gm({ id: MEMBER, first_name: "Ravi" }, "", { new_chat_members: [{ id: MEMBER, first_name: "Ravi" }] })); c = take();
check("welcome new member + delete join notice", replies(c).includes("Ravi") && c.some((x) => x.method === "deleteMessage"));
await send(gm({ id: MEMBER, first_name: "Ravi" }, "TRE 4.0 का नोटिफिकेशन कब आएगा?")); c = take();
check("normal question untouched", c.filter((x) => x.method !== "getChatMember").length === 0, JSON.stringify(c));
await send(gm({ id: MEMBER, first_name: "Ravi" }, "join https://t.me/spam")); c = take();
check("link deleted + warn 1", c.some((x) => x.method === "deleteMessage") && replies(c).includes("1/3"), replies(c));
await send(gm({ id: MEMBER, first_name: "Ravi" }, "daily earning sureshot")); c = take();
check("spam warn 2", replies(c).includes("2/3"));
await send(gm({ id: MEMBER, first_name: "Ravi" }, "x", { forward_origin: { type: "channel", chat: { id: -100999 }, message_id: 1 } })); c = take();
check("foreign forward -> 3rd warning mutes", c.some((x) => x.method === "restrictChatMember") && replies(c).includes("म्यूट"), replies(c));
await send(gm({ id: MEMBER, first_name: "Ravi" }, "y", { forward_origin: { type: "channel", chat: { id: CH }, message_id: 5 } })); c = take();
check("forward from own channel allowed", !c.some((x) => x.method === "deleteMessage"));
await send(gm({ id: 0, first_name: "Channel" }, "post", { is_automatic_forward: true, sender_chat: { id: CH } })); c = take();
check("channel auto-forward ignored", c.length === 0);
await send(gm({ id: 444, first_name: "Admin" }, "https://youtube.com/xyz")); c = take();
check("admin links allowed", !c.some((x) => x.method === "deleteMessage"));
const target = { message_id: 500, from: { id: MEMBER, first_name: "Ravi" } };
await send(gm({ id: 1087968824, first_name: "Group" }, "/mute 2", { sender_chat: { id: GR }, reply_to_message: target })); c = take();
const mute = c.find((x) => x.method === "restrictChatMember");
check("anonymous owner /mute 2h", !!mute && mute.body.permissions.can_send_messages === false);
await send(gm({ id: 444, first_name: "Admin" }, "/unmute", { reply_to_message: target })); c = take();
check("/unmute", c.some((x) => x.method === "restrictChatMember" && x.body.permissions.can_send_messages === true));
await send(gm({ id: 444, first_name: "Admin" }, "/del", { reply_to_message: target })); c = take();
check("/del", c.some((x) => x.method === "deleteMessage" && x.body.message_id === 500));
await send(gm({ id: 444, first_name: "Admin" }, "/ban", { reply_to_message: target })); c = take();
check("/ban", c.some((x) => x.method === "banChatMember" && x.body.user_id === MEMBER));
await send(gm({ id: MEMBER, first_name: "Ravi" }, "/ban", { reply_to_message: { message_id: 1, from: { id: 444 } } })); c = take();
check("member cannot /ban", !c.some((x) => x.method === "banChatMember"));


// Claude's /agent entry point
const akBuf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode("agent:TEST:TOKEN"));
const agentKey = [...new Uint8Array(akBuf)].map((b) => b.toString(16).padStart(2, "0")).join("");
async function agent(actions: any[], keyOverride?: string) {
  const r = await fetch("http://localhost:8787/agent", { method: "POST", headers: { "x-agent-key": keyOverride ?? agentKey, "content-type": "application/json" }, body: JSON.stringify({ actions }) });
  return { status: r.status, body: r.status === 200 ? await r.json() : await r.text() };
}
let ag = await agent([{ action: "stats" }], "wrong"); take();
check("agent rejects wrong key", ag.status === 403);
ag = await agent([{ action: "post", text: "<b>नमस्ते</b>", parseMode: "HTML" }]); c = take();
check("agent post", ag.body.ok && c.some((x) => x.method === "sendMessage" && x.body.chat_id === CH && x.body.parse_mode === "HTML"), JSON.stringify(ag.body));
ag = await agent([{ action: "quiz", text: "2+2?\nA) 3\nB) 4\nउत्तर: B" }]); c = take();
check("agent quiz without /quiz prefix", ag.body.ok && c.some((x) => x.method === "sendPoll" && x.body.correct_option_id === 1), JSON.stringify(ag.body));
ag = await agent([{ action: "schedule", at: "31-12 07:00", text: "नया साल मुबारक" }, { action: "schedule", at: "31-12 08:00", quiz: "Q?\nA) a\nB) b\nउत्तर: A" }, { action: "schedule", at: "31-12 09:00", fromChat: OWNER, msgId: 88, preview: "📄 notes.pdf" }]); c = take();
check("agent schedules text, quiz, file", ag.body.ok && ag.body.results.length === 3, JSON.stringify(ag.body));
ag = await agent([{ action: "queue" }]); take();
check("agent queue", ag.body.results[0].result.length >= 3, JSON.stringify(ag.body));
const firstId = ag.body.results[0].result.find((j: any) => j.preview.includes("नया साल"))?.id;
ag = await agent([{ action: "unschedule", id: firstId }, { action: "setdesc", text: "BPSC TRE 4.0" }, { action: "pin", id: "t.me/bpsctrestet/9", silent: true }, { action: "settitle", chat: "group", text: "BPSC TRE 4.0 चर्चा" }]); c = take();
check("agent unschedule/setdesc/pin/group title", ag.body.ok && c.some((x) => x.method === "setChatTitle" && x.body.chat_id === GR) && c.some((x) => x.method === "pinChatMessage" && x.body.disable_notification === true), JSON.stringify(ag.body));
ag = await agent([{ action: "fly" }, { action: "schedule", at: "kal", text: "x" }]); take();
check("agent reports errors per action", ag.body.ok === false && ag.body.results.every((r: any) => !r.ok), JSON.stringify(ag.body));
ag = await agent([{ action: "notify", text: "test" }]); c = take();
check("agent notify goes to owner", c.some((x) => x.method === "getChatAdministrators") || c.some((x) => x.method === "sendMessage"), JSON.stringify(c.map((x) => x.method)));

// Facebook mirroring
const fbCalls = (cs: any[]) => cs.filter((x) => x.method.startsWith("fb:"));
await send(pm(OWNER, "/post फेसबुक टेस्ट")); c = take();
let f = fbCalls(c);
check("fb: /post mirrors with footer", f.length === 1 && f[0].method === "fb:123/feed" && f[0].body.message.includes("फेसबुक टेस्ट") && f[0].body.message.includes("t.me/bpsctrestet") && f[0].body.access_token === "FBTOKEN", JSON.stringify(f));
await send(pm(OWNER, "/quiz\n2+2?\nA) 3\nB) 4\nउत्तर: B\nव्याख्या: सरल जोड़")); c = take(); f = fbCalls(c);
check("fb: quiz -> question + options + hashtags only", f.length === 1 && f[0].body.message.includes("A) 3") && f[0].body.message.includes("B) 4") && f[0].body.message.includes("#BPSCTRE") && !f[0].body.message.includes("उत्तर") && !f[0].body.message.includes("सरल जोड़") && !f[0].body.message.includes("t.me/"), JSON.stringify(f));
await send(pm(OWNER, "/post", { reply_to_message: { message_id: 56, photo: [{ file_id: "p" }] } })); c = take(); f = fbCalls(c);
check("fb: copied photo -> photo upload", c.some((x) => x.method === "forwardMessage") && c.some((x) => x.method === "getFile" && x.body.file_id === "fwdbig") && f.some((x) => x.method === "fb:123/photos" && x.body.caption.includes("फोटो कैप्शन")), JSON.stringify(f));
await send({ channel_post: { message_id: 300, chat: { id: CH, type: "channel" }, document: { file_name: "notes.pdf" }, caption: "आज के नोट्स" } }); c = take(); f = fbCalls(c);
check("fb: manual channel PDF -> text + telegram link", f.length === 1 && f[0].body.message.includes("notes.pdf") && f[0].body.message.includes("t.me/bpsctrestet/300"), JSON.stringify(f));
await send({ channel_post: { message_id: 301, chat: { id: CH, type: "channel" }, pinned_message: { message_id: 1 } } }); c = take();
check("fb: service posts ignored", fbCalls(c).length === 0);
await send(pm(OWNER, "/fb off")); take();
await send(pm(OWNER, "/post बंद होने पर")); c = take();
check("fb: /fb off stops mirroring", fbCalls(c).length === 0);
await send(pm(OWNER, "/fbpost सिर्फ़ फेसबुक")); c = take(); f = fbCalls(c);
check("fb: /fbpost works even when auto is off", f.length === 1 && !c.some((x) => x.body.chat_id === CH && x.method === "sendMessage"), JSON.stringify(c.map((x) => x.method)));
await send(pm(OWNER, "/fb on")); take();
await send(pm(OWNER, "/fb")); c = take();
check("fb: status", replies(c).includes("चालू"), replies(c));
ag = await agent([{ action: "fb", text: "एजेंट से फेसबुक" }, { action: "fbauto", on: true }]); c = take();
check("fb: agent fb + fbauto", ag.body.ok && fbCalls(c).length === 1, JSON.stringify(ag.body));
fbFail = true;
await send(pm(OWNER, "/post गलत टोकन")); c = take(); fbFail = false;
check("fb: failure tells the owner, channel post still made", c.some((x) => x.method === "sendMessage" && x.body.chat_id === CH) && c.some((x) => x.method === "sendMessage" && x.body.chat_id === OWNER && String(x.body.text).includes("Facebook")), JSON.stringify(c.map((x) => [x.method, x.body.chat_id])));

// Scheduler: put due jobs straight into D1, then fire the cron handler
const now = Date.now();
const j = (o: any) => JSON.stringify(o).replace(/'/g, "''");
await sql(`INSERT INTO jobs (id, at, data) VALUES (50, ${now - 1000}, '${j({ kind: "copy", fromChat: OWNER, msgId: 60, preview: "x", ownerChat: OWNER })}'), (51, ${now - 1000}, '${j({ kind: "quiz", text: "/quiz\nQ?\nA) a\nB) b\nउत्तर: A", preview: "q", ownerChat: OWNER })}'), (52, ${now + 3600000}, '${j({ kind: "copy", fromChat: OWNER, msgId: 61, preview: "later", ownerChat: OWNER })}'); INSERT INTO dels (at, chat, msg) VALUES (${now - 1000}, ${GR}, 777);`);
take();
r = await fetch("http://localhost:8787/__scheduled?cron=*+*+*+*+*"); await r.text();
await new Promise((r) => setTimeout(r, 2500));
c = take();
check("tick posts due copy job", c.some((x) => x.method === "copyMessage" && x.body.message_id === 60));
check("tick posts due quiz job", c.some((x) => x.method === "sendPoll"));
check("tick runs delayed delete", c.some((x) => x.method === "deleteMessage" && x.body.message_id === 777));
check("tick does not post future job", !c.some((x) => x.body.message_id === 61));
take();
await send(pm(OWNER, "/queue")); c = take();
check("future job still queued, done ones gone", replies(c).includes("#52") && !replies(c).includes("#50"), replies(c));
proc.kill(); await mock.shutdown();
await new Deno.Command("pkill", { args: ["-f", "workerd"] }).output().catch(() => {});
const out = null as any;
if (out) console.log("--- bot log ---\n" + new TextDecoder().decode(out.stderr).slice(-2000) + new TextDecoder().decode(out.stdout).slice(-1000));
let fails = 0;
for (const [n, okv, d] of results) { console.log(`${okv ? "PASS" : "FAIL"}  ${n}${okv ? "" : "   " + d}`); if (!okv) fails++; }
console.log(`\n${results.length - fails}/${results.length} passed`);
Deno.exit(fails ? 1 : 0);
