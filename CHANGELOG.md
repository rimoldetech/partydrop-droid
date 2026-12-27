# Changelog

All notable changes to this project will be documented in this file.

## [Unreleased]

## [1.0.2.0] - 2026-12-27

### Changed

- The app checks that its port is free before it starts anything, and stops with a message when another app has it.
- The release checks compare each APK's certificate with the real release certificate, now in `app/release-cert.sha256`. They used to refuse only the test key.
- The changelog is `CHANGELOG.md` instead of `changes.md`, in the Keep a Changelog format, since that sorts changes by kind and links each version to its code. Entries that had only a date are now under the version they first shipped in.

### Fixed

- A failed check of the finished APKs now stops the release. It was piped into `tee` for the run's summary, and a pipe only reports its last command, so the check could fail and the APKs still went out. Every release so far has been compared by hand and is signed with the right key.
- The daily cloudflared run goes red when its planning step fails, for the same reason. It looked like a day with nothing to do.
- Entries are newest first again: 1.0.1.0 sat below 1.0.0.0, and 1.0.0.0 sat above the later entries, so the file read out of order once the 1.0.1.1 entry went on top.

### Security

- The tunnel can't put another app on the internet any more. It used to start before copyparty had its port, so with the port taken, the public link led to whatever app was listening there, the app said Running, and the login for a server that never started was copied.
- Thumbnails are only made of JPEG, PNG and GIF files. The Pillow in the app, 11.0.0, is the newest there is for Android, and it has known memory bugs in its readers for rarer types, like PSD (CVE-2026-25990). Pillow goes by a file's content, so anyone who could upload could reach those with a file named .jpg. BMP, TIFF and other types get a plain icon now, and still upload and download as before.

## [1.0.1.1] - 2026-12-20

### Changed

- Bundles cloudflared 2026.12.2 (was 2026.12.0), since Cloudflare released a newer one. Built for Android from Cloudflare's unmodified source. Cloudflare's notes: https://github.com/cloudflare/cloudflared/releases/tag/2026.12.2
- The app itself is the same as 1.0.1.0, since the cloudflared update workflow made this release.

## [1.0.1.0] - 2026-12-15

### Added

- "cloudflared update" workflow, daily, so cloudflared stays current without a release by hand each time, as planned in the spec. When Cloudflare's newest cloudflared is newer than the latest release's and a day old (no wait when its notes mention a CVE or security, or with "Release now" ticked by hand), it builds the latest release's tag with it, tests it (unit tests, the emulator smoke test, and a real tunnel that must work), tags the next version (fourth number plus one), builds and signs it with the `cloudflared-release` environment (no approval, main only), publishes it as the latest, and opens a bump pull request to main.
- `tools/cloudflared_update_plan.sh`, which decides whether a cloudflared release is due, and `tools/cloudflared_bump.sh`, which sets `cloudflared.version` and adds the `changes.md` entry.
- Dry runs of the cloudflared update workflow: by hand with "Dry run" ticked, and on pushes to claude/ branches that change the workflow.

### Changed

- With the tunnel on, copyparty uploads in 1 MiB requests (`u2sz: 1`), the same as the partydrop scripts 2.0.2. A `u2sz` line in Custom settings overrides it.
- The tunnel is back on cloudflared's default protocol, the same as the scripts: QUIC, falling back to HTTP/2 by itself when QUIC can't connect. 1.0.0.0 forced HTTP/2 to work around the dropped uploads, which turned out to be the request size.
- Copy all copies the newest part of a long log (about 200,000 characters) and says so, since a longer one crashed the app. Share has all of it.
- The build, signing, checks, attestation, upload and notes moved into `release-build.yml`, since the Release workflow and the cloudflared update workflow share them.
- The Release workflow refuses a tag whose cloudflared is older than the latest release's, since that means a bump pull request isn't merged yet.

### Fixed

- Uploads through the tunnel no longer stall and retry when several run at once, a bug found testing 1.0.0.0. The 1 MiB requests above are the fix.
- Share on the Log screen sends the log as a file, so a long log no longer crashes the app. Also found testing 1.0.0.0.
- Screens make room for the keyboard, so what you're typing in Custom settings or the port field stays in view. Also found testing 1.0.0.0.

## [1.0.0.0] - 2026-12-13

### Added

