import { applyD1Migrations, env, type D1Migration } from "cloudflare:test";
import { exportPKCS8, generateKeyPair, SignJWT, type JWTPayload } from "jose";
import { beforeAll, beforeEach, describe, expect, it } from "vitest";
import { createApp, type Env } from "../src/app";
import { Push, type PushResult } from "../src/push";

const bindings = env as unknown as Env & { MIGRATIONS: D1Migration[] };
const NOW = Date.UTC(2027, 0, 1, 12);
const SECONDS = NOW / 1000;
const DEVICE = "cAnna_installation-id1";
const BEN = "cBen_installation-id01";

let google: CryptoKeyPair;
let stranger: CryptoKeyPair;
let time = NOW;
let sent: string[] = [];
let answer: (id: string) => PushResult = () => "sent";

const app = createApp({
  keys: async () => google.publicKey,
  push: () => ({ send: async (id) => (sent.push(id), answer(id)) }),
  now: () => time,
});

beforeAll(async () => {
  google = (await generateKeyPair("RS256", { extractable: true })) as CryptoKeyPair;
  stranger = (await generateKeyPair("RS256")) as CryptoKeyPair;
  await applyD1Migrations(bindings.DB, bindings.MIGRATIONS);
});
beforeEach(async () => {
  time = NOW;
  sent = [];
  answer = () => "sent";
  await bindings.DB.batch([bindings.DB.prepare("DELETE FROM device"), bindings.DB.prepare("DELETE FROM push_limit")]);
});

function token(uid = "anna", change: JWTPayload = {}, key = google.privateKey) {
  return new SignJWT({
    iss: "https://securetoken.google.com/fit-test", aud: "fit-test", sub: uid,
    iat: SECONDS - 60, auth_time: SECONDS - 60, exp: SECONDS + 3000, ...change,
  }).setProtectedHeader({ alg: "RS256", kid: "1" }).sign(key);
}
async function call(method: string, path: string, auth?: string, body?: unknown) {
  return app.request(path, {
    method,
    headers: auth ? { authorization: `Bearer ${auth}` } : {},
    ...(body === undefined ? {} : { body: typeof body === "string" ? body : JSON.stringify(body) }),
  }, bindings);
}

describe("sign in", () => {
  it("accepts a correct token", async () => {
    const response = await call("GET", "/v1/me", await token());
    expect(await response.json()).toEqual({ uid: "anna" });
  });

  it.each<[string, JWTPayload]>([
    ["another project", { aud: "other" }],
    ["another issuer", { iss: "https://securetoken.google.com/other" }],
    ["an expired token", { exp: SECONDS - 1 }],
    ["a token from the future", { iat: SECONDS + 600 }],
    ["a sign-in from the future", { auth_time: SECONDS + 600 }],
    ["an empty user", { sub: "" }],
  ])("rejects %s", async (_, change) => {
    expect((await call("GET", "/v1/me", await token("anna", change))).status).toBe(401);
  });

  it("rejects a token signed by anyone else", async () => {
    expect((await call("GET", "/v1/me", await token("anna", {}, stranger.privateKey))).status).toBe(401);
  });

  it("rejects an unsigned token", async () => {
    const part = (value: unknown) => btoa(JSON.stringify(value)).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
    const payload = { iss: "https://securetoken.google.com/fit-test", aud: "fit-test", sub: "anna", iat: SECONDS, auth_time: SECONDS, exp: SECONDS + 60 };
    expect((await call("GET", "/v1/me", `${part({ alg: "none" })}.${part(payload)}.`)).status).toBe(401);
  });

  it("needs a token on every private route", async () => {
    for (const [method, path] of [["GET", "/v1/me"], ["DELETE", "/v1/me"], ["PUT", "/v1/device"], ["POST", "/v1/push/test"], ["GET", "/v1/unknown"]] as const) {
      expect((await call(method, path)).status).toBe(401);
    }
    expect((await call("GET", "/health")).status).toBe(200);
  });
});

