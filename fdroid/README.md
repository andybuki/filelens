# F-Droid

This folder holds what is needed to get FileLens into the main F-Droid
repository. Nothing here has been submitted yet.

- `metadata/app.com.filelens.yml`: build recipe for
  [fdroiddata](https://gitlab.com/fdroid/fdroiddata).
- `sync-fastlane.py`: generates the F-Droid store listing in
  `fastlane/metadata/android/` from the Play listing.

## How the F-Droid build differs

The app has a `distribution` flavour dimension:

| | `play` (Google Play) | `fdroid` (F-Droid) |
|---|---|---|
| Rating prompt | Play In-App Review (`com.google.android.play:review-ktx`) | none (`ReviewLauncher` no-op, no review counters stored) |
| Fonts | Roboto / Roboto Mono downloaded through the Google Fonts provider in Play services (`ui-text-google-fonts`) | Roboto 3.015 and Roboto Mono 3.001 variable fonts bundled in `app/src/fdroid/res/font/` (SIL OFL 1.1, licence texts in `app/src/fdroid/assets/licenses/`) |
| Gradle Play Publisher | publish tasks enabled | disabled, so no publish tasks and no credentials needed |

Everything else, including the application ID `app.com.filelens` and the
version, is the same. F-Droid signs its APKs with its own key, so users cannot
update an F-Droid install with a Play APK, or the other way round, without
uninstalling first. This is normal for F-Droid.

The Play build is unchanged apart from task names. `dependenciesInfo.includeInApk`
is now off for all builds. That block is encrypted with a Google key and
F-Droid asks apps to drop it. Play gets an AAB, where `includeInBundle` stays on.

Commands (the F-Droid build server runs `assembleFdroidRelease`):

```bash
./gradlew assembleFdroidRelease
./gradlew testFdroidDebugUnitTest lintFdroidDebug
```

CI (`.github/workflows/android-ci.yml`, job "F-Droid build") builds the fdroid
APK, fails if it contains `com.google.android.gms`, `com.google.android.play`
or Firebase classes, and checks that `fastlane/` matches the Play listing.

## Decide before submitting: RAR support (junrar)

RAR browsing uses [junrar](https://github.com/junrar/junrar). junrar is
derived from RARLAB's UnRAR source and is under the **UnRAR licence**. That
licence forbids using the code to recreate the RAR compression algorithm, so it
is not an OSI/FSF free licence. F-Droid treats it as non-free:

- `fdroid scanner` (fdroidserver 2.4.6) run on this repository with
  `gradle: [fdroid]` reports exactly one problem:
  `Found usual suspect 'libs.junrar: com.github.junrar:junrar'`. Its binary
  scan of `app-fdroid-release-unsigned.apk` finds 97 problems, all of them
  `com/github/junrar/*` classes. The Play APK has the same 97 plus 6 Google
  Play classes.
- Other file managers in F-Droid remove it. Amaze's recipe says "junrar and
  cloudrail are stubs", and Material Files builds without its `nonfree` code.

Options:

1. **Drop RAR from the fdroid flavour (recommended, most likely accepted).**
   Make junrar `playImplementation` only, move `vfs/RarEntryNode.kt` to
   `app/src/play/`, and add a stub in `app/src/fdroid/` whose `fromFile()`
   returns `null`. `FileListViewModel` refers to `RarEntryNode` in three
   places. RAR files would still be *detected* by magic bytes (that code does
   not use junrar), but could not be browsed. The fdroid listing text must
   then stop mentioning RAR browsing. The README currently lists RAR, and the
   Play description does not.
2. **Keep junrar and ask for an anti-feature.** The `NonFreeDep` anti-feature
   means "depends on other non-free *apps*", not bundled non-free code, so it
   does not fit. The F-Droid main repo does not normally accept bundled
   non-free libraries. Expect the merge request to be refused, or to be asked
   for option 1. It is still possible to ask the reviewers first in the merge
   request or on the F-Droid forum.
3. **Replace junrar with a free RAR reader.** For example, libarchive's RAR
   reader is BSD-licensed and clean-room, but it would need JNI/NDK work.
   This keeps the feature in both builds but is a larger project.

Until this is decided the fdroid build still contains junrar. Nothing was
removed.

## Other dependency notes

Checked with `./gradlew :app:dependencies --configuration fdroidReleaseRuntimeClasspath`
and `fdroid scanner`:

- No Play services, Play Core, Firebase or GMS in the fdroid flavour. Before
  this change, `review-ktx` pulled in `play-services-basement`,
  `play-services-tasks` and `play:core-common`.
- `androidx.security:security-crypto` brings Google Tink
  (`com.google.crypto.tink`). That is Apache-2.0 and fine for F-Droid. The
  `com.google.*` namespace alone is not a problem.
- `com.google.accompanist:accompanist-drawablepainter` (via Coil), Hilt/Dagger,
  Guava/Gson: Apache-2.0, fine.
- smbj (Apache-2.0) with Bouncy Castle (MIT-style), mbassador (MIT), jsch
  (mwiede fork, BSD), commons-net / commons-compress (Apache-2.0), xz (public
  domain / 0BSD): fine.
- Repositories: only `google()`, `mavenCentral()` and the Gradle plugin
  portal, which F-Droid allows.
- The Gradle Play Publisher and Kover plugins are build-time only and free.
  They do not end up in the APK.

## Listing text (fastlane)

F-Droid reads the store listing from `fastlane/metadata/android/<locale>/`.
The source of truth stays in `app/src/main/play/` (Gradle Play Publisher
format), and `sync-fastlane.py` converts it:

| Play (GPP) | fastlane (F-Droid) |
|---|---|
| `listings/<loc>/title.txt` | `<loc>/title.txt` |
| `listings/<loc>/short-description.txt` | `<loc>/short_description.txt` |
| `listings/<loc>/full-description.txt` | `<loc>/full_description.txt` |
| `release-notes/<loc>/production.txt` | `<loc>/changelogs/<versionCode>.txt` |
| `listings/en-US/graphics/icon/1.png` | `en-US/images/icon.png` |
| `listings/en-US/graphics/feature-graphic/1.png` | `en-US/images/featureGraphic.png` |
| `store/screenshots/out/N.png` | `en-US/images/phoneScreenshots/N.png` |

After changing the Play listing or release notes, run
`python3 fdroid/sync-fastlane.py` and commit `fastlane/`. CI runs it with
`--check`. Changelogs of older versions stay in place.

Things in the Play text you may want to word differently for F-Droid. If so,
fastlane would need its own copy, or the script would need override files:

- en-US: "No data collected, as declared in Play's Data safety section."
- en-US: "No analytics beyond crash reporting." There is no crash reporter in
  the code (that refers to Play's own vitals), so on F-Droid this reads as if
  the app reports crashes. F-Droid reviewers check for tracking.

## Submitting to fdroiddata

Do these steps yourself. F-Droid asks submitters to disclose AI assistance in
the merge request. Say what is true: AI tools helped write code, and you are
the author and maintainer.

1. Decide the RAR question above and merge the result into `main`.
2. Tag a release that contains the fdroid flavour, for example `v1.2.3`.
   Bump `versionCode` first if Play already has the current one. Then update
   `versionName`, `versionCode`, `commit` (the tag's full commit hash; fdroiddata
   does not accept a tag name there), `CurrentVersion` and
   `CurrentVersionCode` in `metadata/app.com.filelens.yml`. Existing tags
   (`v1.0.2`) predate the flavour and will not build. `UpdateCheckMode: Tags
   ^v[0-9.]+$` and `AutoUpdateMode: Version` make F-Droid pick up later `vX.Y.Z`
   tags automatically, as long as `versionCode` in `app/build.gradle.kts`
   increases.
3. Fork https://gitlab.com/fdroid/fdroiddata on GitLab and clone your fork.
4. Copy `fdroid/metadata/app.com.filelens.yml` to `metadata/app.com.filelens.yml`
   in the fork unchanged. It has no comment header on purpose: the fdroiddata
   CI runs `fdroid rewritemeta` and fails on any formatting difference.
5. Optionally check it locally with fdroidserver installed
   (`pip install fdroidserver`):

   ```bash
   fdroid readmeta
   ```

   ```bash
   fdroid rewritemeta app.com.filelens
   ```

   ```bash
   fdroid lint app.com.filelens
   ```

   ```bash
   fdroid build -v -l app.com.filelens
   ```

   `fdroid build` needs the Android SDK and is optional. The CI pipeline on
   your merge request runs the same build.
6. Commit on a new branch, push to your fork, and open a merge request against
   `fdroid/fdroiddata` `master`. Use the "App inclusion" template and fill in
   its checklist (licence, no non-free dependencies, no tracking, and so on).
7. Answer reviewer questions in the merge request. Once merged, the app usually
   appears in the F-Droid client after the next build cycle, which takes a few
   days.

Optional later: reproducible builds (F-Droid then ships your own signature;
see `AllowedAPKSigningKeys` and `Binaries:` in the F-Droid docs), and an
"Get it on F-Droid" badge in the main README once the app is live.