- First release of partydrop for Android: it turns a phone running Android 11 or newer into a temporary [copyparty](https://github.com/9001/copyparty) file server, with an optional Cloudflare quick tunnel for people outside your network.
- Every option the partydrop scripts have, as switches and fields: tunnel, only this phone, port, offline, copy login, reuse login, and your own copyparty settings.
- Home screen with Start and Stop, links and QR codes for the tunnel and for this network, and the login to copy or share. The notification has Stop and Copy login too.
- Its own folder picker, so the top of internal storage, Download and SD cards can be shared, and New folder makes one. The app never makes a folder by itself.
- Live Log screen in colour: copyparty's own colours, and the scripts' colours for the app's lines (info cyan, success green, "Warning:" yellow, "Error:" red). Copy all and Share give plain text.
- Downloads the latest copyparty on each start unless Offline is on, checked against GitHub's sha256. Stops with a link to the advisory when copyparty reports a known security problem, and "Update and start" fetches the fixed copyparty even with Offline on, the same as the scripts.
- Bundles cloudflared 2026.12.0, built for Android from Cloudflare's unmodified source. The tunnel uses HTTP/2, which holds up better on phones than cloudflared's default QUIC.
- Warns on the Home screen and in the Log when the tunnel is on over mobile data or a metered Wi-Fi, since everything through the tunnel counts against the data plan.
- System, light or dark theme, with Material You colours as an option.
- Says when a new version is out, with a link. With "Download and install updates" on (off by default, so Obtainium users can leave it off), it offers the APK too.
- Four-part versions: the fourth number goes up for releases that only bring a newer cloudflared.
- APKs for arm64-v8a (nearly every phone) and x86_64 (emulators; largely untested on real hardware), each with a signed build provenance attestation.

## [1.0.0.0-rc2] - 2026-12-13

### Added

- "Watch your data" notice on Home, and a warning in the Log at start, when the tunnel is on over mobile data or a metered Wi-Fi. Came out of testing 1.0.0.0-rc1.
- The Release workflow names the release "partydrop for Android X" and writes its notes with `tools/release_notes.sh`, since the v1.0.0.0-rc1 release came out with empty notes. They have the `changes.md` entry for the version, a pre-release line for an rc, which APK to get and the cloudflared version, and a link to the changes since the previous release. Same approach as the partydrop scripts.
- The Release workflow fails before building if `changes.md` has no entry for the version, or if the release's pre-release box doesn't match the tag.
- The 1.0.0.0 entry above, written for people installing the app.
- Smoke test: a fake advisory served to the emulator checks the advisory stop and Update and start. The tunnel must register over http2, and a 32 MB upload goes through it.

### Changed

- The tunnel uses HTTP/2 (`protocol: http2`) instead of QUIC, since uploads to the phone through QUIC stalled and the browser dropped chunks part way ("client d/c during binary post", "Incoming request ended abruptly"). Found testing 1.0.0.0-rc1.

### Fixed

- After a security advisory stop, "Update and start" goes online once for copyparty even with Offline on, and only starts with a newer copyparty. If none is out yet it says the fix may not be released, instead of looping on "start again". The advisory message says when Offline is on. Found testing 1.0.0.0-rc1.

## [1.0.0.0-rc1] - 2026-12-13

### Changed

- Versions are X.Y.Z.C: X.Y.Z is the app, and C counts releases that only bring a newer cloudflared, so one of those is easy to tell from a release made by a person, and shows the app itself didn't change. Releases made by hand end in .0. Done before the first release so 1.0.0.0 is the first version anyone installs.
- `gradle.properties` keeps the three-part app version. Builds show four parts (test builds `1.0.0.0-test`, releases the tag's version).
- New versionCode: X*10^8 + Y*10^6 + Z*10^4 + C*100 + rc (99 for a final), so a cloudflared-only release sits above its app release and below the next app version's rcs.
- The update check compares four parts, and treats a three-part version as .0.
- The Release workflow takes `vX.Y.Z.0` or `vX.Y.Z.0-rcN` and refuses .1 and up, since those are for cloudflared-only releases.
- `tools/check_release_apk.sh` also checks the versionCode against the version.
- The release rehearsal in the app workflow builds with an rc version, since that's what a release passes.
- The Release workflow reads the Gradle cache that builds on main wrote (never writing it), so it rarely needs to look anything up.
- Google's Maven repository is only asked about `com.android`, `com.google` and `androidx` packages.

### Fixed

- The Release workflow runs `testArm64DebugUnitTest`, since AGP 9 only makes unit tests for the debug build. The v1.0.0-rc1 Release run failed on `testArm64ReleaseUnitTest`, which didn't exist.
- When the first Gradle step fails, the retry waits 60 seconds and asks the repositories again with `--refresh-dependencies`; before, it reused Gradle's remembered "not found". The first v1.0.0-rc1 Release run failed that way, when Maven Central briefly answered "not found" for the Kotlin Compose plugin and the retry repeated that answer.

## [1.0.0-rc1] - 2026-12-13

### Added

- Version 1.0.0, starting with release candidates, since the app is ready for its first one.
- Release workflow, run by hand on a tag after its GitHub release is published. It checks the tag matches `gradle.properties`, builds both APKs with the release key from the `release` environment (which needs an approval), checks them, attests their build provenance, and attaches them to the release with `gh release upload --clobber`.
- `tools/check_release_apk.sh`: each release APK must be `tech.rimolde.partydrop` at the tag's version, verify, and not be signed with the test key. It prints the certificate's SHA-256 to the run summary.
- The app workflow rehearses the release build on every push, signed with the test key, and makes sure the check refuses that key.
- README: installing from Releases, verifying the attestation, setting up the signing key, and making a release.
- New log lines for "Tunnel up" and "Ready" when copyparty answers.
- The Log shows copyparty's colours, adjusted to read well in light and dark themes. The app's own lines use the scripts' colours: info cyan, success green, "Warning:" yellow, "Error:" red. cloudflared's ERR and WRN are red and yellow. Other terminal codes (`[A` and the like) are stripped, and Copy all and Share give plain text.

### Changed

- The app has its own folder picker in place of Android's, which refused the top of storage, Download and SD card tops. It lists storage roots, has New folder, and shows why a folder can't be shared.
- The Tunnel / This network switch fills the card's width and keeps each label on one line, since it looked rough when testing 0.1.0 on a phone.

### Fixed

- A stop no longer claims copyparty has a security advisory, a bug found testing 0.1.0 on a phone. The advisory cache file copyparty keeps after every check was being read as an advisory; now only copyparty's exit code 112 means one, the same as the scripts. "Read the advisory" opens copyparty's advisories page.

### Security

- The release key reaches the build only through environment variables the Release workflow sets. Without them a release build is unsigned; it is never signed with the test key.

## [0.1.0] - 2026-12-12

### Added

- First build of the app, for hands-on testing. Test builds only.
- Kotlin + Jetpack Compose app, Android 11 and newer, arm64-v8a and x86_64.
- copyparty runs in Python (Chaquopy 17.2, Python 3.13) inside a foreground service in its own process. copyparty is downloaded from its releases and checked against GitHub's sha256 digest.
- cloudflared from this repo's Android build is bundled as `libcloudflared.so`. The tunnel is optional and the server carries on without it if it fails.
- Home (start, stop, links, QR, login), Log (live), Settings (every script flag, theme, Material You, update downloads), Custom copyparty settings, About (versions, credits, trademarks).
- Same config, login format, security advisory check and update rules as the partydrop scripts. Everything the app writes stays in its private storage.
- Test builds are `tech.rimolde.partydrop.test`, signed with a throwaway key in `app/test-signing.jks`.
- "app" workflow: unit tests, lint, test APKs as artifacts, and an emulator smoke test on Android 11 and 15 that downloads, uploads, restarts and tries a tunnel.
- Stopping sends copyparty's Ctrl+C to its own thread and closes the tunnel first. A crash on any thread is written to the Log before the server goes.
- `tools/build_cloudflared.sh` builds cloudflared for Android (arm64-v8a, x86_64) from Cloudflare's source with their Makefile, `TARGET_OS=android`, the NDK's compiler and cgo, stripped of debug symbols. The app depends on cloudflared working inside Android, which Cloudflare's own builds don't, so this was proven before any app code was written.
- `tools/test_cloudflared_tunnel.sh` runs a build in an emulator, starts a quick tunnel the way the partydrop scripts do, and fetches a file back through the trycloudflare.com link.
- "cloudflared for Android" workflow: builds both, checks they're linked for Android, and runs the tunnel test on Android 11 and 15, plus Cloudflare's own Linux build as a control that should fail its DNS lookups.
- cloudflared pinned at 2026.12.0, minimum Android API 30 in `gradle.properties`.

### Changed

- The cloudflared build moved into a reusable workflow, cached by version.

[Unreleased]: https://github.com/rimoldetech/partydrop-droid/compare/v1.0.2.0...HEAD
[1.0.2.0]: https://github.com/rimoldetech/partydrop-droid/compare/v1.0.1.1...v1.0.2.0
[1.0.1.1]: https://github.com/rimoldetech/partydrop-droid/compare/v1.0.1.0...v1.0.1.1
[1.0.1.0]: https://github.com/rimoldetech/partydrop-droid/compare/v1.0.0.0...v1.0.1.0
[1.0.0.0]: https://github.com/rimoldetech/partydrop-droid/releases/tag/v1.0.0.0
[1.0.0.0-rc2]: https://github.com/rimoldetech/partydrop-droid/compare/v1.0.0.0-rc1...v1.0.0.0-rc2
[1.0.0.0-rc1]: https://github.com/rimoldetech/partydrop-droid/compare/e858bbd680da0079f2b3fabfd3a36949829d9a6a...v1.0.0.0-rc1
[1.0.0-rc1]: https://github.com/rimoldetech/partydrop-droid/compare/2ed2135f26bb56a2b14c041a90926ee0b0267354...e858bbd680da0079f2b3fabfd3a36949829d9a6a
[0.1.0]: https://github.com/rimoldetech/partydrop-droid/commits/2ed2135f26bb56a2b14c041a90926ee0b0267354