describe("push", () => {
  it("reaches only the caller's own devices", async () => {
    await call("PUT", "/v1/device", await token("anna"), { id: DEVICE });
    await call("PUT", "/v1/device", await token("ben"), { id: BEN });
    expect(await (await call("POST", "/v1/push/test", await token("anna"))).json()).toEqual({ sent: 1, removed: 0 });
    expect(sent).toEqual([DEVICE]);
  });

  it("follows a phone to its new account", async () => {
    await call("PUT", "/v1/device", await token("anna"), { id: DEVICE });
    await call("PUT", "/v1/device", await token("ben"), { id: DEVICE });
    expect(await (await call("POST", "/v1/push/test", await token("anna"))).json()).toEqual({ sent: 0, removed: 0 });
  });

  it("keeps the newest five devices", async () => {
    for (let i = 0; i < 7; i++) {
      time += 1;
      await call("PUT", "/v1/device", await token(), { id: DEVICE.slice(0, -1) + i });
    }
    await call("POST", "/v1/push/test", await token());
    expect(sent.map((t) => t.at(-1)).sort()).toEqual(["2", "3", "4", "5", "6"]);
  });

  it("forgets a device that no longer exists", async () => {
    await call("PUT", "/v1/device", await token(), { id: DEVICE });
    answer = () => "gone";
    expect(await (await call("POST", "/v1/push/test", await token())).json()).toEqual({ sent: 0, removed: 1 });
    expect(await bindings.DB.prepare("SELECT COUNT(*) AS n FROM device").first("n")).toBe(0);
  });

  it("deletes everything about the caller and nobody else", async () => {
    await call("PUT", "/v1/device", await token("anna"), { id: DEVICE });
    await call("PUT", "/v1/device", await token("ben"), { id: BEN });
    await call("POST", "/v1/push/test", await token("anna"));
    expect((await call("DELETE", "/v1/me", await token("anna"))).status).toBe(204);
    expect((await bindings.DB.prepare("SELECT uid FROM device UNION ALL SELECT uid FROM push_limit").all()).results).toEqual([{ uid: "ben" }]);
  });

  it("limits how often a person can send", async () => {
    await call("PUT", "/v1/device", await token(), { id: DEVICE });
    expect((await call("POST", "/v1/push/test", await token())).status).toBe(200);
    expect((await call("POST", "/v1/push/test", await token())).status).toBe(429);
    time += 10_000;
    expect((await call("POST", "/v1/push/test", await token())).status).toBe(200);
  });

  it.each([["no json", "{"], ["a short id", { id: "x" }], ["an old registration token", { token: DEVICE }], ["extra fields", { id: DEVICE, uid: "ben" }], ["a huge body", "x".repeat(5000)]])(
    "rejects %s",
    async (_, body) => expect((await call("PUT", "/v1/device", await token(), body)).status).toBe(400),
  );
});

describe("FCM", () => {
  async function sender(reply: () => Response, calls: Request[]) {
    const account = { project_id: "fit-test", client_email: "push@fit-test.iam.gserviceaccount.com", private_key: await exportPKCS8(google.privateKey) };
    return new Push(JSON.stringify(account), async (input, init) => {
      const request = new Request(input as RequestInfo, init);
      calls.push(request);
      return request.url.includes("oauth2") ? Response.json({ access_token: "secret", expires_in: 3600 }) : reply();
    }, () => time);
  }

  it("signs in once and reuses the access token until it is about to expire", async () => {
    const calls: Request[] = [];
    const push = await sender(() => Response.json({}), calls);
    expect(await push.send(DEVICE, { title: "a", body: "b" })).toBe("sent");
    await push.send(DEVICE, { title: "a", body: "b" });
    expect(calls.map((c) => new URL(c.url).host)).toEqual(["oauth2.googleapis.com", "fcm.googleapis.com", "fcm.googleapis.com"]);
    expect(calls[1]!.headers.get("authorization")).toBe("Bearer secret");
    expect(await calls[1]!.json()).toMatchObject({ message: { fid: DEVICE } });
    time += 3_500_000;
    await push.send(DEVICE, { title: "a", body: "b" });
    expect(calls).toHaveLength(5);
  });

  it("tells a removed app apart from a failure", async () => {
    expect(await (await sender(() => new Response("UNREGISTERED", { status: 404 }), [])).send(DEVICE, { title: "a", body: "b" })).toBe("gone");
    expect(await (await sender(() => new Response("busy", { status: 503 }), [])).send(DEVICE, { title: "a", body: "b" })).toBe("failed");
  });
});
