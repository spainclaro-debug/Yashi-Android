# Changelog — Yashi

Yashi has its own version line. This repository starts at the first early
build, published as pre-releases tagged `alpha-*`; the line moves to `beta-*` with 0.2.0.

## 0.2.0-beta

First **beta** of Yashi, the standalone Android manga reader (engine + web UI
in one app, no separate server or login required).

### Highlights

- Works out of the box on a fresh device: no other app needs to be installed.
  Offline chapters are kept in app-private storage unless All files access is
  granted, and the bundled engine no longer fails to start on first launch.
- Reader fixes: paged reader page turning and Fit (Height/Width/All) work;
  continuous mode Fit is applied in pixels (no more jumpy scrolling/blank
  pages); reader settings opens as a centered, content-sized dialog.
- Faster daily use: alphabetical source list in the Migrate dialog, a visible
  Change Library category picker, a compact tablet navigation rail with
  Settings pinned at the bottom, and accent-colored toggles so active options
  are obvious.
- New daily automatic backup of library/history/settings to Downloads
  (`yashi-auto-backup-<date>.json`), restorable from Settings -> Backup and
  Restore.
- Account/profile and user-management settings are hidden (single-device app).

### Notes

- arm64-v8a only, Android 8.0+. Sideload (`yashi-standalone-release-<date>.apk`),
  package `com.yakushiandroid.android`.
- Built from the Yakushi 0.16.16 server/web UI plus the Yashi web changes.

## 0.1.14-alpha

### Fixed

- **Change Library category picker is usable again.** The shared modal now
  gets the same pixel-based, content-sized layout as the other dialogs, so the
  "Select Categories" list and the OK button are fully visible on both phone
  and tablet instead of being clipped to a thin strip.
- **Fit works in Continuous reader mode.** All/Width/Height now size the
  continuous page images in pixels (width capped at 768px like the browser
  frontend). Fit Height no longer uses 100vh, which made the continuous reader
  scroll erratically and leave blank pages; Width and All now visibly differ
  for tall images instead of doing nothing.
- **Toggled options are highlighted.** Active buttons in the reader settings
  and in settings toggles now use the accent/primary color with white text, so
  the selected option is easy to spot.

## 0.1.13-alpha

### Fixed

- **Reader settings → Fit works again in paged mode.** The WebView
  compatibility CSS used to force a single image size for every fit mode, so
  Height/Width/All had no visible effect. It now reads the active Fit button
  and applies the matching size (Width mode allows vertical scrolling), while
  keeping the paged tap zones and page turning working.

### Added

- **Daily automatic backup.** Once a day Yashi exports the library/history/
  settings backup through the existing save-backup bridge and writes it to
  Downloads as `yashi-auto-backup-<date>.json`. Restore it any time from
  Settings → Backup and Restore. This means a lost app install no longer
  means starting over. (Normal in-place APK updates never clear app data —
  Android only clears it when the app is uninstalled or its storage is
  explicitly cleared.)

## 0.1.12-alpha

### Fixed

- **Tablet/wide-screen navigation rail.** At 1024px and wider the web UI turns
  the bottom navigation into a left rail; the six tabs were stretching to fill
  the whole screen height. They are now compact at the top of the rail and
  **Settings is pinned to the bottom**. Phones keep the normal horizontal
  bottom bar.

## 0.1.11-alpha

### Changed

- **The per-manga Migrate dialog lists sources alphabetically** instead of the
  plugin load order. This applies to the frontend's own list and to the
  app's fallback list; picking a source still starts the normal migration
  flow.
- **Removed the account/profile and user-management entries from Settings.**
  Yashi is single-device with a local auto-created account, so the "User"
  profile card and the admin "Users" entry are hidden; every other settings
  page is unchanged.

## 0.1.10-alpha

### Fixed

- **Migrate dialog no longer flickers.** The WebView compatibility script was
  rewriting the dialog's styles every 400-700ms; on the phone this made the
  blurred glass layers repaint so the source list appeared and vanished in a
  loop. Sizing is now applied only when a dialog opens or the viewport
  changes, and the list stays stable.
- **Reader settings is content-sized again.** It shows all settings rows with
  no fixed-height panel and no empty space below the last row; it only scrolls
  when the content is taller than 88% of the visible screen.

## 0.1.9-alpha

### Fixed

- **Reader settings and the migration dialog no longer collapse to a single
  row.** Android WebView can report a layout viewport that does not match the
  visible screen, so the `vh`-sized dialogs shrank to one line (settings needed
  scrolling, the migrate dialog showed only its title). The app now sizes and
  centres both dialogs in pixels from `window.visualViewport`: reader settings
  is a large centered panel (88% of the visible height, up to 512px wide) that
  shows the whole settings list, and the migration dialog uses the full visible
  viewport with a scrollable source list.
- The migration source fallback from 0.1.8 is kept for the rare case where the
  frontend itself renders an empty list.

## 0.1.8-alpha

