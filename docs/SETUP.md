# Setup only you can do

Already done: signing key, GitHub secrets, first releases, Firebase project `arnav-fit-app`, the Worker and its database.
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

## 3. Finish Firebase (5 minutes, free)

In the [Firebase console](https://console.firebase.google.com/project/arnav-fit-app), stay on the **Spark** plan.

1. **Authentication → Sign-in method**: turn on **Google**. It asks for a support email, which people see when they sign in.
2. **Project settings → Service accounts → Generate new private key**. Save it outside this repo.
3. Store that key in the Worker. Use `cmd`, because PowerShell can add an invisible mark to piped text:

```powershell
cd backend
cmd /c "npx wrangler secret put FIREBASE_SERVICE_ACCOUNT < C:\path\to\service-account.json"
```

Never paste that file into a chat.

## 4. Test on the S23+

1. Install [the latest APK](https://github.com/Arnav-Dugad/arnav-fit/releases/latest/download/arnav-fit.apk).
2. **Glass over a moving map**: run both modes, with the phone at 120 Hz (Settings → Display → Motion smoothness → Adaptive).
3. **Steps**: compare the number with Samsung Health.
4. **Recording**: start it, lock the phone, and walk for 30 minutes.
5. In each test, tap **Copy result** and send the text. It contains no places.
