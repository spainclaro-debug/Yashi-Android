# Changelog — Yashi

Yashi has its own version line. This repository starts at the first early
build, published as pre-releases tagged `alpha-*`.

## 0.1.2-alpha

### Fixed

- **Changed the application id to `com.yakushiandroid.android`** so Yashi no
  longer conflicts with an installed Yakushi server / companion app. This is a
  fresh package: uninstall the previous Yashi alpha once before installing this
  build (its data is not migrated automatically).
- Version reported by the APK is now derived from the release tag
  (`alpha-0.1.2` → `0.1.2-alpha`, versionCode 102).

## 0.1.1-alpha

### Changed

- Taller, tighter bottom navigation so the six tabs (including Sources) fit on
  phone-width screens; `libtanoshi.so` rebuilt with the final Yashi web UI.

## 0.1.0-alpha

### Added

- **Standalone app:** the manga server and the web frontend are merged into one
  APK. Yashi starts the server on loopback, signs in a local account
  automatically and opens the frontend as the main UI. No dashboard, no server
  lifecycle UI, no LAN sharing and no login page.
- **Sources tab in the frontend navigation:** installed sources plus the
  searchable extension catalog, with one-tap install/update. Installs download
  the same prebuilt arm64 plugins as the Yakushi server and hot-reload the
  running server.
- **Local single-device auth:** a random local password is generated and stored
  in the app's private preferences; the frontend token is injected before the
  UI loads.
- Built from Yakushi 0.16.16 (server + web UI: glass theme, reader gestures,
  layout presets, backup/restore, themes, etc.).

### Notes

- Early alpha, arm64-v8a only, Android 8.0+.
- The package id is `dev.spainclaro.yashi`; it replaces a previously installed
  Yashi companion client (same id and signing key).
