// Pure helpers for the BPSC TRE 4.0 admin bot (no network, easy to test).

export type Entity = { type: string; offset: number; length: number; [k: string]: unknown };

export type Quiz = {
  question: string;
  options: string[];
  correct: number; // index into options
  explanation?: string;
};

const IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000;

/** Text after the command word, with formatting entities shifted to match. */
export function textAfterCommand(text: string, entities: Entity[] = []): { text: string; entities: Entity[] } {
  const m = text.match(/^\/\S+[ \t]*\n?/);
  const cut = m ? m[0].length : 0;
  const rest = text.slice(cut);
  const shifted = entities
    .filter((e) => e.offset >= cut && e.type !== "bot_command")
    .map((e) => ({ ...e, offset: e.offset - cut }));
  return { text: rest, entities: shifted };
}

/** Message id from a channel post link (t.me/bpsctrestet/123, t.me/c/3935993266/123) or a bare number. */
export function parseMessageRef(s: string | undefined): number | null {
  if (!s) return null;
  const t = s.trim();
  const link = t.match(/t\.me\/(?:c\/\d+|[A-Za-z0-9_]+)\/(\d+)/);
  if (link) return Number(link[1]);
  if (/^\d+$/.test(t)) return Number(t);
  return null;
}

const OPTION_RE = /^\(?([A-Ja-j]|[1-9]|[क-ञ])[\).:\-]\s*(.+)$/;
const ANSWER_RE = /^(?:उत्तर|सही उत्तर|answer|ans|correct)\s*[:：\-–]\s*(.+)$/i;
const EXPL_RE = /^(?:व्याख्या|explanation|exp|hint)\s*[:：\-–]\s*(.+)$/i;
const HINDI_LETTERS = ["क", "ख", "ग", "घ", "ङ", "च", "छ", "ज", "झ", "ञ"];

function letterIndex(label: string): number {
  if (/^[A-Ja-j]$/.test(label)) return label.toUpperCase().charCodeAt(0) - 65;
  if (/^[1-9]$/.test(label)) return Number(label) - 1;
  const h = HINDI_LETTERS.indexOf(label);
  return h;
}

/** Parse one quiz block. Throws an Error with a Hindi message if something is wrong. */
export function parseQuizBlock(block: string): Quiz {
  const lines = block.split("\n").map((l) => l.trim()).filter(Boolean);
  const q: string[] = [];
  const options: string[] = [];
  const labels: string[] = [];
  let answerRaw: string | null = null;
  let explanation: string | undefined;
  for (const line of lines) {
    const a = line.match(ANSWER_RE);
    if (a) { answerRaw = a[1].trim(); continue; }
    const e = line.match(EXPL_RE);
    if (e) { explanation = e[1].trim(); continue; }
    const o = line.match(OPTION_RE);
    if (o && (options.length > 0 || q.length > 0)) {
      labels.push(o[1]);
      options.push(o[2].trim());
      continue;
    }
    if (options.length === 0) q.push(line.replace(/^(?:Q\.?\s*\d*[\).:]?|प्रश्न\s*\d*[\).:]?)\s*/i, ""));
    else if (explanation !== undefined) explanation += " " + line;
  }
  const question = q.join("\n").trim();
  if (!question) throw new Error("प्रश्न नहीं मिला");
  if (options.length < 2) throw new Error("कम से कम 2 विकल्प चाहिए (A) B) C) D) …)");
  if (options.length > 10) throw new Error("ज़्यादा से ज़्यादा 10 विकल्प हो सकते हैं");
  if (!answerRaw) throw new Error("उत्तर की लाइन नहीं मिली (जैसे: उत्तर: B)");
  let correct = -1;
  const ans = answerRaw.replace(/[()\.\s]/g, "");
  if (ans.length <= 2) {
    const idx = labels.findIndex((l) => l.toUpperCase() === ans.toUpperCase());
    correct = idx >= 0 ? idx : letterIndex(ans);
  }
  if (correct < 0 || correct >= options.length) {
    correct = options.findIndex((o) => o.toLowerCase() === answerRaw!.toLowerCase());
  }
  if (correct < 0 || correct >= options.length) throw new Error(`उत्तर "${answerRaw}" किसी विकल्प से नहीं मिला`);
  if (question.length > 300) throw new Error("प्रश्न 300 अक्षरों से लंबा है (Telegram की सीमा)");
  options.forEach((o, i) => {
    if (o.length > 100) throw new Error(`विकल्प ${i + 1} 100 अक्षरों से लंबा है (Telegram की सीमा)`);
  });
  if (explanation && explanation.length > 200) explanation = explanation.slice(0, 197) + "…";
  return { question, options, correct, explanation };
}

