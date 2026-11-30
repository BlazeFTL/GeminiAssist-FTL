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

It is based on [geminiAssist](https://github.com/AcideFluorhydrique/geminiAssist) and fixes the things that got in the way: blocked links, black system bars, single-photo uploads and heavy data use.

## What you get

<img src="docs/images/feature-open.png" alt="Sign in and open any link. No hand button, no blocked pages." width="100%">

**No limits.** The original app blocked most links and hid sign-in behind a hand button. Gemini-Lite removes the button and the blocking. Google sign-in works from the first launch.

<img src="docs/images/feature-bars.png" alt="Status and navigation bars match the page. Original on the left has black bars, Gemini-Lite on the right matches." width="100%">

**Bars that match.** The top and bottom bars take the colour of the page. White in light mode, black in dark mode. Icons switch to stay readable.

<img src="docs/images/feature-photos.png" alt="Photo picker with several photos selected." width="100%">

**Many photos at once.** Pick several photos or files in one go, like in a normal browser.

<img src="docs/images/feature-assistant.png" alt="Long-press home to open Gemini-Lite with the cursor in the prompt box." width="100%">

**Default assistant.** Gemini-Lite shows up in your phone's list of assistant apps. Long-press home (or use your phone's assistant gesture) and start typing.

<img src="docs/images/feature-data.png" alt="Gemini files are downloaded once and saved on the phone. Analytics and ad trackers are blocked." width="100%">

**Lighter on data.** Gemini's fonts, scripts and images are saved on your phone for up to 30 days, up to 256 MB. Analytics and ad requests are dropped. The first launch after an update downloads the files once.

<img src="docs/images/feature-blocker.png" alt="Element Blocker sheet with a Select element to block button." width="100%">

**Element Blocker.** Tap the new button next to your profile icon. Inside a chat it sits at the right end of the top bar. Then tap any part of the page you don't want. It disappears and stays hidden. Tap **Restore** on one item or **Clear all blocks** to undo.

## Install

