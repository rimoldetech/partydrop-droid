#!/usr/bin/env bash
# Checks a release APK before it goes anywhere: it is the real app's package
# (not the test one), it has the version asked for and the versionCode that
# version should get, it is signed and the signature verifies, and it is signed
# with the release key (app/release-cert.sha256).
# Prints the signing certificate's SHA-256.
#
# Usage: tools/check_release_apk.sh APK VERSION [test-key]
# With test-key it has to be signed with the test key in this repo instead, for
# rehearsing a release where the release key isn't around.
# Needs the Android SDK's build-tools (apksigner, aapt2) and keytool.
set -euo pipefail
export LC_ALL=C

die() {
	printf 'FAIL: %s\n' "$1" >&2
	exit 1
}

if [ $# -lt 2 ] || [ ! -f "$1" ]; then
	printf 'usage: %s APK VERSION [test-key]\n' "$0" >&2
	exit 1
fi
apk=$1
version=$2
key=${3:-release-key}
[ "$key" = release-key ] || [ "$key" = test-key ] || die "'$key' isn't test-key"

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

# The same formula as app/build.gradle.kts: X.Y.Z.C-rcN ->
# X*10^8 + Y*10^6 + Z*10^4 + C*100 + N, with 99 in place of N for a final.
[[ $version =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)\.([0-9]+)(-rc([0-9]+))?$ ]] ||
	die "version $version isn't X.Y.Z.C or X.Y.Z.C-rcN"
rc=${BASH_REMATCH[6]:-99}
want_code=$((10#${BASH_REMATCH[1]} * 100000000 + 10#${BASH_REMATCH[2]} * 1000000 + 10#${BASH_REMATCH[3]} * 10000 + 10#${BASH_REMATCH[4]} * 100 + 10#$rc))
code=$(printf '%s\n' "$badging" | sed -n "s/^package: .*versionCode='\([0-9]*\)'.*/\1/p")
[ "$code" = "$want_code" ] || die "versionCode is '$code', but $version should be $want_code"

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
release_cert=$(sed -n '/^[0-9a-f]\{64\}$/p' "$here/../app/release-cert.sha256")
[ -n "$test_cert" ] && [ -n "$release_cert" ] || die "couldn't read the certificates to compare with"
case $key in
test-key) want_cert=$test_cert ;;
*) want_cert=$release_cert ;;
esac
if [ "$cert" != "$want_cert" ]; then
	[ "$cert" != "$test_cert" ] || die "signed with the test key, not the release key"
	die "signed with $cert, not the $key ($want_cert)"
fi

printf '%s: %s %s (versionCode %s), certificate SHA-256 %s\n' "$(basename -- "$apk")" "$pkg" "$name" "$code" "$cert"
