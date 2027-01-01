# Setup only you can do

Already done: signing key, GitHub secrets, first releases, Firebase project `arnav-fit-app`, Google sign-in, the Worker, its database and its Firebase key.
Commands are for PowerShell, from the repo folder.

## 1. Back up the signing key (2 minutes)

Copy both of these to a USB stick or password manager:

- the folder `%USERPROFILE%\.arnavfit-signing`
- the file `%USERPROFILE%\.gradle\gradle.properties`, which holds the password

**If the key is lost, installed apps can never be updated again.**

## 2. Register the app with Google (10 minutes, free)

From 2027 Android refuses installs and updates from unregistered developers.

1. Open <https://developer.android.com/developer-verification> and choose the Android Developer Console.
2. Sign in with a Google account that has 2-Step Verification.
3. Choose **Limited distribution**. It is free, needs no ID, and covers 50 devices.
4. Register the package `com.arnavdugad.fit` with this SHA-256 fingerprint:

```
BF:D7:ED:3A:50:2E:24:77:DE:9F:76:54:46:CB:DD:79:61:65:89:55:D0:72:3A:86:6E:CB:8C:41:9C:0A:CA:E5
```

## 3. Test on the S23+

1. Install [the latest APK](https://github.com/Arnav-Dugad/arnav-fit/releases/latest/download/arnav-fit.apk).
2. **Glass over a moving map**: run both modes, with the phone at 120 Hz (Settings → Display → Motion smoothness → Adaptive).
3. **Steps**: compare the number with Samsung Health.
4. **Recording**: start it, lock the phone, and leave it by a window for 30 minutes. You do not have to walk.
5. **Sign in and push**: sign in, then send a test message.
6. In each test, tap **Copy result** and send the text. It contains no places.
