# Arnav Fit

Every healthy thing you do becomes a race with your friends.

**Status: foundations (Phase 0).** The current build tests the riskiest parts on a real phone. The design is ready and can be tried in the [gallery app](docs/GALLERY.md). See [PROGRESS.md](PROGRESS.md).

## Download

### [Download for Android](https://github.com/Arnav-Dugad/arnav-fit/releases/latest/download/arnav-fit.apk)

Always the newest version. Needs Android 16 or newer. On a computer, scan this with your phone:

<img src="docs/images/download-qr.svg" width="180" alt="QR code for the download link">

1. Open the downloaded file. Android asks you to allow installs from your browser: turn that on and go back.
2. Tap **Install**.
3. That's the last time you need this page. The app finds its own updates.

To have updates install by themselves, open the app, tap the version number and choose **Automatic**.

<p>
<img src="docs/images/home.webp" width="230" alt="Home screen with three tests">
<img src="docs/images/map.webp" width="230" alt="Blurred panel over a live map">
</p>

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
