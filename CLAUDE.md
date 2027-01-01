# Arnav Fit

Native Android social fitness app. One line: every healthy thing you do becomes a race with your friends.
`CLAUDE.md` and `AGENTS.md` are identical. Change both together (CI does not check this; you must).

## Before you start

1. Read `PROGRESS.md` (where we are) and `BRIEF.md` (the full brief: local only, ignored by git).
2. Read `docs/REVIEW.md` for decisions that changed the brief, and `docs/SPIKES.md` for measured results.

## How to work

- One phase at a time. Finish its "Done when" list, commit, stop, show the owner. Never start the next phase unasked.
- The owner approved the look (look-2). Build screens from `core:designsystem`.
- No placeholders, no "coming soon", no buttons that do nothing, no sample data in release builds.
- Look up library versions and APIs in official sources. Many changed recently (Haze 2, Room 3, Navigation 3, MapLibre Compose).
- After building a screen: run it, capture it with `adb exec-out screencap -p`, look at it, fix it. Check light, dark and font scale 1.5.
- The owner does not test by walking or going outdoors. Never ask for it.
- Report results as they are. An emulator number is never a phone number.
- The repo is public. Never commit keys, `google-services.json`, `.dev.vars`, tokens or personal places.

## Commands (PowerShell)

Gradle needs JDK 17 to launch: `$env:JAVA_HOME = "$env:USERPROFILE\.jdks\jdk-17.0.21+9"`

```powershell
.\gradlew.bat :app:assembleGithubDebug                 # build
.\gradlew.bat detekt test -x :benchmark:test           # static analysis and unit tests
.\gradlew.bat :app:lintGithubDebug :app:lintPlayDebug  # lint, warnings are errors
.\gradlew.bat :app:assembleGithubRelease :app:bundlePlayRelease
.\gradlew.bat :benchmark:connectedGithubBenchmarkAndroidTest   # phone connected
.\scripts\profile.ps1 -Build   # then start the emulator and run it without -Build: start-up profile
cd backend; npm run typecheck; npm test; npx wrangler dev
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd arnavfit37
```

The PC has 16 GB. Do not run a full build and the emulator at the same time.

## Layout

| Module | Job |
|---|---|
| `app` | Navigation, flavours, `app_name` (the only place the name lives) |
| `gallery` | The design system by itself, as its own app. Made-up data and inline text are allowed here only |
| `core:account` | Google sign-in, push registration, our server. Hidden when `app/google-services.json` is missing |
| `core:model` | Pure Kotlin logic, no Android |
| `core:data` | Joins storage and Health Connect. Screens read days and choices from here only |
| `core:designsystem` | Theme, type, Squircle, Ribbon, icons, components |
| `core:database` | Room 3. Source of truth for the UI |
| `core:health` | Health Connect |
| `core:location` | Recording service |
| `core:map` | MapLibre behind `MapProvider` |
| `feature:today` | Welcome, Today, a metric's page, the two widgets |
| `feature:you` | You, your Ribbon, settings |
| `feature:lab` | Phase 0 experiments, under You. Delete when their answers are in |
| `feature:update` | In-app updater, `github` flavour only |
| `backend` | Cloudflare Worker: Hono, D1, Zod |
| `scripts/logo.py` | Makes the icon and the opening from the line in `Logo.kt` |
| `build-logic` | `fit.*` convention plugins. New module = one short build file |

Modules are created when they get real code, never empty.

## Rules that are easy to break

- **Flavours:** `play` must never contain the updater or install permissions. CI checks the merged manifest.
- **Updater:** trust nothing until both the SHA-256 and the signing key match. Never install during a recording (`InstallGate`).
- **Recording:** write each fix to Room as it arrives. Hold nothing in memory. Use elapsed time, not wall-clock time.
- **Steps:** total = aggregate with no source filter. Never hard-code `android` or a source name.
- **Blur over a map** needs `sampleable = true` (TextureView). Blur cannot see a SurfaceView. At most three live blurs.
- **Routes** are map layers, never a Compose overlay.
- **Health data** never leaves the phone, never goes to logs, never goes to an AI service. Backups are off.
- **Weight, calories, body and cycle data** are never ranked and never shared.
- **Server:** clients send evidence, never scores. Every route checks the Firebase token. Validate with Zod.
- **Free plan:** no Cloud Functions, Cloud Storage, Google Maps or Mapbox. Budget: 60 requests and 60 rows written per user per day.
- **Text** goes in resources: short and plain. No emoji, no all caps, no stock icons. Ribbons are the only saturated colour.
- **Motion** uses `MaterialTheme.motionScheme` springs. No fixed-length tween on anything a finger touches.

## Releasing

1. Raise `arnavfit.versionName` in `gradle.properties`. The version code follows from it.
2. Add a `## x.y.z` list to `CHANGELOG.md`. People read it in the app.
3. Commit, then `git tag vX.Y.Z` and `git push origin vX.Y.Z`. CI tests, signs and publishes.

The gallery: raise `arnavfit.look` in `gradle.properties`, then tag `look-N`. It becomes a pre-release, which the updater never sees.

The app reads `releases/latest/download/update.json`, so a release without that file stops all updates.
Steps on an empty emulator: run `MadeUpDays` in `core:health` (command in the file). It deletes its own older records first. Emulator only.
Test sign-in on the emulator: `-Parnavfit.testAnonymous=true` (debug and benchmark builds only).
Test updates locally: `scripts/release-files.mjs` with `--url`, a local web server, `adb reverse tcp:PORT tcp:PORT`, and
`-Parnavfit.testUpdateUrl=http://localhost:PORT/update.json`. Not `10.0.2.2`: Android 17 blocks local network addresses.
