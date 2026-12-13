#!/usr/bin/env bash
# Builds cloudflared for Android from Cloudflare's source, with the NDK's
# compiler and cgo, so it looks names up through Android's own resolver.
# Cloudflare's Linux builds read /etc/resolv.conf, which Android doesn't have,
# and their DNS lookups fail.
#
# Usage: tools/build_cloudflared.sh ABI SOURCE_DIR OUT_DIR
#   ABI         arm64-v8a or x86_64
#   SOURCE_DIR  a checkout of cloudflare/cloudflared at the tag to build
#   OUT_DIR     gets libcloudflared.so, named so Android installs it with the
#               app's native libraries, the one place an app may run code from
#
# Needs: go (the version cloudflared's go.mod names), make, git, and the
# Android NDK in ANDROID_NDK_LATEST_HOME, ANDROID_NDK_HOME or ANDROID_NDK_ROOT.

set -euo pipefail

die() {
    printf 'build_cloudflared: %s\n' "$*" >&2
    exit 1
}

[ "$#" -eq 3 ] || die "usage: tools/build_cloudflared.sh ABI SOURCE_DIR OUT_DIR"
abi=$1
src=$2
out=$3

missing=""
for c in go make git uname sed mkdir cp; do
    command -v "$c" >/dev/null 2>&1 || missing="$missing $c"
done
[ -z "$missing" ] || die "missing commands:$missing"

case $abi in
    arm64-v8a) goarch=arm64 triple=aarch64-linux-android ;;
    x86_64) goarch=amd64 triple=x86_64-linux-android ;;
    *) die "unknown ABI: $abi (use arm64-v8a or x86_64)" ;;
esac

# The NDK API level has to match the app's minSdk, which lives in one place.
here=$(cd -- "$(dirname -- "$0")" && pwd)
props=$here/../gradle.properties
[ -f "$props" ] || die "can't find $props"
api=$(LC_ALL=C sed -n 's/^partydrop\.minSdk=\([0-9][0-9]*\)$/\1/p' "$props")
[ -n "$api" ] || die "no partydrop.minSdk in $props"

ndk=${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}}
[ -n "$ndk" ] && [ -d "$ndk" ] || die "no Android NDK: set ANDROID_NDK_HOME"

case $(uname -s) in
    Linux) host=linux-x86_64 ;;
    Darwin) host=darwin-x86_64 ;;
    *) die "building on $(uname -s) isn't supported" ;;
esac
cc=$ndk/toolchains/llvm/prebuilt/$host/bin/$triple$api-clang
[ -x "$cc" ] || die "NDK compiler not found: $cc"

[ -f "$src/Makefile" ] && [ -f "$src/go.mod" ] || die "$src isn't a cloudflared checkout"

printf 'Building cloudflared %s for %s (Android API %s)\n' \
    "$(git -C "$src" describe --tags --always)" "$abi" "$api"

# Cloudflare's own Makefile, so the version stamp and build flags match their
# releases. TARGET_OS=android plus the NDK compiler is the whole difference;
# LINK_FLAGS drops debug symbols, which halves the size.
(
    cd -- "$src" || exit 1
    CGO_ENABLED=1 CC=$cc make cloudflared \
        TARGET_OS=android TARGET_ARCH="$goarch" LINK_FLAGS='-s -w'
)

mkdir -p -- "$out"
cp -- "$src/cloudflared" "$out/libcloudflared.so"
printf 'Built %s/libcloudflared.so\n' "$out"
