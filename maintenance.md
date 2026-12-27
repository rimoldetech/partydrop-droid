# Maintenance

Every couple of months, go through both halves: the app's build tools, then cloudflared. Do each on a branch, push it, and let CI prove it before merging.

## The app's build tools

1. Check for newer versions of what `build.gradle.kts`, `app/build.gradle.kts` and `gradle/wrapper/gradle-wrapper.properties` pin:
    - Android Gradle Plugin: https://developer.android.com/build/releases/gradle-plugin
    - Chaquopy: https://chaquo.com/chaquopy/doc/current/changelog.html. Check which AGP and Python versions it supports BEFORE bumping AGP, since Chaquopy usually lags AGP by a release.
    - Pillow, which Chaquopy has its own Android builds of: https://chaquo.com/pypi-13.1/pillow/. A build takes the newest one for the app's Python. When there's one newer than 11.0.0, update the version in the "Image types test" step in `.github/workflows/app.yml` and the comment in `copyparty_runner.py`. Keep the short list of image types either way, since new bugs keep turning up in the rare ones.
    - Kotlin compose plugin, Compose BOM, AndroidX libraries: https://developer.android.com/jetpack/androidx/versions
    - Gradle: https://gradle.org/releases/. Update the wrapper with `./gradlew wrapper --gradle-version X.Y.Z --gradle-distribution-sha256-sum <sum>` so the checksum stays pinned.
    - ZXing core: https://github.com/zxing/zxing/releases
2. When Google puts out a new Android version, raise `compileSdk` and `targetSdk` in `app/build.gradle.kts`, then read that version's behavior changes for foreground services, storage and background limits, since those are the parts this app leans on.
3. Check the action versions in `.github/workflows/` against each action's releases page.
4. Push and read the "app" run: unit tests, lint, and the smoke test log on both API levels. The smoke test ends with "PASS". A tunnel warning there is fine if the "cloudflared for Android" run passed; Cloudflare rate-limits quick tunnels from CI.
5. Install the test APK on a real phone and do one start, one download, one upload and one stop before merging.

## cloudflared

The "cloudflared update" workflow does this by itself every day (see "cloudflared releases" in the README). What's left for you:

1. When a cloudflared release comes out, merge the bump pull request the workflow opens.
2. Glance at the run every so often. A run that waits or finds nothing new is green with a one-line note saying so. A red run means a test failed (often Cloudflare's rate limit on the tunnel test, which the next day's run retries) or a step needs you, and its error says which.
3. If cloudflared's build itself changes, the run fails before anything is tagged. Fix it on a branch: put the new version in `cloudflared.version`, push, and read the "cloudflared for Android" run as below. Merging that also lets the next daily run release it.

Reading the "cloudflared for Android" emulator job's log, not just the green tick:

- "Passed: the tunnel registered from Android and served the file." is the real pass.
- A "Cloudflare refused the quick tunnel (rate limit)" warning means the tunnel itself went untested. Run the workflow again later.
- The control run should say "As expected: this build looked for DNS at localhost and failed." If Cloudflare's Linux build ever starts working on Android, building our own may no longer be needed.

### If the cloudflared build breaks

- `go: go.mod requires go >= …`: setup-go reads the version from cloudflared's `go.mod`, so this only happens building by hand. Install that Go.
- `NDK compiler not found`: the runner's NDK changed layout or the API level in `gradle.properties` has no compiler. Check `$ANDROID_NDK_LATEST_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/`.
- `not linked for Android`: the build fell back to a plain Linux build. Check that Cloudflare's Makefile still takes `TARGET_OS` and `LINK_FLAGS`.

## copyparty

The app downloads the latest copyparty on every start unless Offline is on, the same as the scripts, so there's nothing to bump here. If a copyparty release changes its config format or its `vc-url`/`vc-exit` advisory options, update `app/src/main/assets/copyparty.conf.in` to match the scripts' template.
