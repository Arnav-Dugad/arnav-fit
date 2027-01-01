// Creates update.json, SHA256SUMS.txt and notes.md for a release.
// Usage: node scripts/release-files.mjs <apk> <output folder> [--url <apk address>]
import { createHash } from "node:crypto";
import { copyFileSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const [apkPath, out, flag, customUrl] = process.argv.slice(2);
if (!apkPath || !out) throw new Error("Usage: release-files.mjs <apk> <output folder> [--url <address>]");

const option = (name) => process.argv.find((a) => a.startsWith(`--${name}=`))?.split("=")[1];
const properties = readFileSync(join(root, "gradle.properties"), "utf8");
const version = option("version") ?? properties.match(/^arnavfit\.versionName=(\d+\.\d+\.\d+)\s*$/m)?.[1];
if (!version) throw new Error("arnavfit.versionName must look like 1.2.3");
const [major, minor, patch] = version.split(".").map(Number);

const changelog = readFileSync(join(root, "CHANGELOG.md"), "utf8").replaceAll("\r\n", "\n");
const section = changelog.split(/^## /m).find((part) => part.startsWith(`${version}\n`));
const notes = section?.split("\n").filter((line) => line.startsWith("- ")).map((line) => line.slice(2).trim()) ?? [];
if (notes.length === 0) throw new Error(`CHANGELOG.md has no list for ${version}`);

const apk = readFileSync(apkPath);
const sha256 = createHash("sha256").update(apk).digest("hex");
// The same name every time, so releases/latest/download/arnav-fit.apk always works.
const name = "arnav-fit.apk";
const url = flag === "--url" ? customUrl : `https://github.com/Arnav-Dugad/arnav-fit/releases/download/v${version}/${name}`;

const manifest = {
  schema: 1,
  versionCode: major * 10_000 + minor * 100 + patch,
  versionName: version,
  minSdk: 36,
  publishedAt: new Date().toISOString(),
  notes,
  apk: { url, sizeBytes: apk.length, sha256 },
};

mkdirSync(out, { recursive: true });
copyFileSync(apkPath, join(out, name));
writeFileSync(join(out, "update.json"), `${JSON.stringify(manifest, null, 2)}\n`);
writeFileSync(join(out, "SHA256SUMS.txt"), `${sha256}  ${name}\n`);
writeFileSync(
  join(out, "notes.md"),
  `${notes.map((n) => `- ${n}`).join("\n")}\n\nNeeds Android 16 or newer. Already have the app? It updates itself.\n\nSHA-256: \`${sha256}\`\n`,
);
console.log(`${name} ${apk.length} bytes ${sha256}`);
