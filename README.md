# partydrop for Android

partydrop for Android turns a phone into a temporary [copyparty](https://github.com/9001/copyparty) file server, with the same options as the [partydrop scripts](https://github.com/rimoldetech/partydrop) and an optional Cloudflare quick tunnel. It's for quick transfers between a phone and whoever is nearby, with nothing to install on their side.

## What you need

- Android 11 or newer
- an arm64 phone (nearly all of them), or an x86_64 device or emulator. The x86_64 build is largely untested on real hardware.
- the internet for the first start, which downloads copyparty

## Installing

Versions have four numbers. The first three are the app itself. The fourth goes up when a release only brings a newer cloudflared, so 1.0.0.1 is the same app as 1.0.0.0 with a newer tunnel. A fix or a feature resets it: 1.0.1.0.

Download the APK for your phone from the [Releases](https://github.com/rimoldetech/partydrop-droid/releases) page: `arm64-v8a` for nearly every phone, `x86_64` for an emulator or x86 device. Open it on the phone and allow installs from whichever app opened it. Release candidates are marked as pre-releases.

Each APK comes with a signed build provenance attestation, so you can check it was built by this repo's Release workflow: `gh attestation verify partydrop-1.0.0.0-arm64-v8a.apk --repo rimoldetech/partydrop-droid`

## Installing a test build

Test builds install as "partydrop test" (`tech.rimolde.partydrop.test`), next to a release build if you have one. They're signed with a throwaway key that's in this repo, so treat them as test builds and nothing more.

1. Open the repo's Actions tab, then the latest green "app" run.
2. Download `partydrop-test-arm64-v8a` (or `partydrop-test-x86_64` for an emulator) from the run's Artifacts. You need to be signed in to GitHub for this.
3. Unzip it, copy the APK to the phone and open it. Android asks you to allow installs from whichever app opened it.

## Using it

1. Open the app, tap "Allow All files access" and turn it on for partydrop test. copyparty needs real folder paths, which is why it asks for all files and not one folder.
2. Tap "Pick folder" and pick (or make, with New folder) the folder to share. The app never creates a folder on its own; a `partydrop` folder in internal storage is a good choice. The picker is the app's own, so the top of internal storage, Download and SD cards all work. Android/data and Android/obb don't, since Android keeps every app out of those even with All files access.
3. Tap Start. The first start downloads copyparty and unpacks Python, so give it a minute.
4. Share the link, the QR code or the login from the Home screen. The notification has Stop and Copy login too.

Settings has every option the scripts have as flags: tunnel, only this phone, port, offline, copy login, reuse login, and your own copyparty settings. The Log screen is copyparty's and cloudflared's output, live.

The tunnel goes over the phone's internet connection, so on mobile data everything sent through it, both ways, counts against your plan. The app says so on the Home screen when that's the case. Sharing on Wi-Fi or your own hotspot without the tunnel doesn't use data.

With the tunnel on, copyparty uploads in 1 MiB requests (`u2sz: 1`), the same as the partydrop scripts. Cloudflare holds each upload request before passing it down the tunnel, and copyparty's uploader gives up on a request 9 seconds after it has sent it, so with bigger requests, several uploads at once kept getting dropped and retried. Uploads on your network are a little slower while the tunnel is on. A `u2sz` line in Custom settings overrides it.

Thumbnails are made of JPEG, PNG and GIF files. Other images get a plain icon, since the image library in the app is the newest there is for Android and still has known security bugs in the rarer types.

Some phones stop background apps on their own. If the server dies with the screen off, let partydrop ignore battery optimization when it asks, and see https://dontkillmyapp.com for your phone's maker.

## Making a release

### Once: set up the signing key

Android only installs an update signed with the same key as the app already installed. So this key is the app's identity for good.

1. Make the key with `keytool` (it comes with any JDK). It asks for a password; use a long one: `keytool -genkeypair -keystore partydrop-release.jks -storetype PKCS12 -alias partydrop -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=partydrop"`
2. BACK UP partydrop-release.jks AND ITS PASSWORD SOMEWHERE SAFE, OFF THIS COMPUTER. LOSE EITHER ONE AND NOBODY CAN UPDATE THE APP EVER AGAIN: THEY'D HAVE TO UNINSTALL IT AND INSTALL A NEW APP.
3. Turn it into text for GitHub: `base64 -w0 partydrop-release.jks` on Linux, `base64 -i partydrop-release.jks` on macOS, or `[Convert]::ToBase64String([IO.File]::ReadAllBytes("partydrop-release.jks"))` in PowerShell.
4. In the repo, go to Settings > Environments and make an environment named `release`. Tick "Required reviewers" and add yourself, so every release waits for your click. Under "Deployment branches and tags", pick "Selected branches and tags" and add the tag rule `v*`, so only tags can use it.
5. Add three environment secrets there: `PARTYDROP_KEYSTORE_BASE64` (the text from step 3), `PARTYDROP_KEYSTORE_PASSWORD` (the password) and `PARTYDROP_KEY_ALIAS` (`partydrop`, or whichever alias you used).

6. Put the certificate's SHA-256 in `app/release-cert.sha256`, in small letters without colons, since the Release workflow refuses an APK signed with anything else. `keytool -list -v -keystore partydrop-release.jks` shows it. The certificate is public, it's in every APK.

The key never touches the repo or branch builds. Test builds use the throwaway `app/test-signing.jks` and install as a separate app.

### Every release

1. On main, check that `partydrop.versionName` in `gradle.properties` is the app version you're releasing: three numbers, no `-rcN`. `1.0.0` is right for `v1.0.0.0-rc1` and `v1.0.0.0`. Then check `CHANGELOG.md` has an entry for the full version, headed like `## [1.0.0.0] - 2026-12-13`: the release notes are made from it, and an rc uses the same entry as its final release. Move what's under `[Unreleased]` into it, and update the links at the bottom of the file: a new line for the version, and `[Unreleased]` comparing against it. The Release workflow refuses a tag that doesn't match either one.
2. Go to Releases, draft a new release, create a new tag there on main, and publish it. Releases you make end in `.0`, like `v1.0.0.0-rc1` or `v1.0.1.0`; `.1` and up are kept for cloudflared-only releases. Tick "Set as a pre-release" for an rc, since the app only announces full releases.
3. Go to Actions, click the Release workflow, click Run workflow, pick that tag under "Use workflow from", and run it.
4. Approve the `release` environment when it asks.
5. The workflow builds from that tag, signs both APKs, checks them, attests them, and attaches them to the release. Then it names the release "partydrop for Android 1.0.0.0-rc1" (or whichever) and writes its notes from the `CHANGELOG.md` entry, with a pre-release line on top for an rc, which APK to get, and a link to everything since the previous release. The run's summary shows the signing certificate's SHA-256, which has to be the one in `app/release-cert.sha256`.

The workflow fails with a message, before building anything, if it's run on a branch, if the tag has no release yet, if the release's pre-release box doesn't match the tag, if the tag doesn't match `gradle.properties`, or if `CHANGELOG.md` has no entry for the version. It also fails if the key secrets are missing. A rerun on the same tag replaces the APKs.

### cloudflared releases

The "cloudflared update" workflow checks every day for a newer cloudflared and releases the same app with it, with no click from you:

1. It waits a day after Cloudflare's newest cloudflared comes out, since they sometimes replace a release the same day or the next, and skips one marked "do not use". There's no wait when Cloudflare's notes mention a CVE or security, or when you run it by hand with "Release now" ticked.
2. It builds from the latest stable release's tag, never from main, with only `cloudflared.version` changed, so nothing unreleased goes out with it.
3. It runs the unit tests and the emulator smoke test, and a real quick tunnel from Android has to work. If Cloudflare rate-limits the tunnel test, nothing is released and the next day's run tries again.
4. It checks the latest release is still the one it built from, so a release you publish meanwhile wins.
5. It tags the new version (`v1.0.0.0` becomes `v1.0.0.1`) with a `CHANGELOG.md` entry, builds and signs it with the shared release build, and publishes it as the latest release.
6. It opens a pull request bringing main to the same cloudflared. Merge it: the Release workflow refuses a tag whose cloudflared is older than the latest release's.

Once, to set it up:

1. In Settings > Environments, make an environment named `cloudflared-release`. Leave "Required reviewers" off, since it runs unattended. Under "Deployment branches and tags", pick "Selected branches and tags" and add the branch `main`, so only workflows that are on main can use it.
2. Add the same three secrets as the `release` environment: `PARTYDROP_KEYSTORE_BASE64`, `PARTYDROP_KEYSTORE_PASSWORD` and `PARTYDROP_KEY_ALIAS`. Same key, so its releases update the app like yours do.
3. In Settings > Actions > General > Workflow permissions, tick "Allow GitHub Actions to create and approve pull requests", for the bump pull request.

To try it without releasing anything: Actions > cloudflared update > Run workflow, with "Dry run" ticked. It plans, builds and tests the newest cloudflared and stops there.

To release a new cloudflared today without the wait, say for a security fix whose notes don't say so: Actions > cloudflared update > Run workflow, with "Release now" ticked. Every test still has to pass.

## Where things go

Everything the app writes lives in its private storage: copyparty, its config, the login, the database and thumbnails. Nothing gets written to the shared folder except what people upload. Clearing the app's storage resets it all.

## Building it yourself

Prerequisites:

- JDK 21
- the Android SDK, with `ANDROID_HOME` pointing at it
- Python 3.13, since Chaquopy uses it at build time
- cloudflared built for Android (next section), in `app/src/main/jniLibs/arm64-v8a/libcloudflared.so` and `app/src/main/jniLibs/x86_64/libcloudflared.so`

Steps:

1. `./gradlew :app:testArm64DebugUnitTest` to run the unit tests.
2. `./gradlew :app:assembleDebug` to build the test APKs, one per CPU, which land in `app/build/outputs/apk/arm64/debug/` and `app/build/outputs/apk/x86_64/debug/`.
3. With an emulator running, `tools/test_app_smoke.sh app/build/outputs/apk/x86_64/debug/app-x86_64-debug.apk` starts the server and checks it works.

## Why cloudflared is built here

Cloudflare's Linux builds of cloudflared look up DNS servers in `/etc/resolv.conf`. Android has no such file, so their lookups go to localhost and fail. Built for Android with the NDK and cgo, cloudflared asks Android's own resolver instead.

So this repo builds cloudflared from Cloudflare's source, unmodified, using Cloudflare's own Makefile with the target set to Android. The version is the tag in `cloudflared.version`.

## Building cloudflared yourself

Prerequisites:

- Go, the version cloudflared's `go.mod` names
- the Android NDK, with `ANDROID_NDK_HOME` pointing at it
- git and make

Steps:

1. Clone Cloudflare's source at the pinned tag: `git clone --depth 1 --branch "$(cat cloudflared.version)" https://github.com/cloudflare/cloudflared.git build/cloudflared-src`
2. Build for a phone: `tools/build_cloudflared.sh arm64-v8a build/cloudflared-src app/src/main/jniLibs/arm64-v8a`, and the same with `x86_64` for an emulator.
3. With an emulator running, test it: `tools/test_cloudflared_tunnel.sh app/src/main/jniLibs/x86_64/libcloudflared.so`

The output is named `libcloudflared.so` because the app ships it as a native library, the one place Android lets an app run a program from. It's an ordinary program, not a library.

## License and trademarks

partydrop for Android is MIT licensed. See `LICENSE`.

It's an independent project, not affiliated with, endorsed by or sponsored by Google, Cloudflare, Inc. or the copyparty project. Android and Google are trademarks of Google LLC. Cloudflare and Cloudflare Tunnel are trademarks or registered trademarks of Cloudflare, Inc.

copyparty is made by 9001 and released under the MIT license; the app downloads it unmodified from copyparty's releases. cloudflared is Cloudflare's software, released under the Apache 2.0 license. Python runs through Chaquopy (MIT). QR codes come from ZXing (Apache 2.0).

Starting a quick tunnel means agreeing to Cloudflare's [Website and Online Services Terms of Use](https://www.cloudflare.com/website-terms/).
