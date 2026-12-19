// Sends Claude's command files (commands/*.json) to the bot's private /agent entry point.
// Runs in GitHub Actions. Needs the BOT_TOKEN repository secret.
import { readFileSync, writeFileSync, appendFileSync, mkdirSync } from "node:fs";
import { createHash } from "node:crypto";
import { basename, extname } from "node:path";

const TOKEN = process.env.BOT_TOKEN;
const WORKER = process.env.WORKER_URL;
const CHANNEL = process.env.CHANNEL_ID ?? "-1003935993266";
if (!TOKEN) { console.error("BOT_TOKEN secret is missing (GitHub → Settings → Secrets and variables → Actions)"); process.exit(1); }

const tg = async (method, body) => {
  const r = await fetch(`https://api.telegram.org/bot${TOKEN}/${method}`, body instanceof FormData
    ? { method: "POST", body }
    : { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body) });
  const j = await r.json();
  if (!j.ok) throw new Error(`${method}: ${j.description}`);
  return j.result;
};

let ownerId;
async function owner() {
  if (ownerId) return ownerId;
  const admins = await tg("getChatAdministrators", { chat_id: CHANNEL });
  ownerId = admins.find((a) => a.status === "creator").user.id;
  return ownerId;
}

// Upload a repo file to the owner's private chat with the bot, so the Worker can copy it later.
async function upload(path, caption) {
  const ext = extname(path).toLowerCase();
  const [method, field] = [".jpg", ".jpeg", ".png", ".webp"].includes(ext) ? ["sendPhoto", "photo"]
    : [".mp4", ".mov"].includes(ext) ? ["sendVideo", "video"] : ["sendDocument", "document"];
  const form = new FormData();
  form.append("chat_id", String(await owner()));
  form.append("disable_notification", "true");
  if (caption) form.append("caption", caption);
  form.append(field, new Blob([readFileSync(path)]), basename(path));
  const m = await tg(method, form);
  const photoId = m.photo?.[m.photo.length - 1]?.file_id;
  return { fromChat: m.chat.id, msgId: m.message_id, fileId: photoId ?? m.document?.file_id };
}

const key = createHash("sha256").update("agent:" + TOKEN).digest("hex");
let failed = false;
mkdirSync("commands/results", { recursive: true });

for (const file of process.argv.slice(2)) {
  const doc = JSON.parse(readFileSync(file, "utf8"));
  const actions = [];
  for (const a of doc.actions ?? doc) {
    if (a.file) {
      const up = await upload(a.file, a.caption);
      const { file: _f, caption: _c, ...rest } = a;
      actions.push({ ...rest, ...up, preview: a.preview ?? `📄 ${basename(a.file)}` });
    } else actions.push(a);
  }
  const r = await fetch(`${WORKER}/agent`, { method: "POST", headers: { "content-type": "application/json", "x-agent-key": key }, body: JSON.stringify({ actions }) });
  const out = r.ok ? await r.json() : { ok: false, error: `HTTP ${r.status}: ${await r.text()}` };
  console.log(basename(file), JSON.stringify(out, null, 2));
  writeFileSync(`commands/results/${basename(file)}`, JSON.stringify({ file, at: new Date().toISOString(), ...out }, null, 2) + "\n");
  if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `### ${basename(file)}\n\`\`\`json\n${JSON.stringify(out, null, 2)}\n\`\`\`\n`);
  if (!out.ok) failed = true;
}
process.exit(failed ? 1 : 0);
