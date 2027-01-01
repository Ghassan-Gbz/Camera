# Build Instructions (Mobile & Desktop)

## Option 1: Build APK Directly on GitHub (Mobile-Friendly, 100% Free)

You do **not** need a laptop or Android Studio to build your APK.

1. **Extract** the downloaded `GBZ-Spy-Camera-Android-Project.zip` on your phone (using Files by Google or ZArchiver).
2. **Create a GitHub repository:** Open [github.com](https://github.com) in your mobile browser (or the GitHub app), sign in, and tap **+ → New repository**. Name it `gbz-spy-camera` and choose **Private** or **Public**.
3. **Upload the extracted files** (making sure `.github/workflows/build-apk.yml`, `app/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`, and `gradle.properties` sit at the repository root — not inside an extra nested folder).
4. **Run the build:** Open the **Actions** tab → select **Build GBZ Spy Camera APK** → tap **Run workflow** (or wait for the automatic push run).
5. **Download the APK:** When the green checkmark appears (usually 3–6 minutes), open the workflow run and download `GBZ-Spy-Camera-debug-apk` under **Artifacts**.
6. **Install on both phones:** Unzip the artifact, tap the `.apk` file, allow *Install unknown apps* if prompted, and install on both the Camera and Viewer Android phones.

## Option 2: Signed Release APK via GitHub Secrets

Never commit `.jks` or `.keystore` files to your repository. Instead, add four repository secrets under **Settings → Secrets and variables → Actions**:

- `ANDROID_KEYSTORE_BASE64` — base64-encoded contents of your release keystore (`base64 -w 0 release.jks`)
- `ANDROID_KEYSTORE_PASSWORD` — keystore password
- `KEY_ALIAS` — signing key alias
- `KEY_PASSWORD` — signing key password

When all four secrets are set, running **Build GBZ Spy Camera APK** with `build_type = release` produces a signed, R8-shrunk release APK at `app/build/outputs/apk/release/app-release.apk`.

## Option 3: Local Android Studio / Gradle Build

Requirements: JDK 17, Android SDK Platform 35, Gradle 8.9 (or Android Studio Ladybug+).

```bash
gradle assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Signed release (after exporting KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD):
gradle assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

## Verified Limitations

- Android 13+ requires `NEARBY_WIFI_DEVICES` and `POST_NOTIFICATIONS` runtime approval; Android 12 and below require `ACCESS_FINE_LOCATION` for Wi-Fi Direct / BLE peer discovery.
- Some carrier/OEM devices restrict simultaneous hotspot hosting and Wi-Fi Direct group creation; when unavailable, the app guides users to switch to Local Wi-Fi / Hotspot mode.
- Background camera streaming requires an active foreground service (`foregroundServiceType="camera"`) and a persistent visible notification per Android 14+ platform policy.
