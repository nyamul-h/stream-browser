# Stream Browser Android 0.1.0 beta

## Install on your Moto G85
Copy stream-browser-android-beta.apk to your phone, open it in Files and allow that app to install apps when Android prompts. Install and open Stream Browser. This is a debug-signed test APK for ARM64 Android 8+ phones, not a Play Store release. No Node.js, Python or build tools are needed on the phone.

## Use
- Enter a website, search query or magnet link in the address bar.
- Tabs opens the tab list; the menu contains bookmarks, history, downloads, protection switches and desktop mode.
- Accept the torrent prompt, wait for metadata, then choose a video. You can also choose a local .torrent file from the menu.
- Video playback starts after the requested pieces arrive. Seeking may buffer while new pieces download.
- Subtitles: use the player CC control for embedded tracks; the Subtitles menu offers subtitle files from the torrent and your phone. SRT, VTT, SSA and ASS are accepted; rendering depends on the player and format. Embedded English/Bangla tracks are preferred when available. No online subtitle search service is connected.
- Return to Browser pauses video. Use Return to player to resume manually. Stop stops the torrent session.
- Torrent data remains in app-private storage until Clear torrent cache is used. Streaming uses both download and upload bandwidth.

## Included
WebView tabs (up to 12), back/forward/reload, search, bookmarks/history, Downloads folder downloads, file uploads, desktop user-agent, page fullscreen video, strict pop-up blocking and 93,368 bundled domain rules derived from EasyList/EasyPrivacy. Native libtorrent4j engine, selectable torrent videos, piece-aware reads with seek prioritization, Media3 player with HLS/DASH and subtitles.

## Limits
This is a first beta, not Chrome feature parity. No Chrome extensions, background streaming, DRM integration, automatic online subtitle downloads, or transcoding. Device codecs determine which videos play. Public direct video links can use the native player; videos requiring browser cookies may need to stay in the webpage. Host-only blocking cannot remove every ad or cosmetic gap; rules are bundled, not automatically updated. Third-party cookies and mixed HTTP content on HTTPS pages are blocked and may affect some sites. Playback and torrents pause when the app leaves the foreground. Tabs are not restored after process termination; bookmarks/history are saved. No physical-phone or emulator playback testing has been performed.

## Verified
- Gradle assembleDebug and lintDebug passed (no lint errors; warnings remain for English UI text, pinned dependencies and intentional browser settings).
- APK signature verified with Android apksigner.
- ARM64 libtorrent4j.so is present, has 16 KB ELF load alignment, and depends only on Android system libraries.
- A Linux native metadata test passed: library loading, bencoded torrent parsing, content hash, file offset/size and piece count.
- The full cached-piece/streaming test did NOT pass in the restricted runner: a native socket reported Operation not permitted, then piece checking timed out. Live magnet streaming, seeking, UI and subtitle playback therefore remain UNVERIFIED on Android.

## Build from source
Open this directory in Android Studio and let Gradle sync. Use Java 17, Android SDK 35 and Gradle 8.10.2 (wrapper included). Run gradlew.bat assembleDebug on Windows, or ./gradlew assembleDebug on Linux/macOS. APK output: app/build/outputs/apk/debug/app-debug.apk. The project downloads dependencies from Google Maven and Maven Central. A local SDK path can be supplied in local.properties, which is deliberately excluded.

Keep your signing key for future upgrades. A rebuild signed with a different key cannot update an existing installation without uninstalling it first. Create and securely retain a release key before publishing.

## Licenses
See NOTICE.md and licenses/. Copies are also embedded in APK assets/licenses/. Host rules are a derived subset of EasyList and EasyPrivacy under CC-BY-SA 3.0, not a full EasyList-compatible filter engine.

## Player update — 0.2.0-beta

- Fullscreen black player with auto-hiding overlay controls, filename and compact stream status.
- Large play/pause and 10-second seek controls, scrubber, elapsed and total time.
- Subtitle files via top CC; embedded subtitle track selector at the bottom.
- Playback speed (0.5×–2×), fit/fill with a crop notice, and torrent file selection in the overflow menu.
- Auto orientation uses decoded video dimensions, including pixel aspect ratio. Wide videos request sensor landscape; square/vertical videos request sensor portrait. Unknown dimensions keep normal phone rotation until metadata arrives.
- Orientation menu supports Auto, Landscape, Portrait and Follow phone rotation. Browser mode restores the system default. Manifest configChanges preserves the existing player/torrent session during rotation.
- The orientation setting applies to native player playback, not website-owned HTML fullscreen video.
- This build uses a new debug signing certificate. Android may require uninstalling the older beta first, which removes its browser settings and torrent cache. Do not uninstall unless installation reports a signature conflict and you accept that data loss.