### Fixed

- **Migrate from the manga page now shows the sources.** On the phone's
  WebView the embedded frontend could render the "Migrate manga to source"
  dialog with an empty list (its source fetch shares a loader with the manga
  detail request). The app now keeps the frontend's list when it arrives and
  otherwise fills the dialog from the same GraphQL data, then starts the normal
  migration flow (`migration:state` + destination catalogue). The dialog is
  also widened to match the server frontend instead of the narrow column, and
  shows loading/error states with a Retry button.
- Reader-mode paged reading and the centered reader-settings dialog from
  0.1.7 are unchanged.

## 0.1.7-alpha

### Fixed (Android WebView compatibility)

The embedded frontend is designed for desktop browsers; inside the app's
WebView some interactions needed help. These fixes are injected by the app and
only affect WebView rendering:

- **Paged reader works again.** In "Reader Mode: Paged" the page images were
  intercepting the fixed tap zones, so tapping did nothing and pages appeared
  stuck/not loading (and `100vh` could be wrong with `useWideViewPort`). The app
  now sizes the reader to the real WebView height, lets taps reach the
  next/previous zones with a capture-phase fallback, and keeps the reader bars
  above the tap overlay. Continuous/webtoon reading is unaffected.
- **Reader settings opens as a centered dialog.** Instead of a bottom sheet it
  now appears in the middle of the screen, scrolls when taller than 80% of the
  viewport and stays above the reader controls.
- **Migrate from the manga page shows its sources.** The migration dialog now
  wins over the manga page topbar (z-index) and can use the full viewport
  height, so the source list is visible and scrollable. The Settings → Migrate
  page is unchanged.

## 0.1.6-alpha

### Fixed

- **Fresh installs no longer die with "The Tanoshi server exited before it
  became ready (exit code 1)".** The bundled server's `download_path` pointed
  at `/storage/emulated/0/yakushi/.downloaded`, a folder that only exists when
  the older Yakushi server app created it. A new device has neither the folder
  nor All files access, so the server's very first bootstrap step
  (`create_dir_all(download_path)`) failed with EACCES and the process exited
  with code 1 before it could listen. Yashi now keeps offline chapters in its
  own private storage unless All files access has actually been granted, and it
  creates the folder before starting the server. Existing configs are migrated
  in place.
- The startup error screen now shows the **last lines of the bundled server's
  output** instead of "see the log above for details" — Yashi has no log viewer,
  so that explanation was a dead end.

## 0.1.5-alpha

### Fixed

- **Launching on newer devices (16 KB memory page sizes):** the bundled
  `libtanoshi.so` was linked with 4 KB segment alignment while Android 15+
  devices with 16 KB pages require 16 KB aligned segments, so the local engine
  could not start ("could not start the reader"). The binary is now built with
  `-Wl,-z,max-page-size=16384` (all LOAD segments 0x4000), matching
  `libarchive.so` and the source plugins.
- The startup error screen now also shows the Android version, ABI and memory
  page size to make device-specific failures diagnosable.

### Changed

- Yashi no longer presents itself as a server: the persistent notification now
  reads "Starting Yashi…" / "Reading locally" / "Closing Yashi…" with a
  "Close" action instead of "Starting server…" / "Running on port …".
  The engine remains loopback-only and is never reachable from other devices.

## 0.1.4-alpha

### Added

- **Update all** button on the Sources page: updates every installed source
  that has a newer catalog build in one go (with progress and a status line).
- **Refresh** button on the Sources page: re-fetches the catalog and installed
  sources (so newly added extensions in a repository show up immediately).

### Fixed

- **"Could not start the reader" on some devices:** the embedded server no
  longer assumes port 8080 is free. Before starting, Yashi picks a free
  loopback port (and rewrites its config); if a start still fails, it retries
  once on another free port automatically.
- The startup error screen now shows the real failure reason and the port, and
  has a **Retry** button that switches to a new free port and restarts the
  server. A sign-in failure also has a Retry button.
- The WebView is recreated when the port changes, so a retry lands on the new
  server instead of a dead URL.

## 0.1.3-alpha

### Added

- **Full source management in the frontend.** The **Sources** tab now mirrors
  the Yakushi Server app's Sources screen, styled like the frontend:
  - **Installed** sources with Bundled/User/Disabled/Update badges and
    **Update**, **Enable/Disable** and **Remove** actions;
  - **Available sources** with search and one-tap **Install/Update**;
  - **Repositories**: the built-in catalog plus adding custom catalog/GitHub
    repository links, with removal;
  - repository warnings and action status.
- The app bridge now exposes the extension manager state (installed, catalog,
  repositories, failures) and the same actions the server app uses; the server
  is hot-reloaded after every change.
- The six-item bottom navigation (Sources added) is fixed-width so all tabs
  stay visible on phone screens.

### Fixed

- The Sources page no longer depends on the old install-only bridge; it uses
  the same management API as the Yakushi Server Sources tab.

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
