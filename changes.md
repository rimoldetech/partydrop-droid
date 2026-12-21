# Changes

2026.12.21 - changes.md order

* Entries are newest first again: 1.0.1.0 sat below 1.0.0.0, and 1.0.0.0 sat above the later entries

Reasons for changes: the file read out of order once the 1.0.1.1 entry went on top.

2026.12.20 - 1.0.1.1, cloudflared 2026.12.2

* Bundles cloudflared 2026.12.2 (was 2026.12.0), built for Android from Cloudflare's unmodified source. Cloudflare's notes: https://github.com/cloudflare/cloudflared/releases/tag/2026.12.2
* The app itself is the same as 1.0.1.0

Reasons for changes: a newer cloudflared. The cloudflared update workflow made this release.

2026.12.15 - 1.0.1.0, tunnel uploads, log sharing and keyboard fixes

* Share on the Log screen sends the log as a file, so a long log no longer crashes the app
* Copy all copies the newest part of a long log (about 200,000 characters) and says so; Share has all of it
* Screens make room for the keyboard, so what you're typing in Custom settings or the port field stays in view
* Uploads through the tunnel no longer stall and retry when several run at once: with the tunnel on, copyparty uploads in 1 MiB requests (`u2sz: 1`), the same as the partydrop scripts 2.0.2. A `u2sz` line in Custom settings overrides it
* The tunnel is back on cloudflared's default protocol, the same as the scripts: QUIC, falling back to HTTP/2 by itself when QUIC can't connect. 1.0.0.0 forced HTTP/2 to work around the dropped uploads, which turned out to be the request size

Reasons for changes: bugs found testing 1.0.0.0.

2026.12.14 - Automatic cloudflared releases

* "cloudflared update" workflow, daily: when Cloudflare's newest cloudflared is newer than the latest release's and a day old (no wait when its notes mention a CVE or security, or with "Release now" ticked by hand), it builds the latest release's tag with it, tests it (unit tests, the emulator smoke test, and a real tunnel that must work), tags the next version (fourth number plus one), builds and signs it with the `cloudflared-release` environment (no approval, main only), publishes it as the latest, and opens a bump pull request to main
* `tools/cloudflared_update_plan.sh` decides whether a release is due; `tools/cloudflared_bump.sh` sets `cloudflared.version` and adds the `changes.md` entry
* The build, signing, checks, attestation, upload and notes moved into `release-build.yml`, shared by the Release workflow and the cloudflared update workflow
* The Release workflow refuses a tag whose cloudflared is older than the latest release's, which means a bump pull request isn't merged yet
* Dry runs: by hand with "Dry run" ticked, and on pushes to claude/ branches that change the workflow

Reasons for changes: so cloudflared stays current without a release by hand each time, as planned in the spec.

2026.12.13 - 1.0.0.0, first release

