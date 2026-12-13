# Changes

2026.12.12 - cloudflared build test

* `tools/build_cloudflared.sh` builds cloudflared for Android (arm64-v8a, x86_64) from Cloudflare's source with their Makefile, `TARGET_OS=android`, the NDK's compiler and cgo, stripped of debug symbols
* `tools/test_cloudflared_tunnel.sh` runs a build in an emulator, starts a quick tunnel the way the partydrop scripts do, and fetches a file back through the trycloudflare.com link
* "cloudflared for Android" workflow: builds both, checks they're linked for Android, and runs the tunnel test on Android 11 and 15, plus Cloudflare's own Linux build as a control that should fail its DNS lookups
* cloudflared pinned at 2026.12.0, minimum Android API 30 in `gradle.properties`

Reasons for changes: the app depends on cloudflared working inside Android, which Cloudflare's own builds don't. This proves it before any app code is written.
