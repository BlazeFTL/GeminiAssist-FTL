<div align="center">

<img src="docs/images/banner.png" alt="Gemini-Lite: Google Gemini on Android. Cleaner, lighter, fewer limits." width="100%">

<br>

[![Download the latest APK](https://img.shields.io/badge/Download-latest%20APK-4285F4?style=for-the-badge&logo=android&logoColor=white)](https://github.com/BlazeFTL/GeminiAssist-FTL/releases/latest)

[![Release](https://img.shields.io/github/v/release/BlazeFTL/GeminiAssist-FTL?style=flat-square&label=release&color=9b72cb)](https://github.com/BlazeFTL/GeminiAssist-FTL/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/BlazeFTL/GeminiAssist-FTL/total?style=flat-square&color=d96570)](https://github.com/BlazeFTL/GeminiAssist-FTL/releases)
![Android 5.0+](https://img.shields.io/badge/Android-5.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![License: GPLv3](https://img.shields.io/badge/license-GPLv3-blue?style=flat-square)

</div>

## What is Gemini-Lite?

Gemini-Lite is a small Android app that opens [Google Gemini](https://gemini.google.com) in its own window. It works like the Gemini website, without the browser around it.

It is based on [geminiAssist](https://github.com/AcideFluorhydrique/geminiAssist) and fixes the things that got in the way: blocked links, black system bars and single-photo uploads.

## What you get

<img src="docs/images/feature-open.png" alt="Sign in and open any link. No hand button, no blocked pages." width="100%">

**No limits.** The original app blocked most links and hid sign-in behind a hand button. Gemini-Lite removes the button and the blocking. Google sign-in works from the first launch.

<img src="docs/images/feature-bars.png" alt="Status and navigation bars match the page. Original on the left has black bars, Gemini-Lite on the right matches." width="100%">

**Bars that match.** The top and bottom bars take the colour of the page. White in light mode, black in dark mode. Icons switch to stay readable.

<img src="docs/images/feature-photos.png" alt="Photo picker with several photos selected." width="100%">

**Many photos at once.** Pick several photos or files in one go, like in a normal browser.

<img src="docs/images/feature-assistant.png" alt="Long-press home to open Gemini-Lite with the cursor in the prompt box." width="100%">

**Default assistant.** Gemini-Lite shows up in your phone's list of assistant apps. Long-press home (or use your phone's assistant gesture) and start typing.

<img src="docs/images/feature-data.png" alt="Analytics and ad trackers are blocked." width="100%">

**Lighter on data.** Analytics and ad requests are dropped. Gemini's own files are cached by the WebView, which in testing used less data and loaded faster than a custom cache.

<img src="docs/images/feature-blocker.png" alt="Element Blocker sheet with a Select element to block button." width="100%">

**Element Blocker.** Tap the new button next to your profile icon. Inside a chat it sits at the right end of the top bar. Then tap any part of the page you don't want. It disappears and stays hidden. Tap **Restore** on one item or **Clear all blocks** to undo.

## Install

1. Open the [latest release](https://github.com/BlazeFTL/GeminiAssist-FTL/releases/latest) on your phone.
2. Under **Assets**, download `Gemini-Lite-v….apk`.
3. Open the file. If Android asks, allow installs from your browser or file manager.
4. Open **Gemini-Lite** and sign in with your Google account.

To use it as your assistant, go to **Settings > Apps > Default apps > Digital assistant app** and choose **Gemini-Lite**. The exact path differs between phones.

> Already have geminiAssist or an older Gemini-Lite? Uninstall it once and sign in again. Older builds were signed with a different key each time, so Android refuses to update them. From v1.0.0 on, every update installs over the last one.

## Questions

<details>
<summary><b>Is this an official Google app?</b></summary>
<br>

No. Gemini-Lite is unofficial and is not affiliated with Google. Gemini is a trademark of Google LLC.

</details>

<details>
<summary><b>Where does my data go?</b></summary>
<br>

Gemini-Lite has no accounts or servers of its own. It loads gemini.google.com and you sign in with Google, as you would in a browser.

</details>

<details>
<summary><b>Does it replace the Gemini app?</b></summary>
<br>

No. It installs as a separate app. You can keep both.

</details>

<details>
<summary><b>The Element Blocker button or the bar colours are missing.</b></summary>
<br>

Both need a recent WebView. Update **Android System WebView** (and Chrome) in the Play Store. Without it, Gemini-Lite skips these two features and everything else still works.

</details>

<details>
<summary><b>How do I sign out or clear everything?</b></summary>
<br>

Open **Settings > Apps > Gemini-Lite > Storage** and clear storage. This signs you out and empties the file cache.

</details>

## How it is made

Gemini-Lite started as a patched copy of [geminiAssist](https://github.com/AcideFluorhydrique/geminiAssist) and is now its own project. The code in this repository is the app. GitHub Actions builds the APK and publishes it on the Releases page.

<details>
<summary><b>For developers</b></summary>
<br>

### What differs from geminiAssist

- All URLs are allowed. The allowlist, request interception and HTTPS-only rule are gone, and so are the hand button, swipe-to-hide and the long-press "Reset chat" action.
- The user agent is applied at startup so Google sign-in works. It keeps the mobile layout and strips only the WebView markers (`; wv` and `Version/x.x`).
- `assets/element_blocker.js` is injected at document start on the Gemini origin.
- The app is named **Gemini-Lite** and has its own launcher icons (legacy, adaptive, themed). The application ID is unchanged.
- **System bars:** coloured from the page background (`#FAF9F9` light, `#000000` dark), with matching icon contrast. `assets/theme_sync.js` reports the page colour on every theme switch. The last colour per system theme is saved, so the bars are right before the page loads.
- **File picker:** the intent carries every accept type the page asks for and allows multi-select when the page does. Results are read from both `getData()` and `ClipData`, because `parseResult()` ignores `ClipData` and a multi selection would come back empty.
- **Camera:** when the page asks for a capture (`<input capture>`), the system camera opens (video or sound recorder for `video/*` or `audio/*`). The photo is written to `cache/captures/` through a `FileProvider`. The app declares no `CAMERA` permission, which keeps the camera app's own permission flow working. If no camera app can start, the file picker opens instead.
- **Digital assistant:** `MainActivity` handles `android.intent.action.ASSIST`. When opened that way, the prompt box is focused.
- **Back:** closes an open sidebar, menu or dialog first, then goes back in history, then leaves the app.
- **Downloads:** `assets/download_capture.js` runs in every frame of the Gemini page, including frames on other origins. It takes over `<a download>` links with `blob:` or `data:` addresses, reads the file inside the frame that made it, and posts it to the app. The app strips MIME parameters, saves to Downloads, retries without a MIME type if MediaStore refuses, and decodes `data:` links that `DownloadManager` cannot fetch. Messages are accepted only while the page is `gemini.google.com`. A failed download shows its reason in the toast.
- **Tracker blocker:** `AssetCache.java` drops requests to Google Tag Manager, Google Analytics and ad domains. The page, API calls and all other hosts are untouched. It also holds an optional disk cache for `*.gstatic.com` (`cache/asset-cache`, 256 MB), **off by default**. In measurements it downloaded more than the WebView's own cache (lazy-loaded script addresses changed between launches, so most files were fetched again) and made the page finish later. It can be switched on in Diagnostics for tests.
- **Diagnostics (optional build):** run the Build APK workflow with the **Diagnostics** box ticked and a tune button appears left of the element blocker shield. The file name ends in `-diagnostics`. Normal builds have no button and log nothing. The button opens a report with the data received since launch, what `AssetCache` did with every request (`HIT`, `STORE`, `STREAM`, `NON200`, `BLOCK`, `PASS`, `OFF`), a table per host, the biggest downloads, page load times, cache sizes and a log. Two switches turn the asset cache (off by default) and the tracker blocking on or off for A/B tests. **Clear caches and close** gives a clean start, and 40 s after each start one summary line is saved to the History section. The report can be copied or shared as a text file. Query strings are removed from every address in it.

### Repository layout

| Path | Purpose |
| --- | --- |
| `app/src/main/java/.../MainActivity.java` | The app: WebView, file picker, camera, downloads, system bars. |
| `app/src/main/java/.../AssetCache.java` | Tracker blocker and the optional, default-off `gstatic.com` cache. |
| `app/src/main/java/.../Diagnostics.java` | Request log, counters, report and dialog. Only active in diagnostics builds. |
| `app/src/main/assets/` | Scripts injected into the page: `element_blocker.js`, `download_capture.js`, `theme_sync.js`. |
| `app/build.gradle` | Version and signing. |
| `docs/images/` | Images used by this README. |
| `.github/workflows/BuildFork.yml` | Builds, signs and releases the APK. |

### Versions

Versions are `major.minor.patch`, starting at `1.0.0`. The patch counts up to 9, then the minor goes up and the patch resets: `1.0.9` is followed by `1.1.0`, and `1.9.9` by `2.0.0`. The build number (`versionCode`) is `major * 10000 + minor * 100 + patch`. The workflow keeps it in sync with `versionName` in `app/build.gradle`.

### Build and release

The workflow runs on every push to `main` and builds the APK as a workflow artifact. To publish a release, open **Actions > Build APK > Run workflow** and tick:

- **Create a release** to publish the APK on the Releases page under the tag `v<version>`. The notes list the commit messages since the previous release.
- **Bump the version** (with **Create a release**) to move to the next version first. The workflow builds, then commits the new version to `app/build.gradle` as `Release v<version>`.

Without **Bump the version**, a release reuses the current version and replaces the existing release for it.

### Signing

Android installs an update only when it is signed by the same key as the installed app. Runners are new machines on every run, so a build without a stored key gets a new throwaway key each time. The workflow therefore signs with a fixed key from four repository secrets (**Settings > Secrets and variables > Actions**) and fails if one is missing or if the APK still carries the debug key.

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | The keystore file, base64 encoded. |
| `KEYSTORE_PASSWORD` | Keystore password. |
| `KEY_ALIAS` | Key alias. |
| `KEY_PASSWORD` | Key password. |

Create the keystore once and keep a backup. If the key is lost, every user has to uninstall before they can update.

```
keytool -genkeypair -v -keystore gemini-lite.jks -alias gemini-lite -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 gemini-lite.jks
```

The workflow log prints the certificate SHA-256 of every build. It stays the same from build to build.

### Build locally

```
./gradlew assembleDebug
```

Without the `KEYSTORE_*` environment variables Gradle signs with its own debug key, so local builds do not update release builds.

### Images

The feature images are illustrations, not screenshots. To use real screenshots, replace the files in `docs/images/` and keep the same names.

</details>

## License and credits

GPLv3, same as upstream.

Upstream project and credit: [AcideFluorhydrique/geminiAssist](https://github.com/AcideFluorhydrique/geminiAssist).

The app also uses:

- Parts from [gptAssist](https://github.com/woheller69/gptAssist), GPLv3
- Parts from [GMaps WV](https://gitlab.com/divested-mobile/maps), GPLv3
