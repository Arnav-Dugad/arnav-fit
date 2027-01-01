# Arnav Fit

Every healthy thing you do becomes a race with your friends.

**Status: Today (Phase 2).** You race along the day against your own past: yesterday, your usual day and your best day. It needs no account and no friends. Recording, friends and contests come next: see [PROGRESS.md](PROGRESS.md). The design can be tried by itself in the [gallery app](docs/GALLERY.md).

## Download

### [Download for Android](https://github.com/Arnav-Dugad/arnav-fit/releases/latest/download/arnav-fit.apk)

Always the newest version. Needs Android 16 or newer. On a computer, scan this with your phone:

<img src="docs/images/download-qr.svg" width="180" alt="QR code for the download link">

1. Open the downloaded file. Android asks you to allow installs from your browser: turn that on and go back.
2. Tap **Install**.
3. That's the last time you need this page. The app finds its own updates.

To have updates install by themselves, open **You**, tap the version number and choose **Automatic**.

<p>
<img src="docs/images/today.webp" width="230" alt="Today: your Ribbon races yesterday, your usual day and your best day">
<img src="docs/images/detail.webp" width="230" alt="Steps this week, with the daily goal as a dotted line">
<img src="docs/images/widgets.webp" width="230" alt="Home screen with the race and streak widgets">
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

Health data and routes stay on your phone. Signing in is optional: Google's Firebase then keeps your name, email and photo address, and our server keeps an ID for your phone so it can send messages.

## Credits

Map data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, tiles by [OpenFreeMap](https://openfreemap.org). Type: Google Sans Flex, under the SIL Open Font License.

Arnav Fit is not a medical device.