Phone verification checklist: play a wide video and a vertical video; check automatic orientation, switch to manual portrait, attach subtitles, seek both ways, change speed, return to browser, and reopen the player. Confirm playback survives rotation without restarting the torrent. UI, gestures and playback require real-device testing; this release does not claim full MX Player feature parity.

## Start page and browsing update — 0.3.0-beta

The app and new tabs now open an offline native start page with a navy gradient, search field, Google / DuckDuckGo / YouTube selection, and stream/bookmark/history/YouTube shortcuts. The selection is saved and also applies to address-bar searches. Google is the initial default. The bottom Home button returns to this page; reload and search-engine selection are available in the browser menu.

Direct supported video links and pasted video URLs open the native player immediately, without the previous confirmation. Tapping play on a top-level HTML video with a direct HTTP(S) MP4, MKV, WebM, M3U8, MPD or M4V source also hands it to the native player. The hook requires a recent user gesture; autoplay does not open the native player. Other page media is paused during handoff.

YouTube, iframe videos, blob/MSE players, DRM, and authenticated media may need the website player and are not universally extractable. They remain inside the WebView; no external player is launched. Automatic landscape applies to the native player only. If a native URL fails because of codec or authentication requirements, use the browser back control to return to the website.

Validation: Java navigation checks cover all engines, query encoding (including Bangla), and address classification. JavaScript checks cover direct video/HLS handoff and keeping autoplay/blob/unsupported sources in-page. These are component tests, not a real WebView or phone playback test. Build and Android lint are also run for the APK.

This build uses the same debug key as 0.2.0-beta from this session and should install over that version. The older 0.1.0-beta used a different key.

## Fullscreen and update continuity — 0.4.0-beta

- The native video surface now extends to screen edges. Camera cutout/system insets are applied to player controls, not the video container. Browser background no longer creates a colored side strip.
- Native and website fullscreen use WindowInsetsController on Android 11+, with transient system bars accessible by swipe. Focus and orientation changes reapply fullscreen. Back restores browser controls.
- Tapping supported top-level website-owned videos hides the address/navigation bars, while leaving playback in its website. Landscape/portrait is selected from available video dimensions. Autoplay does not trigger this behavior.
- Websites requesting fullscreen now get immersive mode; default orientation for that website fullscreen request is landscape. A prior detected portrait video is respected.
- For iframe/undetected players, use the website's fullscreen button or browser menu > Fullscreen website video. The menu hides browser chrome but cannot remove black space or layout imposed by the website itself. Back restores the bars.
- Fit preserves the whole frame; use player overflow > Fit / fill screen to crop a video to the phone's aspect ratio. Intentional letterboxing is distinct from the fixed browser-colored inset.

### Keep updates compatible

This APK is versionCode 4 and retains the same signing certificate as 0.2.0 and 0.3.0. Install it over those versions, without uninstalling. The 0.1.0 certificate was different.

Keep `stream-browser-signing-backup.zip` PRIVATE. It contains the existing beta signing key and restoration instructions. Extract its `private-signing` folder into the project root, or set STREAM_BROWSER_KEYSTORE to the absolute keystore path. Gradle now explicitly uses this key instead of silently generating a different one on another computer. Do not commit the key to a public repository or include it in the source distribution.

These are beta/debug builds. The existing debug keystore uses alias androiddebugkey and the standard android passwords; security depends on keeping the keystore file private. A production release/signing plan should be decided before public distribution.

Automatic delivery is not configured. It needs a stable hosted release location or app-store distribution. Keeping the signing key solves update compatibility, not discovery/download. No hosted endpoint has been supplied or created in this task.

## AVI, history and toolbar update — 0.5.0-beta

- AVI, DivX/Xvid, WMV, FLV, MPG, VOB and similar files play with the VLC engine (libVLC 3.6.0). The built-in player hands over to VLC when it cannot decode a video or its audio. Works for links, torrents and phone files (menu > Open video from phone, or "Open with" from a file manager).
- History screen: watched videos with resume position, and browsing history, with search, remove (long press) and clear.
- Larger toolbar with icons and labels, and a larger address bar with reload.
- VLC makes the APK considerably larger.
- Not tested on a phone or emulator.

### Build without a computer
Put this folder's contents in a GitHub repository, open the Actions tab, run "Build APK" and download the artifact. To install over your existing app, add a repository secret KEYSTORE_BASE64 holding the base64 text of your stream-browser-beta.keystore. Without it the APK has a different signature and Android requires uninstalling the old app first. Never commit the keystore itself.
