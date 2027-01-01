import { Hono } from "hono";
import type { JWTVerifyGetKey } from "jose";
import { z } from "zod";
import { verifyFirebaseToken } from "./auth";
import type { Message, PushResult } from "./push";

export type Env = { DB: D1Database; FIREBASE_PROJECT_ID: string; FIREBASE_SERVICE_ACCOUNT?: string };
export type Deps = {
  keys: JWTVerifyGetKey;
  push: (env: Env) => { send(id: string, message: Message): Promise<PushResult> } | null;
  now: () => number;
};

const MAX_DEVICES = 5;
const PUSH_EVERY_MS = 10_000;
const MAX_BODY_BYTES = 4_096;
/** A Firebase installation ID: 22 characters of URL-safe base64. */
const Device = z.strictObject({ id: z.string().regex(/^[\w-]{22}$/) });

/** Everything outside the Worker is passed in, so tests need no network. */
export function createApp({ keys, push, now }: Deps) {
  const app = new Hono<{ Bindings: Env; Variables: { uid: string } }>();

  app.onError((error, c) => {
    console.error(error.name, error.message);
    return c.json({ error: "server" }, 500);
  });
  app.notFound((c) => c.json({ error: "not_found" }, 404));

  app.get("/health", (c) => c.json({ ok: true }));

  app.use("/v1/*", async (c, next) => {
    const token = /^Bearer (\S+)$/.exec(c.req.header("authorization") ?? "")?.[1];
    const uid = token ? await verifyFirebaseToken(token, c.env.FIREBASE_PROJECT_ID, keys, new Date(now())) : null;
    if (!uid) return c.json({ error: "unauthorized" }, 401);
    c.set("uid", uid);
    c.header("cache-control", "private, no-store");
    return next();
  });

  app.get("/v1/me", (c) => c.json({ uid: c.get("uid") }));

  /** Removes everything the server knows about the caller. Every new table with a uid belongs here. */
  app.delete("/v1/me", async (c) => {
    const uid = c.get("uid");
    await c.env.DB.batch(["device", "push_limit"].map((table) => c.env.DB.prepare(`DELETE FROM ${table} WHERE uid = ?`).bind(uid)));
    return c.body(null, 204);
  });

  app.put("/v1/device", async (c) => {
    const text = await c.req.text();
    const body = text.length <= MAX_BODY_BYTES ? Device.safeParse(parseJson(text)) : null;
    if (!body?.success) return c.json({ error: "invalid" }, 400);
    const uid = c.get("uid");
    await c.env.DB.batch([
      // A phone that changes hands moves to the new account, so the old one stops reaching it.
      c.env.DB.prepare(
        "INSERT INTO device (id, uid, updated_at) VALUES (?1, ?2, ?3) ON CONFLICT (id) DO UPDATE SET uid = ?2, updated_at = ?3",
      ).bind(body.data.id, uid, now()),
      c.env.DB.prepare(
        "DELETE FROM device WHERE uid = ?1 AND id NOT IN (SELECT id FROM device WHERE uid = ?1 ORDER BY updated_at DESC LIMIT ?2)",
      ).bind(uid, MAX_DEVICES),
    ]);
    return c.body(null, 204);
  });

  /** Sends only to the caller's own devices. */
  app.post("/v1/push/test", async (c) => {
    const sender = push(c.env);
    if (!sender) return c.json({ error: "push_not_configured" }, 503);
    const uid = c.get("uid");
    const allowed = await c.env.DB.prepare(
      "INSERT INTO push_limit (uid, sent_at) VALUES (?1, ?2) ON CONFLICT (uid) DO UPDATE SET sent_at = ?2 WHERE sent_at <= ?3",
    )
      .bind(uid, now(), now() - PUSH_EVERY_MS)
      .run();
    if (allowed.meta.changes === 0) return c.json({ error: "slow_down" }, 429, { "retry-after": String(PUSH_EVERY_MS / 1000) });

    const { results } = await c.env.DB.prepare("SELECT id FROM device WHERE uid = ?").bind(uid).all<{ id: string }>();
    const sent = await Promise.all(
      results.map(async ({ id }) => ({ id, result: await sender.send(id, { title: "Arnav Fit", body: "Push works on this phone." }) })),
    );
    const gone = sent.filter(({ result }) => result === "gone");
    if (gone.length > 0) await c.env.DB.batch(gone.map(({ id }) => c.env.DB.prepare("DELETE FROM device WHERE id = ?").bind(id)));
    return c.json({ sent: sent.filter(({ result }) => result === "sent").length, removed: gone.length });
  });

  return app;
}

function parseJson(text: string): unknown {
  try {
    return JSON.parse(text);
  } catch {
    return undefined;
  }
}
