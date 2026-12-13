# Maintenance

Every couple of months, go through both halves: the app's build tools, then cloudflared. Do each on a branch, push it, and let CI prove it before merging.

## The app's build tools

1. Check for newer versions of what `build.gradle.kts`, `app/build.gradle.kts` and `gradle/wrapper/gradle-wrapper.properties` pin:
    - Android Gradle Plugin: https://developer.android.com/build/releases/gradle-plugin
    - Chaquopy: https://chaquo.com/chaquopy/doc/current/changelog.html. Check which AGP and Python versions it supports BEFORE bumping AGP, since Chaquopy usually lags AGP by a release.
    - Kotlin compose plugin, Compose BOM, AndroidX libraries: https://developer.android.com/jetpack/androidx/versions
    - Gradle: https://gradle.org/releases/. Update the wrapper with `./gradlew wrapper --gradle-version X.Y.Z --gradle-distribution-sha256-sum <sum>` so the checksum stays pinned.
    - ZXing core: https://github.com/zxing/zxing/releases
2. When Google puts out a new Android version, raise `compileSdk` and `targetSdk` in `app/build.gradle.kts`, then read that version's behavior changes for foreground services, storage and background limits, since those are the parts this app leans on.
3. Check the action versions in `.github/workflows/` against each action's releases page.
4. Push and read the "app" run: unit tests, lint, and the smoke test log on both API levels. The smoke test ends with "PASS". A tunnel warning there is fine if the "cloudflared for Android" run passed; Cloudflare rate-limits quick tunnels from CI.
5. Install the test APK on a real phone and do one start, one download, one upload and one stop before merging.

## cloudflared

Whenever Cloudflare puts out a cloudflared release, or at least every couple of months:

1. See whether there's a newer cloudflared: https://github.com/cloudflare/cloudflared/releases
2. Skip any release Cloudflare marks "Do not use", and wait a few days after a new one in case they replace it.
3. Put the new tag in `cloudflared.version`, on a branch.
4. Push the branch. The "cloudflared for Android" workflow builds it for arm64 and x86_64 and runs a real tunnel in the emulator on Android 11 (API 30) and Android 15 (API 35). The "app" workflow picks up the same build.
5. Read the emulator job's log, not just the green tick:
    - "Passed: the tunnel registered from Android and served the file." is the real pass.
    - A "Cloudflare refused the quick tunnel (rate limit)" warning means the tunnel itself went untested. Run the workflow again later.
    - The control run should say "As expected: this build looked for DNS at localhost and failed." If Cloudflare's Linux build ever starts working on Android, building our own may no longer be needed.
6. Merge it.

### If the cloudflared build breaks

- `go: go.mod requires go >= …`: setup-go reads the version from cloudflared's `go.mod`, so this only happens building by hand. Install that Go.
- `NDK compiler not found`: the runner's NDK changed layout or the API level in `gradle.properties` has no compiler. Check `$ANDROID_NDK_LATEST_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/`.
- `not linked for Android`: the build fell back to a plain Linux build. Check that Cloudflare's Makefile still takes `TARGET_OS` and `LINK_FLAGS`.

## copyparty

The app downloads the latest copyparty on every start unless Offline is on, the same as the scripts, so there's nothing to bump here. If a copyparty release changes its config format or its `vc-url`/`vc-exit` advisory options, update `app/src/main/assets/copyparty.conf.in` to match the scripts' template.
