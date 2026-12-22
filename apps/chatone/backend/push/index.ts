// ChatOne push: called by a database trigger for every new message (backend/002_push.sql).
// Sends a data-only FCM message {message_id, chat_id} to every other member's phone. No message text is ever
// sent: the phone fetches the encrypted message and decrypts it itself.
// Secret needed (set by Sushant in the dashboard): FCM_SERVICE_ACCOUNT = the Firebase service-account JSON.
// Deployed with "Verify JWT" off; it only acts on messages created in the last 2 minutes, so a stray call can
// at most repeat a recent notification.
import { createClient } from "jsr:@supabase/supabase-js@2";

// new projects get SUPABASE_SECRET_KEYS (a JSON dictionary); older ones SUPABASE_SERVICE_ROLE_KEY
function serverKey(): string {
  const dict = Deno.env.get("SUPABASE_SECRET_KEYS");
  if (dict) {
    try {
      const keys = JSON.parse(dict);
      const k = keys.default ?? Object.values(keys)[0];
      if (typeof k === "string") return k;
    } catch (_e) { /* fall through */ }
  }
  return Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
}
const db = createClient(Deno.env.get("SUPABASE_URL")!, serverKey());
let cached: { token: string; exp: number } | null = null;

function b64url(data: ArrayBuffer | string): string {
  const bytes = typeof data === "string" ? new TextEncoder().encode(data) : new Uint8Array(data);
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function googleToken(sa: { client_email: string; private_key: string }): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  if (cached && cached.exp > now + 60) return cached.token;
  const header = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = b64url(JSON.stringify({
    iss: sa.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token", iat: now, exp: now + 3600,
  }));
  const pem = sa.private_key.replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(`${header}.${claim}`));
  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: `${header}.${claim}.${b64url(sig)}` }),
  });
  const json = await res.json();
  cached = { token: json.access_token, exp: now + (json.expires_in ?? 3600) };
  return cached.token;
}

Deno.serve(async (req) => {
  try {
    const { message_id } = await req.json();
    if (typeof message_id !== "string") return new Response("bad request", { status: 400 });
    const { data: msg } = await db.from("messages").select("id, chat_id, sender_id, created_at, scheduled_at").eq("id", message_id).maybeSingle();
    if (!msg) return new Response("no message", { status: 404 });
    const at = new Date(msg.scheduled_at ?? msg.created_at).getTime();
    if (Date.now() - at > 120_000) return new Response("too old", { status: 200 });

    const { data: members } = await db.from("chat_members").select("user_id").eq("chat_id", msg.chat_id).neq("user_id", msg.sender_id);
    const ids = (members ?? []).map((m) => m.user_id);
    if (ids.length === 0) return new Response("nobody", { status: 200 });
    const { data: profiles } = await db.from("profiles").select("id, fcm_token").in("id", ids).not("fcm_token", "is", null);

    const sa = JSON.parse(Deno.env.get("FCM_SERVICE_ACCOUNT") ?? "{}");
    if (!sa.client_email) return new Response("FCM_SERVICE_ACCOUNT not set", { status: 500 });
    const token = await googleToken(sa);
    const url = `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`;
    let sent = 0;
    await Promise.all((profiles ?? []).map(async (p) => {
      const r = await fetch(url, {
        method: "POST",
        headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
        body: JSON.stringify({
          message: {
            token: p.fcm_token,
            data: { message_id: msg.id, chat_id: msg.chat_id },
            android: { priority: "HIGH", ttl: "86400s" },
          },
        }),
      });
      if (r.ok) sent++;
      else if (r.status === 404 || r.status === 400) {
        // token no longer valid (app removed or signed out): forget it
        await db.from("profiles").update({ fcm_token: null }).eq("id", p.id);
      }
    }));
    return new Response(JSON.stringify({ sent }), { headers: { "Content-Type": "application/json" } });
  } catch (_e) {
    return new Response("error", { status: 500 });
  }
});