/** Parse /quiz text: one or more blocks separated by blank lines. */
export function parseQuizzes(text: string): Quiz[] {
  const body = text.replace(/^\/quiz\S*\s*/i, "");
  const blocks = body.split(/\n\s*\n/).map((b) => b.trim()).filter(Boolean);
  if (blocks.length === 0) throw new Error("क्विज़ का टेक्स्ट नहीं मिला");
  return blocks.map((b, i) => {
    try { return parseQuizBlock(b); } catch (e) {
      throw new Error(blocks.length > 1 ? `क्विज़ ${i + 1}: ${(e as Error).message}` : (e as Error).message);
    }
  });
}

/**
 * Parse a time in IST: "18:30", "6:30pm", "21-12 18:30", "21-12-2026 18:30", "21/12 6pm".
 * Returns UTC ms. A bare time that has passed today means tomorrow.
 */
export function parseWhenIST(input: string, nowMs: number): number | null {
  const s = input.trim().toLowerCase();
  const m = s.match(/^(?:(\d{1,2})[-\/.](\d{1,2})(?:[-\/.](\d{2,4}))?\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm)?$/);
  if (!m) return null;
  let hour = Number(m[4]);
  const minute = m[5] ? Number(m[5]) : 0;
  if (m[6] === "pm" && hour < 12) hour += 12;
  if (m[6] === "am" && hour === 12) hour = 0;
  if (hour > 23 || minute > 59) return null;
  if (!m[5] && !m[6] && !m[1]) return null; // a bare number like "18" is too vague
  const nowIst = new Date(nowMs + IST_OFFSET_MS);
  let year = nowIst.getUTCFullYear();
  let month = nowIst.getUTCMonth();
  let day = nowIst.getUTCDate();
  if (m[1]) {
    day = Number(m[1]);
    month = Number(m[2]) - 1;
    if (m[3]) year = m[3].length === 2 ? 2000 + Number(m[3]) : Number(m[3]);
    if (month < 0 || month > 11 || day < 1 || day > 31) return null;
  }
  let at = Date.UTC(year, month, day, hour, minute) - IST_OFFSET_MS;
  if (!m[1] && at <= nowMs) at += 24 * 60 * 60 * 1000;
  if (m[1] && !m[3] && at <= nowMs) at = Date.UTC(year + 1, month, day, hour, minute) - IST_OFFSET_MS;
  return at;
}

export function formatIST(ms: number): string {
  const d = new Date(ms + IST_OFFSET_MS);
  const p = (n: number) => String(n).padStart(2, "0");
  return `${p(d.getUTCDate())}-${p(d.getUTCMonth() + 1)}-${d.getUTCFullYear()} ${p(d.getUTCHours())}:${p(d.getUTCMinutes())}`;
}

const SPAM_WORDS = [
  "sureshot", "sure shot", "betting", "bet ", "casino", "earn daily", "daily earning", "investment plan",
  "double money", "crypto signal", "trading signal", "dm me", "dm for", "paid group", "vip group",
  "subscribe my", "join my channel", "join fast", "घर बैठे कमाई", "पैसे कमाएँ", "पैसे कमाए",
];

/** Why a group message from an ordinary member should be removed, or null if it is fine. */
export function spamReason(
  text: string,
  entities: Entity[],
  ownUsernames: string[],
): string | null {
  const lower = text.toLowerCase();
  const own = ownUsernames.map((u) => u.toLowerCase());
  for (const e of entities) {
    if (e.type === "url" || e.type === "text_link") {
      const url = e.type === "text_link" ? String(e.url ?? "") : text.slice(e.offset, e.offset + e.length);
      if (!own.some((u) => url.toLowerCase().includes(`t.me/${u}`))) return "लिंक";
    }
    if (e.type === "mention") {
      const name = text.slice(e.offset + 1, e.offset + e.length).toLowerCase();
      if (!own.includes(name)) return "दूसरे चैनल/यूज़र का प्रचार";
    }
  }
  if (/(https?:\/\/|www\.|t\.me\/|telegram\.me\/|wa\.me\/|chat\.whatsapp)/i.test(text)) {
    const links = lower.match(/t\.me\/[a-z0-9_+]+/g) ?? [];
    const allOwn = links.length > 0 && links.every((l) => own.includes(l.slice(5))) && !/(https?:\/\/(?!t\.me)|www\.|wa\.me|whatsapp)/i.test(text);
    if (!allOwn) return "लिंक";
  }
  if (SPAM_WORDS.some((w) => lower.includes(w))) return "प्रचार/स्पैम";
  return null;
}
