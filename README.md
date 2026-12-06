# Yashi — standalone manga reader for Android (0.2 beta)

**Yashi** is a standalone Android app that merges the manga **server** and the
**web frontend** into a single app. There is no separate server to run and no
login: the app starts the bundled server on loopback, signs in locally and opens
the reader/frontend directly as its main UI.

Yashi is built on the [Yakushi](https://github.com/spainclaro-debug/Yakushi)
server and web UI (itself a fork of [Tanoshi](https://github.com/luigi311/tanoshi)),
so it reads the same libraries, history and sources, and uses the same prebuilt
extension catalog.

> **Beta:** 0.2.0-beta. Expect rough edges. Expect rough edges. arm64-v8a only,
> Android 8.0+ (minSdk 26). Sideload only — there is no Play Store build.

## What it does

- **One app, no server UI.** On launch Yashi starts its embedded Tanoshi/Yakushi
  server on `127.0.0.1`, creates a local account and opens the web frontend full
  screen. There is no dashboard, no LAN sharing, no QR code and no login page.
- **The frontend is the app.** Library, catalogue, search, reader, history,
  updates, downloads, themes, settings and backup/restore are the same Yakushi
  web UI screens, so the app matches the server's theme and layout.
- **Sources in the navigation bar.** A new **Sources** tab lists installed
  sources and the extension catalog. Install or update a source with one tap —
  the app downloads the same prebuilt `aarch64` plugin the Yakushi server uses,
  installs it into its private plugin directory and hot-reloads the server (no
  restart).
- **Single device.** Yashi only listens on loopback. It is not reachable from
  other devices and does not broadcast anything on the network.
- **Data stays local.** Library, history, sources, themes and backups live in
  the app's private storage; backups can be saved to Downloads and restored from
  a file picker.

## Install

1. Download the latest `yashi-standalone-release-<date>.apk` from
   [Releases](https://github.com/spainclaro-debug/Yashi-Android/releases).
2. Allow installing unknown apps and open the APK.
3. Launch Yashi — the reader opens automatically.

## Sources

The **Sources** tab (bottom navigation) mirrors the Yakushi Server app's
Sources screen, with the frontend's UI:

- **Installed** sources with Bundled/User/Disabled/Update badges and
  **Update**, **Enable/Disable** and **Remove** actions;
- **Available sources** from the [tanoshi-extension](https://github.com/spainclaro-debug/tanoshi-extension)
  catalog, searchable, with one-tap **Install/Update**;
- **Update all** and **Refresh** controls at the top;
- **Repositories**: the built-in catalog plus custom catalog/GitHub repository
  links, with removal;
- repository warnings and action status.

Installing or updating downloads the plugin for arm64 Android, stores it under
`files/tanoshi/plugins`, and the app calls the server's
`/api/extensions/reload` endpoint so the change applies immediately.

## Troubleshooting

If the app says it cannot start the reader, Yashi now recovers by itself: it
picks a free loopback port instead of assuming 8080 is available, and retries
once on failure. The error screen shows the reason (including the last lines of
the bundled server's output) and a Retry button. This is mostly relevant on
devices where another app or a second Yakushi server already uses the default
port.

On a fresh device (no old Yakushi server app installed), the app now works out
of the box: offline chapters are stored in the app's private storage, because
the public `/storage/emulated/0/yakushi/.downloaded` folder is only writable
after All files access has been granted. If you grant All files access in
Android Settings, Yashi moves downloads to the public folder on the next start.

**No other app is required.** The Tanoshi/Yakushi server binary is bundled in
the APK (`libtanoshi.so`); installing the separate Yakushi server app is not
needed and does not affect Yashi.

Inside the Android WebView the app injects a few small compatibility fixes for
the embedded frontend (paged-reader tap zones/height, centered reader settings,
migration-dialog stacking); these only affect the app's WebView, not the web UI
when opened in a normal browser. See `YashiRoot.kt`.

## Build

Only JDK 17 and the Android SDK are needed; the native server, `libarchive` and
the bundled plugins are prebuilt and checked in under `app/src/main/jniLibs/`.

```bash
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/yashi-standalone-release-<date>.apk
```

CI builds the same APK on every push and publishes it for `alpha-*` tags.

## Credits

- [Tanoshi](https://github.com/luigi311/tanoshi) by luigi311 (MIT) — the server
  and web UI.
- [Yakushi](https://github.com/spainclaro-debug/Yakushi) — the Android packaging,
  web UI features (themes, backup/restore, filters, reader options) and
  extension pipeline this app is built from.
- Extensions are ports of the [Keiyoushi](https://github.com/keiyoushi/extensions)
  Tachiyomi extensions.