* First release of partydrop for Android: it turns a phone running Android 11 or newer into a temporary [copyparty](https://github.com/9001/copyparty) file server, with an optional Cloudflare quick tunnel for people outside your network
* Every option the partydrop scripts have, as switches and fields: tunnel, only this phone, port, offline, copy login, reuse login, and your own copyparty settings
* Home screen with Start and Stop, links and QR codes for the tunnel and for this network, and the login to copy or share. The notification has Stop and Copy login too
* Its own folder picker, so the top of internal storage, Download and SD cards can be shared, and New folder makes one. The app never makes a folder by itself
* Live Log screen in colour: copyparty's own colours, and the scripts' colours for the app's lines (info cyan, success green, "Warning:" yellow, "Error:" red). Copy all and Share give plain text
* Downloads the latest copyparty on each start unless Offline is on, checked against GitHub's sha256. Stops with a link to the advisory when copyparty reports a known security problem, and "Update and start" fetches the fixed copyparty even with Offline on, the same as the scripts
* Bundles cloudflared 2026.12.0, built for Android from Cloudflare's unmodified source. The tunnel uses HTTP/2, which holds up better on phones than cloudflared's default QUIC
* Warns on the Home screen and in the Log when the tunnel is on over mobile data or a metered Wi-Fi, since everything through the tunnel counts against the data plan
* System, light or dark theme, with Material You colours as an option
* Says when a new version is out, with a link. With "Download and install updates" on (off by default, so Obtainium users can leave it off), it offers the APK too
* Four-part versions: the fourth number goes up for releases that only bring a newer cloudflared
* APKs for arm64-v8a (nearly every phone) and x86_64 (emulators; largely untested on real hardware), each with a signed build provenance attestation

Reasons for changes: first release.

2026.12.13 - Tunnel uploads, advisory with Offline on, mobile data warning

* The tunnel uses HTTP/2 (`protocol: http2`) instead of QUIC. Through QUIC, uploads to the phone stalled and the browser dropped chunks part way ("client d/c during binary post", "Incoming request ended abruptly")
* After a security advisory stop, "Update and start" goes online once for copyparty even with Offline on, and only starts with a newer copyparty. If none is out yet it says the fix may not be released, instead of looping on "start again". The advisory message says when Offline is on
* "Watch your data" notice on Home, and a warning in the Log at start, when the tunnel is on over mobile data or a metered Wi-Fi
* Smoke test: a fake advisory served to the emulator checks the advisory stop and Update and start; the tunnel must register over http2, and a 32 MB upload goes through it

Reasons for changes: found testing 1.0.0.0-rc1.

2026.12.13 - Release notes from changes.md

* The Release workflow names the release "partydrop for Android X" and writes its notes with `tools/release_notes.sh`: the `changes.md` entry for the version, a pre-release line for an rc, which APK to get and the cloudflared version, and a link to the changes since the previous release. Same approach as the partydrop scripts
* Before building, it fails if `changes.md` has no entry for the version, or if the release's pre-release box doesn't match the tag
* The 1.0.0.0 entry above, written for people installing the app

Reasons for changes: the v1.0.0.0-rc1 release came out with empty notes.

2026.12.13 - Four-part versions

* Versions are X.Y.Z.C: X.Y.Z is the app, and C counts releases that only bring a newer cloudflared. Releases made by hand end in .0, so the first is 1.0.0.0
* `gradle.properties` keeps the three-part app version; builds show four parts (test builds `1.0.0.0-test`, releases the tag's version)
* New versionCode: X*10^8 + Y*10^6 + Z*10^4 + C*100 + rc (99 for a final), so a cloudflared-only release sits above its app release and below the next app version's rcs
* The update check compares four parts, and treats a three-part version as .0
* The Release workflow takes `vX.Y.Z.0` or `vX.Y.Z.0-rcN` and refuses .1 and up, which are for cloudflared-only releases
* `tools/check_release_apk.sh` also checks the versionCode against the version

Reasons for changes: so a cloudflared-only release is easy to tell from one made by a person, and shows the app itself didn't change. Done before the first release so 1.0.0.0 is the first version anyone installs.

2026.12.13 - Release workflow: unit test task

* The Release workflow runs `testArm64DebugUnitTest`: AGP 9 only makes unit tests for the debug build, so `testArm64ReleaseUnitTest` didn't exist
* The release rehearsal in the app workflow builds with an rc version, the way a release passes one

Reasons for changes: the v1.0.0-rc1 Release run failed on the missing task.

2026.12.13 - Build fix for the Release workflow

* The Release workflow reads the Gradle cache that builds on main wrote (never writing it), so it rarely needs to look anything up
* When the first Gradle step fails, the retry waits 60 seconds and asks the repositories again with `--refresh-dependencies`; before, it reused Gradle's remembered "not found"
* Google's Maven repository is only asked about `com.android`, `com.google` and `androidx` packages

Reasons for changes: the first v1.0.0-rc1 Release run failed when Maven Central briefly answered "not found" for the Kotlin Compose plugin, and the retry repeated that answer.

2026.12.13 - 1.0.0-rc1, release workflow

* Version 1.0.0, starting with release candidates
* Release workflow, run by hand on a tag after its GitHub release is published. It checks the tag matches `gradle.properties`, builds both APKs with the release key from the `release` environment (which needs an approval), checks them, attests their build provenance, and attaches them to the release with `gh release upload --clobber`
* The release key reaches the build only through environment variables the Release workflow sets. Without them a release build is unsigned; it is never signed with the test key
* `tools/check_release_apk.sh`: each release APK must be `tech.rimolde.partydrop` at the tag's version, verify, and not be signed with the test key. It prints the certificate's SHA-256 to the run summary
* The app workflow rehearses the release build on every push, signed with the test key, and makes sure the check refuses that key
* README: installing from Releases, verifying the attestation, setting up the signing key, and making a release

Reasons for changes: the app is ready for its first release candidate.

2026.12.13 - Fixes from the first round of phone testing

* A stop no longer claims copyparty has a security advisory: only copyparty's exit code 112 means one, the same as the scripts. The advisory cache file copyparty keeps after every check was being read as an advisory. "Read the advisory" opens copyparty's advisories page.
* The app has its own folder picker in place of Android's, which refused the top of storage, Download and SD card tops. It lists storage roots, has New folder, and shows why a folder can't be shared.
* New log lines for "Tunnel up" and "Ready" when copyparty answers
* The Tunnel / This network switch fills the card's width and keeps each label on one line
* The Log shows copyparty's colours, adjusted to read well in light and dark themes. The app's own lines use the scripts' colours: info cyan, success green, "Warning:" yellow, "Error:" red. cloudflared's ERR and WRN are red and yellow. Other terminal codes (`[A` and the like) are stripped; Copy all and Share give plain text.

Reasons for changes: bugs and rough edges found testing 0.1.0 on a phone.

2026.12.12 - First app build (0.1.0, test builds only)

* Kotlin + Jetpack Compose app, Android 11 and newer, arm64-v8a and x86_64
* copyparty runs in Python (Chaquopy 17.2, Python 3.13) inside a foreground service in its own process; copyparty is downloaded from its releases and checked against GitHub's sha256 digest
* cloudflared from this repo's Android build is bundled as `libcloudflared.so`; the tunnel is optional and the server carries on without it if it fails
* Home (start, stop, links, QR, login), Log (live), Settings (every script flag, theme, Material You, update downloads), Custom copyparty settings, About (versions, credits, trademarks)
* Same config, login format, security advisory check and update rules as the partydrop scripts; everything the app writes stays in its private storage
* Test builds are `tech.rimolde.partydrop.test`, signed with a throwaway key in `app/test-signing.jks`
* "app" workflow: unit tests, lint, test APKs as artifacts, and an emulator smoke test on Android 11 and 15 that downloads, uploads, restarts and tries a tunnel
* cloudflared build moved into a reusable workflow, cached by version
* Stopping sends copyparty's Ctrl+C to its own thread and closes the tunnel first; a crash on any thread is written to the Log before the server goes

Reasons for changes: first build of the app for hands-on testing.

2026.12.12 - cloudflared build test

* `tools/build_cloudflared.sh` builds cloudflared for Android (arm64-v8a, x86_64) from Cloudflare's source with their Makefile, `TARGET_OS=android`, the NDK's compiler and cgo, stripped of debug symbols
* `tools/test_cloudflared_tunnel.sh` runs a build in an emulator, starts a quick tunnel the way the partydrop scripts do, and fetches a file back through the trycloudflare.com link
* "cloudflared for Android" workflow: builds both, checks they're linked for Android, and runs the tunnel test on Android 11 and 15, plus Cloudflare's own Linux build as a control that should fail its DNS lookups
* cloudflared pinned at 2026.12.0, minimum Android API 30 in `gradle.properties`

Reasons for changes: the app depends on cloudflared working inside Android, which Cloudflare's own builds don't. This proves it before any app code is written.
