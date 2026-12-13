# partydrop for Android

partydrop for Android turns a phone into a temporary [copyparty](https://github.com/9001/copyparty) file server, with the same options as the [partydrop scripts](https://github.com/rimoldetech/partydrop) and an optional Cloudflare quick tunnel. It's for quick transfers between a phone and whoever is nearby, with nothing to install on their side.

IT'S EARLY. There are no releases yet, only test builds from CI.

## What you need

- Android 11 or newer
- an arm64 phone (nearly all of them), or an x86_64 device or emulator. The x86_64 build is largely untested on real hardware.
- the internet for the first start, which downloads copyparty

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

Some phones stop background apps on their own. If the server dies with the screen off, let partydrop ignore battery optimization when it asks, and see https://dontkillmyapp.com for your phone's maker.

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
