#!/usr/bin/env bash
# Writes a release's notes to stdout, the same way the partydrop scripts'
# Release workflow does: the changes.md entry for the version, a pre-release
# line on top for an rc, which APK to get, and a link to everything since the
# previous release.
#
# Usage: tools/release_notes.sh TAG REPO
#   TAG   vX.Y.Z.C or vX.Y.Z.C-rcN; an rc is treated as a pre-release
#   REPO  owner/name, for the compare link
# Run from the repo root, with the tags fetched.
set -euo pipefail
export LC_ALL=C

die() {
	printf '%s\n' "$1" >&2
	exit 1
}

missing=""
for c in awk git sed; do
	command -v "$c" >/dev/null 2>&1 || missing="$missing $c"
done
[ -z "$missing" ] || die "missing commands:$missing"

[ $# -eq 2 ] || die "usage: $0 TAG REPO"
tag=$1
repo=$2

version=${tag#v}
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+(-rc[0-9]+)?$ ]] || die "$tag isn't vX.Y.Z.C or vX.Y.Z.C-rcN"
plain=${version%%-*}
prerelease=false
[ "$plain" = "$version" ] || prerelease=true
cloudflared=$(cat cloudflared.version)

if [ "$prerelease" = true ]; then
	printf '**Pre-release** of partydrop for Android %s, for testing. The notes below are for %s as it stands right now.\n\n' \
		"$plain" "$plain"
fi

# The entry for this version: its header line down to the next header.
entry=$(awk -v ver="$plain" '
	/^[0-9][0-9][0-9][0-9]\.[0-9][0-9]\.[0-9][0-9] - / {
		if (found) exit
		if (index($0, "- " ver ",") || index($0, "- " ver " ") ||
			substr($0, length($0) - length(ver) - 1) == "- " ver) {
			found = 1
			print "## " $0
			next
		}
	}
	found { print }
' changes.md)
[ -n "$entry" ] || die "changes.md has no entry for $plain"
# Trailing blank lines dropped by the $( ); one blank line before what follows.
printf '%s\n\n' "$entry"

# shellcheck disable=SC2016 # the backticks are Markdown, not a command
printf '**Which APK:** `partydrop-%s-arm64-v8a.apk` for nearly every phone, `partydrop-%s-x86_64.apk` for an emulator or x86 device. Android 11 or newer. Bundles cloudflared %s.\n' \
	"$version" "$version" "$cloudflared"

# Everything since the previous release, by version order, among four-part
# tags only. versionsort.suffix puts 1.0.0.0-rc1 before 1.0.0.0. A final
# release compares against the previous final release; a pre-release against
# whatever release tag came right before it.
final=0
[ "$prerelease" = true ] || final=1
prev=$(git -c versionsort.suffix=- tag --sort=-v:refname |
	grep -E '^v[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+(-rc[0-9]+)?$' |
	awk -v t="$tag" -v final="$final" '
		seen && !(final && index($0, "-")) { print; exit }
		$0 == t { seen = 1 }
	') || true
if [ -n "$prev" ]; then
	printf '\n**Full changelog**: https://github.com/%s/compare/%s...%s\n' "$repo" "$prev" "$tag"
fi
