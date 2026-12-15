<div align="center">

<img src="design/FileLens%20Brand/filelens_icon_512_rounded.png" alt="" width="96" height="96">

# FileLens

**A file manager for Android that shows you what's inside a file before you open or share it.**

Website: **https://filelens.net**

[![Android CI](https://github.com/andybuki/filelens/actions/workflows/android-ci.yml/badge.svg)](https://github.com/andybuki/filelens/actions/workflows/android-ci.yml)
[![License: GPL v3](https://img.shields.io/badge/license-GPL--3.0-7C2FCC.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84.svg)](#build-from-source)

<a href="https://play.google.com/store/apps/details?id=app.com.filelens&referrer=utm_source%3Dgithub%26utm_medium%3Dreadme"><img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="72"></a>

No ads · No trackers · No account · Works offline

</div>

<p align="center">
  <img src="store/screenshots/out/1.png" alt="Inspector with trust score" width="19%">
  <img src="store/screenshots/out/2.png" alt="Home screen" width="19%">
  <img src="store/screenshots/out/3.png" alt="Storage usage" width="19%">
  <img src="store/screenshots/out/4.png" alt="Privacy promise" width="19%">
  <img src="store/screenshots/out/5.png" alt="Search" width="19%">
</p>

## Why FileLens

Photos carry the exact GPS location where they were taken. Office files keep
author names, tracked changes and hidden sheets. A "wedding_invitation.jpg"
sent in a chat can be an Android app. FileLens shows this before you open or
share the file, and removes the hidden data in one tap. Everything happens on
your device.

## Features

**Inspector**
- Real file type from magic bytes, so a `.jpg` that is really an APK is flagged.
- Explainable risk cards (*what was found, why it matters, what to do*) and a local trust score. Heuristic, not an antivirus.
- Images: EXIF with GPS, camera, dates. Documents: DOCX/XLSX/PPTX revisions, hidden sheets, macros, external links. PDF: JavaScript, embedded files, encryption.
- APK: permissions, signatures, debug flags, trackers, native libraries.
- Archives (ZIP, RAR, 7z, TAR, JAR, APK, EPUB) browsed without extracting; SQLite, JSON, XML, YAML, `.env` with a secrets scan; hex viewer and entropy.

**Privacy**
- Safe Share: strips EXIF/GPS from photos, document properties (author, company, dates, custom properties) from DOCX/XLSX/PPTX, and the Info dictionary and XMP metadata from PDF before sharing. Comments and tracked changes are flagged but not removed.
- "Share without location" and "Inspect with FileLens" entries in Android's share menu, usable without opening the file manager.
- Batch privacy audit of a folder, reports in Markdown or JSON.

**File manager**
- Dual-pane commander on tablets and Samsung DeX, keyboard and F-key shortcuts.
- Recycle bin with undo, hidden vault, batch rename with regex, duplicate finder (SHA-256), file and folder compare.
- FTP, SFTP and SMB; home-screen widget; Material You and a free dark theme.
- 15 languages.

## Privacy

FileLens has no servers, no analytics and no advertising SDKs. Files are read
and changed only on your device; network access is used only for remote
servers you add yourself. See the [privacy policy](PRIVACY_POLICY.md).

There is also a browser version of the photo and fake-file check:
[FileLens Check](https://check.filelens.net/) ([source](https://github.com/andybuki/filelens-check)).

## Build from source

Requirements: JDK 17 and the Android SDK (API 36). Android Studio works out of the box.

```bash
git clone https://github.com/andybuki/filelens.git
cd filelens
./gradlew assemblePlayDebug      # app/build/outputs/apk/play/debug/app-play-debug.apk
./gradlew assembleFdroidRelease  # the build F-Droid makes (no Google libraries)
./gradlew testPlayDebugUnitTest testFdroidDebugUnitTest   # unit tests
./gradlew lintPlayDebug lintFdroidDebug                   # Android lint
```

There are two distribution flavours. `play` is the Google Play build: it uses
Play In-App Review and loads Roboto through the Google Fonts provider in Play
services. `fdroid` contains no Google Play code: there is no review prompt and
the fonts are bundled. Flavour-specific code is in `app/src/play/` and
`app/src/fdroid/`. See [fdroid/README.md](fdroid/README.md) for F-Droid notes.

## Project structure

```
app/src/main/java/com/filelens/commander/
├── ui/          Jetpack Compose screens, components, theme (phone + tablet layouts)
├── viewmodel/   Screen state
├── domain/      Models and use cases (trust score, secret scanner, ...)
├── inspector/   One inspector per format (image, PDF, Office, APK, ZIP, SQLite, ...)
├── detector/    Magic-bytes file type detection
├── vfs/         Virtual file system: local files, archive entries, remote servers
├── data/        Settings, bookmarks, encrypted credentials
├── di/          Hilt modules
└── widget/      Home-screen widget
app/src/main/play/   Play Store listing in 15 languages (published by CI)
app/src/play/        Google Play flavour: In-App Review, downloadable Google Fonts
app/src/fdroid/      F-Droid flavour: no-op review, bundled Roboto / Roboto Mono
fastlane/            F-Droid listing, generated from the Play listing (fdroid/sync-fastlane.py)
fdroid/              Draft F-Droid metadata and submission notes
design/              Design system: tokens, brand assets, UI kit prototypes
store/               Screenshot generator and store assets
```

Kotlin, Jetpack Compose, Material 3, Hilt, Coroutines/Flow, Coil. Min SDK 26, target SDK 36.
See [ROADMAP.md](ROADMAP.md) for what is done and what is next.

## Contributing

Bug reports, translations and pull requests are welcome. Please read
[CONTRIBUTING.md](CONTRIBUTING.md) first. Report security problems privately,
as described in [SECURITY.md](SECURITY.md).

## License

FileLens is free software under the [GNU General Public License v3.0](LICENSE).
You may use, study, share and modify it; distributed copies and derivatives
must stay under the same license with their source code available.

Roboto fonts in `design/fonts` are under their own licenses (Apache 2.0 / SIL OFL).
Google Play and the Google Play logo are trademarks of Google LLC.
