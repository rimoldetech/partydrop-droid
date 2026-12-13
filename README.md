# partydrop for Android

partydrop for Android will turn a phone into a temporary [copyparty](https://github.com/9001/copyparty) file server, with the same options as the [partydrop scripts](https://github.com/rimoldetech/partydrop) and an optional Cloudflare quick tunnel. It's for quick transfers between a phone and whoever is nearby, with nothing to install on their side.

IT ISN'T AN APP YET. Right now this repo proves the riskiest piece works: cloudflared, built for Android, running a real quick tunnel from an Android emulator.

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
2. Build for a phone: `tools/build_cloudflared.sh arm64-v8a build/cloudflared-src build/out`, or `x86_64` for an emulator.
3. With an emulator running, test it: `tools/test_cloudflared_tunnel.sh build/out/libcloudflared.so`

The output is named `libcloudflared.so` because the app will ship it as a native library, the one place Android lets an app run a program from. It's an ordinary program, not a library.

## License and trademarks

partydrop for Android is MIT licensed. See `LICENSE`.

It's an independent project, not affiliated with, endorsed by or sponsored by Google, Cloudflare, Inc. or the copyparty project. Android and Google are trademarks of Google LLC. Cloudflare and Cloudflare Tunnel are trademarks or registered trademarks of Cloudflare, Inc.

cloudflared is Cloudflare's software, released under the Apache 2.0 license. Starting a quick tunnel means agreeing to Cloudflare's [Website and Online Services Terms of Use](https://www.cloudflare.com/website-terms/).
