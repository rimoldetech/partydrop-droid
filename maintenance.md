# Maintenance

Every couple of months, and whenever Cloudflare puts out a cloudflared release:

1. See whether there's a newer cloudflared: https://github.com/cloudflare/cloudflared/releases
2. Skip any release Cloudflare marks "Do not use", and wait a few days after a new one in case they replace it.
3. Put the new tag in `cloudflared.version`, on a branch.
4. Push the branch. The "cloudflared for Android" workflow builds it for arm64 and x86_64 and runs a real tunnel in the emulator on Android 11 (API 30) and Android 15 (API 35).
5. Read the emulator job's log, not just the green tick:
    - "Passed: the tunnel registered from Android and served the file." is the real pass.
    - A "Cloudflare refused the quick tunnel (rate limit)" warning means the tunnel itself went untested. Run the workflow again later.
    - The control run should say "As expected: this build looked for DNS at localhost and failed." If Cloudflare's Linux build ever starts working on Android, building our own may no longer be needed.
6. Merge it.

## If the build breaks

- `go: go.mod requires go >= …`: setup-go reads the version from cloudflared's `go.mod`, so this only happens building by hand. Install that Go.
- `NDK compiler not found`: the runner's NDK changed layout or the API level in `gradle.properties` has no compiler. Check `$ANDROID_NDK_LATEST_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/`.
- `not linked for Android`: the build fell back to a plain Linux build. Check that Cloudflare's Makefile still takes `TARGET_OS` and `LINK_FLAGS`.
