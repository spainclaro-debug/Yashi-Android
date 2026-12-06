# Native build notes (Yashi)

The APK ships prebuilt arm64 native binaries in
`app/src/main/jniLibs/arm64-v8a/`:

| File | Source |
| --- | --- |
| `libtanoshi.so` | Tanoshi/Yakushi server for Android with the Yashi web UI embedded (`rust-embed`). |
| `libarchive.so` | Minimal libarchive 3.8.11 build for Android (zlib static, no extra codecs). |
| `lib<source>.so` | The nine bundled source plugins (MangaDex, Guya, Manhwa18.cc, WeebCentral, Atsumaru, QiScans, MangaBall, MadaraDex, HentaiNexus). |

`libtanoshi.so` was rebuilt from upstream Tanoshi v0.40.0 with the Yakushi
0.16.16 patch set plus the Yashi web changes described by
[`yashi-web-ui.patch`](yashi-web-ui.patch):

- the login page is removed (single-device app, local auto sign-in);
- a **Sources** tab is added to the bottom navigation with installed sources
  and a searchable extension catalog (installs use the app bridge);
- branding is Yashi (title/manifest).

The web UI is a Rust/wasm app built with `trunk` (wasm-bindgen 0.2.129,
dart-sass 1.106.1, wasm-opt 133). The server is cross-compiled with NDK r26d and Rust 1.99.1, linked with
`-Wl,-z,max-page-size=16384` so all native libraries run on 16 KB page-size
devices (Android 15+ tablets/phones). The web dist is embedded into the server binary, so the APK
only needs the resulting `libtanoshi.so`.
