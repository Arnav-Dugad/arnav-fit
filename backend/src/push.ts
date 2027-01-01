import { importPKCS8, SignJWT } from "jose";
import { z } from "zod";

const ServiceAccount = z.object({
  project_id: z.string().min(1),
  client_email: z.email(),
  private_key: z.string().startsWith("-----BEGIN PRIVATE KEY-----"),
});
const AccessToken = z.object({ access_token: z.string(), expires_in: z.number() });

const TOKEN_URL = "https://oauth2.googleapis.com/token";
const SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

export type PushResult = "sent" | "gone" | "failed";
export type Message = { title: string; body: string };

/** Sends with the FCM HTTP v1 API. The access token is reused until shortly before it expires. */
export class Push {
  private access: { token: string; until: number } | null = null;
  private readonly account: z.infer<typeof ServiceAccount>;

  constructor(
    serviceAccountJson: string,
    private readonly http: typeof fetch = (input, init) => fetch(input, init),
    private readonly now: () => number = Date.now,
  ) {
    this.account = ServiceAccount.parse(JSON.parse(serviceAccountJson));
  }

  async send(deviceToken: string, message: Message): Promise<PushResult> {
    const response = await this.http(`https://fcm.googleapis.com/v1/projects/${this.account.project_id}/messages:send`, {
      method: "POST",
      headers: { authorization: `Bearer ${await this.accessToken()}`, "content-type": "application/json" },
      body: JSON.stringify({ message: { token: deviceToken, notification: message, android: { priority: "high" } } }),
    });
    if (response.ok) return "sent";
    const detail = await response.text();
    // The app was removed or its token was replaced, so this device should be forgotten.
    if (response.status === 404 || detail.includes("UNREGISTERED")) return "gone";
    console.error("push failed", response.status);
    return "failed";
  }

  private async accessToken(): Promise<string> {
    const now = this.now();
    if (this.access && this.access.until > now) return this.access.token;
    const key = await importPKCS8(this.account.private_key, "RS256");
    const seconds = Math.floor(now / 1000);
    const assertion = await new SignJWT({ scope: SCOPE })
      .setProtectedHeader({ alg: "RS256", typ: "JWT" })
      .setIssuer(this.account.client_email)
      .setAudience(TOKEN_URL)
      .setIssuedAt(seconds)
      .setExpirationTime(seconds + 3600)
      .sign(key);
    const response = await this.http(TOKEN_URL, {
      method: "POST",
      body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion }),
    });
    if (!response.ok) throw new Error(`Google refused the service account: ${response.status}`);
    const { access_token, expires_in } = AccessToken.parse(await response.json());
    this.access = { token: access_token, until: now + (expires_in - 120) * 1000 };
    return access_token;
  }
}