1. Open the [latest release](https://github.com/BlazeFTL/GeminiAssist-FTL/releases/latest) on your phone.
2. Under **Assets**, download `Gemini-Lite-v….apk`.
3. Open the file. If Android asks, allow installs from your browser or file manager.
4. Open **Gemini-Lite** and sign in with your Google account.

To use it as your assistant, go to **Settings > Apps > Default apps > Digital assistant app** and choose **Gemini-Lite**. The exact path differs between phones.

> Already have geminiAssist? Both use the same app ID. If Android refuses to install over it, uninstall geminiAssist first and sign in again.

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

<img src="docs/images/how-it-works.png" alt="Original app, then our changes, then the Gemini-Lite APK." width="100%">

This repository does not hold a copy of the app's code. Every build, GitHub downloads the latest geminiAssist, applies two patch scripts, builds the APK and publishes it on the Releases page.

<details>
<summary><b>For developers</b></summary>
<br>

### What the patches do

`patch.py`

- Removes the URL allowlist, request interception and HTTPS-only rule. All URLs are allowed.
- Removes the hand button, swipe-to-hide, drag-and-snap logic, button drawables and the long-press "Reset chat" action.
- Removes the link long-press "copy blocked URL" behaviour. Image long-press and saving are unchanged.
- Applies the user agent at startup so Google sign-in works without a toggle. Keeps the mobile user agent and strips only the WebView markers (`; wv` and `Version/x.x`), so Gemini keeps its mobile layout.
- Injects `assets/element_blocker.js` at document start on the Gemini origin.
- Renames the app to **Gemini-Lite** in every locale that defines `app_name`, replaces the launcher icons (legacy, adaptive foreground, monochrome, Play Store) and sets the adaptive background to white.
- Removes `applicationIdSuffix` and `versionNameSuffix`, so the application ID stays the same.
- Fails the build if an anchor or leftover reference is found, so upstream changes never go unnoticed.

`patch2.py`

- **System bars:** colours them from the page background (`#FAF9F9` light, `#000000` dark) and sets icon contrast to match. `assets/theme_sync.js` reports the page colour on every theme switch. The last colour per system theme is saved, so the bars are right before the page loads.
- **File picker:** uses `FileChooserParams.createIntent()`, so accept types and `multiple` are honoured. Results are read with `parseResult`.
- **Digital assistant:** `MainActivity` handles `android.intent.action.ASSIST`. When opened that way, the prompt box is focused.
- **Downloads:** `assets/download_capture.js` runs in every frame of the Gemini page, including frames on other origins. It takes over `<a download>` links with `blob:` or `data:` addresses, reads the file inside the frame that made it, and posts it to the app. Each frame also registers with the app at load, so a `blob:` download that reaches the app is read by the frame on that blob's origin. The app strips MIME parameters (`image/svg+xml;charset=utf-8` becomes `image/svg+xml`), saves to Downloads, retries without a MIME type if MediaStore refuses, and decodes `data:` links that `DownloadManager` cannot fetch. Messages are accepted only while the page is `gemini.google.com`. A failed download shows its reason in the toast.
- **Static file cache:** `assets/AssetCache.java` serves scripts, styles, fonts, images, JSON and WASM from `*.gstatic.com` from a disk cache (`cache/asset-cache`, 256 MB, least recently used removed first). Files are kept for the server's `max-age`, at most 30 days. Non-cacheable files pass straight through, and the WebView loads the request itself if anything fails. Requests to Google Tag Manager, Google Analytics and ad domains are dropped. The page, API calls and all other hosts are untouched.

### Repository layout

| Path | Purpose |
| --- | --- |
| `patch.py` | Main changes to an upstream checkout. |
| `patch2.py` | Second set of changes. Run after `patch.py`. |
| `assets/AssetCache.java` | Static file cache and tracker blocker. |
| `assets/element_blocker.js` | Element Blocker, injected into the page. |
| `assets/download_capture.js` | Reads `blob:` and `data:` downloads inside the page frame. |
| `assets/theme_sync.js` | Reports the page colour for the system bars. |
| `assets/res/` | Icon resources copied into `app/src/main/res/`. |
| `assets/ic_launcher-playstore.png` | Source icon, 512x512. |
| `docs/images/` | Images used by this README. |
| `.github/workflows/BuildFork.yml` | Clones upstream, patches, builds and releases. |
| `.github/workflows/SyncUpstream.yml` | Merges upstream into this repository. |

### Build

The workflow runs on every push to `main` and manually from the Actions tab. It builds only when the upstream commit, `patch.py`, `patch2.py` or anything in `assets/` changed since the last release. Run it manually with **force** to rebuild. Manual runs publish a release only when **release** is enabled.

Keep README images out of `assets/`. Files there change the build hash and trigger a rebuild.

### Sync

`SyncUpstream.yml` merges upstream `main` into this repository every 12 hours and on manual run. On conflict, `README.md` and `.github/` keep this repository's version. Sync commits do not trigger a build.

### Patch locally

```
git clone https://github.com/AcideFluorhydrique/geminiAssist upstream
python3 patch.py upstream
python3 patch2.py upstream
cd upstream && ./gradlew assembleDebug
```

`patch.py` and `patch2.py` are not idempotent. Run them on a fresh checkout only.

### Update the icon

Replace the files in `assets/`. The workflow detects the change and builds again.

### Images

The feature images are illustrations, not screenshots. To use real screenshots, replace the files in `docs/images/` and keep the same names.

</details>

## License and credits

GPLv3, same as upstream.

Upstream project and credit: [AcideFluorhydrique/geminiAssist](https://github.com/AcideFluorhydrique/geminiAssist).

The app also uses:

- Parts from [gptAssist](https://github.com/woheller69/gptAssist), GPLv3
- Parts from [GMaps WV](https://gitlab.com/divested-mobile/maps), GPLv3
