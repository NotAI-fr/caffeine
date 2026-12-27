# Caffeine

A tiny Android app that adds a quick settings tile to keep your screen on.

![The app screen and the popup](docs/screens.png)

## How to use it

- **Tap the tile:** the screen stays on. Tap again to turn it off.
- **Hold the tile:** pick 5, 15 or 30 minutes, 1 hour, no limit, or a custom time.
- **Look at the tile:** it shows whether Caffeine is on and how much time is left.
- **Press the power button:** the screen turns off, and so does Caffeine.
- **Open the app:** add the tile, and choose how long a normal tap lasts.

It needs Android 14 or newer. It has no accounts, internet access, ads or widgets.

## Install

1. On the phone, download the APK file from the [latest release](https://github.com/NotAI-fr/caffeine/releases/latest) and tap it.
2. If Android asks, allow installs from the app you opened it with.
3. Open Caffeine and tap **Add tile**.
4. Open quick settings and tap the Caffeine tile.

If the phone doesn't offer to add the tile, swipe down to open quick settings, tap the edit button, and add Caffeine from the list.

If the phone ever turns Caffeine off by itself, open **Settings > Apps > Caffeine > Battery saver** and choose **No restrictions**.

## How it works

While Caffeine is on, a foreground service holds a screen wake lock, which tells Android to keep the display lit. The service stops when you tap the tile, when the time runs out, when the screen is turned off, or when the tile is removed. When Caffeine is off, nothing runs.

The app doesn't appear in Recents. That is on purpose: some phones kill an app when you swipe it away there, and the screen would then turn off.

## Build and test

You need JDK 21 and the Android SDK.

```
./gradlew testDebugUnitTest lintRelease
```

## Signing key

Android only accepts an update if it is signed with the same key as the installed app. Caffeine uses the key shared by all my Android apps. The key is **not** in this repo and must never be. It is two files, kept together in one folder:

- `android-apps.jks`: the key
- `android-apps-signing.properties`: its file name, alias and passwords

To build a signed APK, point to the second file:

```
CAFFEINE_KEYSTORE_PROPERTIES=/path/to/android-apps-signing.properties ./gradlew assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. To check which key signed it, run `apksigner verify --print-certs` on it. The SHA-256 certificate fingerprint must be:

```
534a22cd725eebbf5c39114c05c22e80784db5b87ba830eaa29cc5707ab5fd11
```

## Release a new version

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, and describe the version in `CHANGELOG.md`.
2. On GitHub, open **Actions > Release > Run workflow**. Tick **publish** to release it, or leave it unticked to only test.

GitHub then builds the app, signs it, checks the fingerprint above and publishes it. The key is stored as an encrypted secret, `ANDROID_SIGNING_KEY`, in the `release` environment. Only the `main` branch can use it. To make the secret's text, run this in the key's folder:

```
tar -cz *.jks *.properties | base64 -w0
```
