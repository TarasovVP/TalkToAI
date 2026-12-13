const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
const { Readable } = require("node:stream");

admin.initializeApp();

const OPENAI_API_KEY = defineSecret("OPENAI_API_KEY");
const ANTHROPIC_API_KEY = defineSecret("ANTHROPIC_API_KEY");

const WINDOW_MS = 60_000;
const MAX_REQUESTS_PER_WINDOW = 20;
const MAX_BODY_BYTES = 2_000_000;
const hits = new Map();

const upstreams = {
  openai: {
    base: "https://api.openai.com",
    paths: new Set(["/v1/chat/completions"]),
    headers: () => ({ Authorization: `Bearer ${OPENAI_API_KEY.value()}` }),
  },
  anthropic: {
    base: "https://api.anthropic.com",
    paths: new Set(["/v1/messages"]),
    headers: (req) => ({
      "x-api-key": ANTHROPIC_API_KEY.value(),
      "anthropic-version": req.get("anthropic-version") || "2023-06-01",
    }),
  },
};

function allowed(uid) {
  const now = Date.now();
  const recent = (hits.get(uid) || []).filter((t) => now - t < WINDOW_MS);
  if (recent.length >= MAX_REQUESTS_PER_WINDOW) {
    hits.set(uid, recent);
    return false;
  }
  recent.push(now);
  hits.set(uid, recent);
  return true;
}

exports.aiProxy = onRequest(
  { secrets: [OPENAI_API_KEY, ANTHROPIC_API_KEY], cors: true, timeoutSeconds: 300 },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: { message: "Method not allowed" } });
      return;
    }
    const header = req.get("authorization") || "";
    const idToken = header.startsWith("Bearer ") ? header.slice(7) : "";
    let uid;
    try {
      uid = (await admin.auth().verifyIdToken(idToken)).uid;
    } catch (e) {
      res.status(401).json({ error: { message: "Unauthorized" } });
      return;
    }
    if (!allowed(uid)) {
      res.status(429).json({ error: { message: "Too many requests" } });
      return;
    }
    const [, provider, ...rest] = req.path.split("/");
    const upstream = upstreams[provider];
    const path = `/${rest.join("/")}`;
    if (!upstream || !upstream.paths.has(path)) {
      res.status(404).json({ error: { message: "Not found" } });
      return;
    }
    const body = JSON.stringify(req.body);
    if (Buffer.byteLength(body) > MAX_BODY_BYTES) {
      res.status(413).json({ error: { message: "Request too large" } });
      return;
    }
    const response = await fetch(upstream.base + path, {
      method: "POST",
      headers: { "content-type": "application/json", ...upstream.headers(req) },
      body,
    });
    res.status(response.status);
    res.set("content-type", response.headers.get("content-type") || "application/json");
    if (!response.body) {
      res.end();
      return;
    }
    Readable.fromWeb(response.body).pipe(res);
  }
);
