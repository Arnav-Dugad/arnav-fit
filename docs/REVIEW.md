# Review of the brief

Checked on 1 January 2027. Each item has a recommendation. "Decide" means it needs the owner's answer.

## Could stop the project

| # | Issue | Recommendation |
|---|---|---|
| 1 | **Android developer verification.** It started on 30 September 2026 in four countries for participating stores and goes global during 2027. Installs *and updates* of unregistered apps then fail unless the user turns on an advanced setting. This hits GitHub distribution and self-update directly. ([FAQ](https://developer.android.com/developer-verification/guides/faq)) | **Decide.** Register the package and signing key now. The limited account is free, needs no government ID and covers 50 authorised devices. The full account costs a one-time $25. |
| 2 | **"Zero cost" and a Play build conflict.** A Play developer account has a one-time $25 fee. | Keep building the `play` flavour so it is always ready. Pay only when you want to publish there. It also covers item 1. |
| 3 | **Territory breaks the write budget.** A 5 km run crosses about 40 to 50 hexes at resolution 10. One row per hex, plus its index, passes the 60-row daily budget in a single run. | Store ownership in packed rows, one per resolution 7 parent (343 hexes). A run then writes about 1 to 4 rows. |
| 4 | **Live features stop at 100 people.** Realtime Database allows 100 connections at once on the free plan, and the cap cannot be raised. ([limits](https://firebase.google.com/docs/database/usage/limits)) | Connect only while someone is live or watching, and fall back to slower updates when full. Put it behind an interface so Durable Objects could replace it. |

## Contradictions

| # | Issue | Recommendation |
|---|---|---|
| 5 | Syncing every 30 minutes is 48 requests, which leaves 12 of the 60-request budget. | Sync only when steps changed and the phone is awake. That is about 15 to 20 a day. |
| 6 | 60 requests and 60 rows per user means about **1,600 daily users** at most, shared with your other Cloudflare projects. | Fine for launch. `/admin/usage` in Phase 4 shows how close we are. |
| 7 | League rollover must fit in one cron trigger, 10 ms of CPU and 50 D1 queries per run. | Roll over in chunks: run every few minutes and keep a cursor. Never one large job at midnight. |
| 8 | minSdk 36 means friends need Android 16 or newer, in an app that depends on friends. | **Decide.** 34 would reach many more phones and lose little. Kept at 36 as you asked. |
| 9 | "Installs with the user's confirmation" and "amazing auto-update" differ. | Both exist. The default asks. "Automatic" is opt-in and installs only while the app is not in use. |
| 10 | "Friend's phone receives with matching haptics" works only while the app is open there. | In the background, use a notification channel with a fixed vibration pattern. |
| 11 | Recording cannot restart by itself after a reboot. Android blocks location services started from the background. | Save every point and offer one tap to resume. |
| 12 | The brief lists modules for features that don't exist yet, and also bans placeholders. | Modules appear with their first real code. Convention plugins make each one a five-line file. |

## Outdated or imprecise

| # | Issue | Recommendation |
|---|---|---|
| 13 | compileSdk 37 is not enough: MapLibre Compose needs **37.2** and Haze 37.1. | Compile against 37.2, target 37. |
| 14 | MapLibre Compose 0.22 is still pre-1.0 and now uses a new native engine. | Keep it behind `core:map`. The classic MapLibre SDK is the fallback. |
| 15 | Haze 2 replaced its blur API (`hazeEffect { }` became `hazeBlur`). | Written against 2.3. Old samples do not apply. |
| 16 | Health Connect can name this phone's step source, but only through the system API, not Jetpack. | Done in `core:health`, with a version check. |
| 17 | Firebase Auth is free for 3,000 daily active users on the Spark plan, not 50,000 monthly. ([source](https://firebase.google.com/docs/auth)) | Enough for now. |
| 18 | Google Sans Flex is under the Open Font License, but its name is a trademark. | Bundle the font and its licence. Never use the name in our branding. |
| 19 | Cloudflare renamed its Vitest package to `@cloudflare/vitest-plugin`. | Already using the new one. |

## Risks to design around

| # | Issue | Recommendation |
|---|---|---|
| 20 | The signing key is permanent. Losing it ends updates for everyone. | You create it with one script, and back it up. |
| 21 | Open-Meteo receives a location and is free only for non-commercial use. | Send coordinates rounded to about 10 km. Revisit if the app ever earns money. |
| 22 | The segment "age group" ranking needs an age. | Upload a 10-year band, never a birth date. |
| 23 | OpenFreeMap has no uptime promise. | The provider is one interface, `MapProvider`. |
| 24 | The brief asks for outdoor sessions in Phases 0 and 3, and the owner decided not to test by walking. | A phone lying still proves that no second is lost. Simulated routes and emulator playback prove the measuring. How exact it is outdoors stays **unproven** until real recordings exist, and the docs say so. |
| 25 | After two refusals Android no longer asks for health access, and it keeps the page with an app's switches for system apps. | The app opens Health Connect's first page instead, where the switches are one tap away. |
| 26 | The brief asks for Glance widgets refreshed by WorkManager. Our widgets are one drawn Ribbon each, which Glance can only show as a picture. | Plain widgets that draw with the app's own track code, and Android's own 30-minute refresh. Fewer parts, same result. |
| 27 | A widget can only read steps while the app is closed with a second permission, "access in the background". | Asked for on the widgets page only, when somebody wants a widget. Without it, widgets update when the app is opened. |

## Versions in use

The versions are in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml) and [`backend/package.json`](../backend/package.json). Each was the newest stable release in its official registry on 1 January 2027.

| Library | Version | Source |
|---|---|---|
| Gradle / Android Gradle Plugin | 9.9.4 / 9.5.3 | [gradle.org](https://gradle.org/releases/), [Android](https://developer.android.com/build/releases/gradle-plugin) |
| Kotlin / KSP | 2.5.0 / 2.3.16 | [kotlinlang.org](https://kotlinlang.org/docs/releases.html), [KSP](https://github.com/google/ksp/releases) |
| Compose BOM / Material 3 | 2026.12.00 / 1.5.0 | [BOM](https://developer.android.com/develop/ui/compose/bom) |
| Navigation 3 | 1.2.2 | [AndroidX](https://developer.android.com/jetpack/androidx/releases/navigation3) |
| Room 3 | 3.0.3 | [AndroidX](https://developer.android.com/jetpack/androidx/releases/room3) |
| Hilt | 2.61 | [Dagger](https://github.com/google/dagger/releases) |
| Health Connect | 1.1.0 | [AndroidX](https://developer.android.com/jetpack/androidx/releases/health-connect) |
| MapLibre Compose | 0.22.0 | [GitHub](https://github.com/maplibre/maplibre-compose/releases) |
| Haze | 2.3.0 | [docs](https://chrisbanes.github.io/haze/) |
| Ktor / Coil | 3.6.3 / 3.7.0 (Coil not added yet) | [Ktor](https://ktor.io/), [Coil](https://coil-kt.github.io/coil/) |
| H3 | 4.6.0 (not added yet) | [GitHub](https://github.com/uber/h3-java). The arm64 library is 16 KB aligned. |
| Firebase BOM | 35.3.0 | [Firebase](https://firebase.google.com/support/release-notes/android) |
| Hono / Zod / jose / Wrangler | 5.0.7 / 4.6.7 / 6.3.1 / 4.177.0 | [npm](https://www.npmjs.com/) |

detekt is the one old tool: 1.23.8 is its newest stable release, and 2.0 is still alpha.

## Free-tier limits

| Service | Limit | Source |
|---|---|---|
| Workers | 100,000 requests a day, 10 ms CPU, 50 external subrequests, 5 cron triggers per account | [limits](https://developers.cloudflare.com/workers/platform/limits/) |
| D1 | 5 million rows read and 100,000 written a day, 500 MB per database, 10 databases, 50 queries per request | [pricing](https://developers.cloudflare.com/workers/platform/pricing/), [limits](https://developers.cloudflare.com/d1/platform/limits/) |
| Realtime Database | 100 connections, 1 GB stored, 10 GB downloaded a month | [pricing](https://firebase.google.com/pricing) |
| Firebase Auth | 3,000 daily active users | [docs](https://firebase.google.com/docs/auth) |
