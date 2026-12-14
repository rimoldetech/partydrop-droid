#!/usr/bin/env bash
# Moves the checkout in the current folder to a newer cloudflared: writes the
# version to cloudflared.version and adds a changes.md entry for the release,
# which its release notes are made from. Used by the cloudflared update
# workflow on the release's own commit and on the bump pull request to main.
#
# Usage: tools/cloudflared_bump.sh NEW_CLOUDFLARED NEW_TAG BASE_TAG
#   NEW_CLOUDFLARED  like 2027.1.0
#   NEW_TAG          the release, like v1.0.0.1
#   BASE_TAG         the release it's the same app as, like v1.0.0.0
set -euo pipefail
export LC_ALL=C

die() {
	printf '%s\n' "$1" >&2
	exit 1
}

missing=""
for c in awk date mktemp mv tr; do
	command -v "$c" >/dev/null 2>&1 || missing="$missing $c"
done
[ -z "$missing" ] || die "missing commands:$missing"

[ $# -eq 3 ] || die "usage: $0 NEW_CLOUDFLARED NEW_TAG BASE_TAG"
new=$1
tag=$2
base=$3
[[ $new =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "'$new' isn't a cloudflared version"
[[ $tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "'$tag' isn't vX.Y.Z.C"
[ -f cloudflared.version ] && [ -f changes.md ] || die "run this from the repo root"

old=$(tr -d '[:space:]' <cloudflared.version)
if [ "$old" = "$new" ]; then
	printf 'cloudflared.version is already %s\n' "$new"
	exit 0
fi

printf '%s\n' "$new" >cloudflared.version

# The entry goes right under the "# Changes" title, above every other entry.
ENTRY="$(date -u +%Y.%m.%d) - ${tag#v}, cloudflared $new

* Bundles cloudflared $new (was $old), built for Android from Cloudflare's unmodified source. Cloudflare's notes: https://github.com/cloudflare/cloudflared/releases/tag/$new
* The app itself is the same as ${base#v}

Reasons for changes: a newer cloudflared. The cloudflared update workflow made this release."
export ENTRY
tmp=$(mktemp "${TMPDIR:-/tmp}/changes.XXXXXX")
trap 'rm -f -- "$tmp"' EXIT
awk '
	NR == 1 && $0 != "# Changes" { bad = 1; exit }
	NR == 2 && !done { print; printf "%s\n\n", ENVIRON["ENTRY"]; done = 1; next }
	{ print }
	END { if (bad) exit 1 }
' changes.md >"$tmp" || die "changes.md doesn't start with '# Changes' and a blank line"
mv -- "$tmp" changes.md
trap - EXIT
printf 'cloudflared %s -> %s, changes.md entry for %s\n' "$old" "$new" "${tag#v}"
