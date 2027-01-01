import { createApp } from "./app";
import { googleKeys } from "./auth";
import { Push } from "./push";

// One sender per isolate, so its access token is reused.
let sender: Push | null = null;

export default createApp({
  keys: googleKeys,
  push: (env) => (env.FIREBASE_SERVICE_ACCOUNT ? (sender ??= new Push(env.FIREBASE_SERVICE_ACCOUNT)) : null),
  now: Date.now,
});
