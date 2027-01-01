# Setup only you can do

Commands are for PowerShell, from the repo folder. Steps 1 and 2 unlock releases. Step 3 unlocks sign-in and push.

## 1. Create the signing key (2 minutes)

```powershell
powershell -ExecutionPolicy Bypass -File scripts\create-keystore.ps1
```

It saves the key outside the repo and stores it in this repo's GitHub Actions secrets. Nothing secret is printed.
**Back up the folder and the file it names.** If the key is lost, installed apps can never be updated again.

Then publish the first release:

```powershell
git tag v0.0.1
git push origin v0.0.1
```

About 10 minutes later the APK is at <https://github.com/Arnav-Dugad/arnav-fit/releases>.

## 2. Register the app with Google (10 minutes, free)

From 2027 Android refuses installs and updates from unregistered developers.

1. Open <https://developer.android.com/developer-verification> and choose the Android Developer Console.
2. Sign in with a Google account that has 2-Step Verification.
3. Choose **Limited distribution**. It is free, needs no ID, and covers 50 devices.
4. Register the package `com.arnavdugad.fit` with the SHA-256 fingerprint of your key:

```powershell
& "$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "$env:USERPROFILE\.arnavfit-signing\arnav-fit-release.jks" -alias arnavfit
```

It asks for the password, which is `ARNAVFIT_STORE_PASSWORD` in `%USERPROFILE%\.gradle\gradle.properties`.

## 3. Firebase and Cloudflare (15 minutes, free)

1. At <https://console.firebase.google.com>, create a project called **Arnav Fit**. Stay on the **Spark** plan. Analytics can be off.
2. Add an Android app with the package `com.arnavdugad.fit` and your key's SHA-1 and SHA-256 fingerprints, from the command above.
3. Download `google-services.json` into the `app` folder. Git ignores it.
4. **Authentication → Sign-in method**: turn on **Google**.
5. **Realtime Database**: create it in **locked mode**.
6. **Project settings → Service accounts → Generate new private key**. Save it outside this repo.
7. Sign in to Cloudflare, create the database, and store the Firebase key as a secret:

```powershell
cd backend
npx wrangler login
npx wrangler d1 create arnav-fit
Get-Content "C:\path\to\service-account.json" -Raw | npx wrangler secret put FIREBASE_SERVICE_ACCOUNT
```

Tell me when it's done and give me the **project ID** and the **database_id**. Neither is secret. Never paste the service account file into a chat.

## 4. Test on the S23+

1. Install the APK from the release page.
2. **Glass over a moving map**: run both modes, with the phone at 120 Hz (Settings → Display → Motion smoothness → Adaptive).
3. **Steps**: compare the number with Samsung Health.
4. **Recording**: start it, lock the phone, and walk for 30 minutes.
5. In each test, tap **Copy result** and send me the text. It contains no places.
