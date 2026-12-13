#!/usr/bin/env bash
# Checks a release APK before it goes anywhere: it is the real app's package
# (not the test one), it has the version asked for, it is signed and the
# signature verifies, and it isn't signed with the test key in this repo.
# Prints the signing certificate's SHA-256.
#
# Usage: tools/check_release_apk.sh APK VERSION [allow-test-key]
# Needs the Android SDK's build-tools (apksigner, aapt2) and keytool.
set -euo pipefail
export LC_ALL=C

die() {
	printf 'FAIL: %s\n' "$1" >&2
	exit 1
}

if [ $# -lt 2 ] || [ ! -f "$1" ]; then
	printf 'usage: %s APK VERSION [allow-test-key]\n' "$0" >&2
	exit 1
fi
apk=$1
version=$2
allow_test=${3:-}

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
[ -n "$sdk" ] || die "ANDROID_HOME is not set"
# The newest build-tools; sort -V is not POSIX, so compare version fields.
newest=$(for d in "$sdk"/build-tools/*/; do basename -- "$d"; done | sort -t. -k1,1n -k2,2n -k3,3n | tail -n 1)
tools=$sdk/build-tools/$newest
apksigner=$tools/apksigner
aapt2=$tools/aapt2
[ -x "$apksigner" ] && [ -x "$aapt2" ] || die "apksigner or aapt2 not found in $tools"
command -v keytool >/dev/null 2>&1 || die "keytool not found"

badging=$("$aapt2" dump badging "$apk")
pkg=$(printf '%s\n' "$badging" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
name=$(printf '%s\n' "$badging" | sed -n "s/^package: .*versionName='\([^']*\)'.*/\1/p")
[ "$pkg" = tech.rimolde.partydrop ] || die "package is '$pkg', not tech.rimolde.partydrop"
[ "$name" = "$version" ] || die "versionName is '$name', not $version"

certs=$("$apksigner" verify --print-certs "$apk") || die "signature does not verify"
# The wording before it varies by apksigner version and signature scheme
# ("Signer #1 certificate", "V2 Signer: certificate", ...).
cert=$(printf '%s\n' "$certs" | sed -n 's/^.*certificate SHA-256 digest: //p' | head -n 1)
if [ -z "$cert" ]; then
	printf '%s\n' "$certs" >&2
	die "no signing certificate found"
fi

here=$(cd -- "$(dirname -- "$0")" && pwd)
test_cert=$(keytool -list -v -keystore "$here/../app/test-signing.jks" -storepass partydrop-test -alias test |
	sed -n 's/^[[:space:]]*SHA256: //p' | tr -d ':' | tr 'A-F' 'a-f')
if [ "$cert" = "$test_cert" ] && [ "$allow_test" != allow-test-key ]; then
	die "signed with the test key, not the release key"
fi

printf '%s: %s %s, certificate SHA-256 %s\n' "$(basename -- "$apk")" "$pkg" "$name" "$cert"
