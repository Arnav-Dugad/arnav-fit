import { createRemoteJWKSet, jwtVerify, type JWTVerifyGetKey } from "jose";

const GOOGLE_KEYS = new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com");

/** Kept between requests in the same isolate, so most requests need no key download. */
export const googleKeys: JWTVerifyGetKey = createRemoteJWKSet(GOOGLE_KEYS);

/**
 * Returns the user id from a Firebase ID token, or null if anything about it is wrong.
 * Rules: https://firebase.google.com/docs/auth/admin/verify-id-tokens
 */
export async function verifyFirebaseToken(token: string, projectId: string, keys: JWTVerifyGetKey, now = new Date()): Promise<string | null> {
  if (!projectId) return null;
  try {
    const { payload } = await jwtVerify(token, keys, {
      algorithms: ["RS256"],
      audience: projectId,
      issuer: `https://securetoken.google.com/${projectId}`,
      requiredClaims: ["exp", "iat", "sub", "auth_time"],
      currentDate: now,
    });
    const seconds = now.getTime() / 1000;
    const { sub, iat, auth_time: signedIn } = payload;
    if (!sub || sub.length > 128) return null;
    if (typeof iat !== "number" || iat > seconds) return null;
    if (typeof signedIn !== "number" || signedIn > seconds) return null;
    return sub;
  } catch {
    return null;
  }
}
