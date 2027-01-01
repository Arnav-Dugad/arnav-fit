# Risk tests

Phase 0 asks four questions. **The emulator can show that something works. Only the S23+ can show that it is fast enough**, so phone columns stay empty until measured there.

Emulator: Android 17 (API 37.0), x86_64, 60 Hz, on a Windows 11 PC. Debug build unless a line says otherwise. Phone: Galaxy S23+, release build, 120 Hz.

## 1. Glass over a moving map

*Can real blur sit over the live map at 120 fps?*

| | Emulator, blur | Emulator, tint | S23+, blur | S23+, tint |
|---|---|---|---|---|
| Frames per second | 60 | 60 | **119.5** | 109.7 |
| Late frames | 0.5% | 0.3% | 0.08% of a 25 ms deadline | 3.7% of an 8.3 ms deadline |
| p50 / p95 / p99 | 17.8 / 24.4 / 28.6 ms | 18.0 / 18.6 / 18.7 ms | 8.7 / 9.7 / 11.1 ms | 5.3 / 8.7 / 9.8 ms |

- **It works.** MapLibre Compose 0.22 can draw through a TextureView (`AndroidRenderMode.Texture`), and Haze 2.3 blurs that correctly. With a SurfaceView there is nothing to sample, as the brief suspected.
- In the debug build, blur makes the slowest frames slower: p99 is 10 ms higher.
- In a shrunk release-type build that cost nearly disappears: 60 fps, 0.3% late, p50 / p95 / p99 of 17.5 / 18.1 / 18.5 ms with blur on. That is promising, but at 120 Hz a frame has 8.3 ms, so the phone decides.
- In tint mode the map draws on its own surface, so those numbers cover the panel only, not the map.

- First S23+ run, with blur: 59.9 fps, no late frames, p50 / p95 / p99 of 9.0 / 10.8 / 13.3 ms. **The screen was at 60 Hz, so this does not answer the question.** The app now asks for the fastest mode and reports the real screen speed. Frame times near 9 ms suggest 120 Hz (8.3 ms a frame) may be tight.

- Second S23+ run at a confirmed 120 Hz: **blur passes**, with 1,197 frames in 10 s. Android gave the two modes different deadlines, so compare the frame rates, not the late frames.
- Not measured: long use. A hot phone may slow down, so check again on the real map screen in Phase 3.

**Result: real blur over the map is in.** The pass mark was at least 115 fps and under 1% late. If a later phone cannot keep up, the switch to the tinted panel is one argument, `sampleable`, in `RouteMap`.

## 2. Steps from Health Connect

*Is this phone counted once?*

- The permission flow, total and source lookup all work on the emulator. It has no steps, so the total is 0.
- Android returned a source for this phone, which confirms the new lookup works. First read: 176 ms.
- The app never filters the total, so phone and watch are merged by Health Connect.

- First S23+ run: 46 ms to read, two sources, and the phone's own count was higher than the total. Health Connect's documentation says it keeps only the highest-ranked source where they overlap, which could explain it. The app now shows each source alone so this can be checked.

- Second S23+ run: the total equals Samsung Health's count alone. Between the two runs both counters rose by the same amount, so the difference came from earlier in the day. Copied results now list each hour.

- Third S23+ run: the total equals what Samsung Health wrote. **Samsung Health writes one record for the whole day, and Health Connect spreads it evenly over the hours.** The phone's own counter has real hours.

- Health Connect's totals only count apps on its own source list. An app gets there when the person gives it access on Health Connect's screen, not when a permission is granted with adb. Tests have to do the same, or every total is 0.

**Result:** use the unfiltered total for the day. Use the phone's own counter for anything by the hour, such as the track on Today. Not tested: a watch.

## 3. Worker: check a Firebase token, send a push

- Done and tested in the real Workers runtime: 23 tests. They cover wrong project, wrong issuer, expired, future, unsigned and foreign-signed tokens, rate limits, device ownership and dead devices.
- The live Worker accepts a real Firebase token (from an anonymous test user) and refuses a changed or missing one.
- From the app, in a shrunk build on the emulator: signed in to Firebase, registered the phone with Google, and our server saved it. Deleting the account removed the row. This used a test account without a name.
- The signed release build opens Google's own sign-in screen. Finishing it needs a Google account, so it is for the phone.
- Firebase is retiring registration tokens, so phones are addressed by installation ID (`fid`) from the start.
- Google sign-in and phone registration work on the S23+.
- **Real pushes arrive.** On the emulator, 0.7 and 0.9 s from tap to arrival with the app open. They also arrive with the app's process not running.
- Found while testing: turning on Firebase Messaging's automatic setup blocks, and crashes the app if called on the main thread in a new process. Fixed in 0.0.4.
- **On the S23+:** a push arrived 1.4 s after the tap. This question is answered.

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

- First S23+ run: 102 s and no points at all, with the screen on. The cause is not confirmed. The app never checked that location was on, and ignored a refusal from Google's location service. It now asks for what is missing and says why when nothing arrives.
- Second S23+ run: 40 s, 25 points, 19 m accuracy, 30 s with the screen off. Points do arrive with the screen off, but this is too short to judge. The wait for the first point is now measured apart from the gaps.
- Android restarted the service and allowed it to use location again without the app being opened. Samsung may behave differently. If it refuses, the app shows a notification to carry on with one tap.
- Third S23+ run: 45 s, 61% covered, and 6.9 s missing with the screen off. Accuracy was 17 m, so it may have been indoors. **Not passed.** 0.0.6 holds a wake lock while recording and reports the satellites used, so an indoor run can be told apart. Not yet proven on the phone.

**Decision:** pass is at least 98% covered and no gap over 5 s in 30 minutes.

## Extra: the design gallery

*Does the whole look run at full speed?* The gallery drives itself and counts frames. Shrunk release build, emulator at 60 Hz:

| Part | Emulator | S23+, look-1 | S23+, look-2 |
|---|---|---|---|
| Race track, a whole day | 60 fps, 0.4% late | 119.3 fps, 0.21% late | 119.3 fps, 0.10% late: passed |
| Scrolling | 59 fps, 0.9% late | 119.4 fps, 0% late | 118.7 fps, 0.60% late: passed |
| Start, with the map loading behind it | 8.2% late | 2.06% late | 3.19% late: **not passed** |
| Fold up | 5.0% late | 0% late | 0% late: passed |

Start and fold up rest between movements, so they have no frame rate. Their late frames are the ones to watch on the phone. Pass: 115 fps or more where there is one, and under 1% late.

Start was late because the map was made on the tap. On the emulator that held up the app for 0.3 s. The map is now made while the button rests, half a second after the page opens. On the emulator, late frames went from 11.0% to 3.8% in a first run and 1.5% in a second. **On the S23+ it did not help: 3.19% late.** So that was not the cause there. From look-3 on, the map is not drawn while the Ribbon still covers it, and the report says at which moment each late frame came. It also showed that the check itself counted one frame from before the tap: the map being made while nothing moves. Look-3 leaves that frame out, so its number is not directly comparable.

## Extra: start-up and size

- Cold start of Phase 2 on the emulator: 1.06 to 1.64 s with nothing compiled, 0.75 to 0.94 s with the Baseline Profile (six and eight starts). The target is under 1 s on the S23+, not measured there yet.
- Android applies the profile a while after an install from GitHub, usually overnight while charging. The very first start does not have it.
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
