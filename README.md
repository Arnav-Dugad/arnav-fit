# Arnav Fit

Every healthy thing you do becomes a race with your friends.

**Status: foundations (Phase 0).** The current build tests the riskiest parts on a real phone before the app is designed. See [PROGRESS.md](PROGRESS.md).

## Install

Releases appear at **[Releases](https://github.com/Arnav-Dugad/arnav-fit/releases)**. Needs Android 16 or newer. After the first install the app updates itself.

## Updates

- Looks for a new version when you open it, and on Wi-Fi in the background.
- Resumes interrupted downloads.
- Installs only if the file matches its published SHA-256 **and** is signed with the same key as the app you have.
- Never interrupts a recording.
- You choose: automatic, ask first, or only when you check.

## Build

You need Android Studio with SDK 37.2, and JDK 17.

```powershell
.\gradlew.bat :app:assembleGithubDebug     # app
.\gradlew.bat detekt test                  # checks
cd backend; npm ci; npm test               # server
```

## Privacy

Health data and routes stay on your phone. Nothing is uploaded by this build.

## Credits

Map data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, tiles by [OpenFreeMap](https://openfreemap.org). Type: Google Sans Flex, under the SIL Open Font License.

Arnav Fit is not a medical device.
