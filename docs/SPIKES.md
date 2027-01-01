# Risk tests

Phase 0 asks four questions. **The emulator can show that something works. Only the S23+ can show that it is fast enough**, so phone columns stay empty until measured there.

Emulator: Android 17 (API 37.0), x86_64, 60 Hz, on a Windows 11 PC. Debug build unless a line says otherwise. Phone: Galaxy S23+, release build, 120 Hz.

## 1. Glass over a moving map

*Can real blur sit over the live map at 120 fps?*

| | Emulator, blur | Emulator, tint | S23+, blur | S23+, tint |
|---|---|---|---|---|
| Frames per second | 60 | 60 | to measure | to measure |
| Late frames | 0.5% | 0.3% | | |
| p50 / p95 / p99 | 17.8 / 24.4 / 28.6 ms | 18.0 / 18.6 / 18.7 ms | | |

- **It works.** MapLibre Compose 0.22 can draw through a TextureView (`AndroidRenderMode.Texture`), and Haze 2.3 blurs that correctly. With a SurfaceView there is nothing to sample, as the brief suspected.
- In the debug build, blur makes the slowest frames slower: p99 is 10 ms higher.
- In a shrunk release-type build that cost nearly disappears: 60 fps, 0.3% late, p50 / p95 / p99 of 17.5 / 18.1 / 18.5 ms with blur on. That is promising, but at 120 Hz a frame has 8.3 ms, so the phone decides.
- In tint mode the map draws on its own surface, so those numbers cover the panel only, not the map.

**Decision:** pass on the phone is at least 115 fps and under 1% late. If blur fails, use the tinted panel over the map and keep blur elsewhere. The switch is one argument, `sampleable`, in `RouteMap`.

## 2. Steps from Health Connect

*Is this phone counted once?*

- The permission flow, total and source lookup all work on the emulator. It has no steps, so the total is 0.
- Android returned a source for this phone, which confirms the new lookup works. First read: 176 ms.
- The app never filters the total, so phone and watch are merged by Health Connect.

**Still to measure on the S23+:** total compared with Samsung Health, with and without a watch.

## 3. Worker: check a Firebase token, send a push

- Done and tested in the real Workers runtime: 23 tests. They cover wrong project, wrong issuer, expired, future, unsigned and foreign-signed tokens, rate limits, device ownership and dead devices.
- The live Worker accepts a real Firebase token (from an anonymous test user) and refuses a changed or missing one.
- From the app, in a shrunk build on the emulator: signed in to Firebase, registered the phone with Google, and our server saved it. Deleting the account removed the row. This used a test account without a name.
- The signed release build opens Google's own sign-in screen. Finishing it needs a Google account, so it is for the phone.
- Firebase is retiring registration tokens, so phones are addressed by installation ID (`fid`) from the start.
- **Not proven yet:** a real push. It needs the Firebase service account key (`SETUP.md`, step 3).

## 4. Recording with the screen off

*Is every second kept, even if Android kills the app?*

| | Emulator | S23+ |
|---|---|---|
| Length | 1 min 55 s, simulated walk | 30 min to measure |
| Process killed with the screen off | yes, `kill -9` | |
| Recovered by itself, same recording | yes | |
| Saved points lost | 0 | |
| Longest gap | 5.8 s, during the kill | |
| Seconds covered | 89.6%, limited by the simulator's pace | |

- Android restarted the service and allowed it to use location again without the app being opened. Samsung may behave differently. If it refuses, the app shows a notification to carry on with one tap.
- There is no wake lock. If the phone shows gaps with the screen off, adding one is the first thing to try.

**Decision:** pass is at least 98% covered and no gap over 5 s in 30 minutes.

## Extra: start-up and size

- Cold start in the release-type build on the emulator: 1.2 to 1.5 s over three runs, without a Baseline Profile. The target is under 1 s on the S23+.
- Release APK: 22 MB.

## Extra: the in-app updater

**From GitHub:** the public v0.0.1 download found, downloaded, verified and installed v0.0.2 on the emulator, then reopened and showed what's new. These were the real signed release builds, in "Ask me first" mode. Android asked once to allow notifications and once to allow installs.

The cases below were tested with real installs, from a local server.

| Case | Result |
|---|---|
| Update signed with another key | Refused and deleted |
| One byte changed | Refused and deleted |
| No connection | Plain message, nothing changed |
| Genuine update | Installed with no system dialog. Android reopened the app, which showed what's new |
| First update ever | Android asks once to allow installs from this app |
| During a recording | Held back, with the reason on screen |
| Automatic mode, app closed **and its process killed** | Installed by itself when Android reported a quiet moment (simulated), then a notification |

Devices on a local network cannot be used as the test server: Android 17 blocks those addresses. Use `adb reverse` and `localhost`.
