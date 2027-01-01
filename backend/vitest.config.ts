import { cloudflareTest, readD1Migrations } from "@cloudflare/vitest-plugin";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [
    cloudflareTest(async () => ({
      wrangler: { configPath: "./wrangler.jsonc" },
      miniflare: { bindings: { FIREBASE_PROJECT_ID: "fit-test", MIGRATIONS: await readD1Migrations("./migrations") } },
    })),
  ],
});
