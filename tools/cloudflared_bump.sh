#!/usr/bin/env bash
# Moves the checkout in the current folder to a newer cloudflared: writes the
# version to cloudflared.version and adds a CHANGELOG.md entry for the release,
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
for c in awk cat date mktemp rm tr; do
	command -v "$c" >/dev/null 2>&1 || missing="$missing $c"
done
[ -z "$missing" ] || die "missing commands:$missing"

[ $# -eq 3 ] || die "usage: $0 NEW_CLOUDFLARED NEW_TAG BASE_TAG"
new=$1
tag=$2
base=$3
[[ $new =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "'$new' isn't a cloudflared version"
[[ $tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "'$tag' isn't vX.Y.Z.C"
[[ $base =~ ^v[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "'$base' isn't vX.Y.Z.C"
[ -f cloudflared.version ] && [ -f CHANGELOG.md ] || die "run this from the repo root"

old=$(tr -d '[:space:]' <cloudflared.version)
if [ "$old" = "$new" ]; then
	printf 'cloudflared.version is already %s\n' "$new"
	exit 0
fi

# Two edits to CHANGELOG.md, both placed by version number. The entry goes above
# the first older version, so Unreleased, or an app version waiting to be
# released, stays on top. In the link list, those newer ones now compare
# against this release, which gets a line of its own. It doesn't look for BASE,
# since main doesn't have it until the last bump pull request is merged.
ENTRY="## [${tag#v}] - $(date -u +%Y-%m-%d)

### Changed

- Bundles cloudflared $new (was $old), since Cloudflare released a newer one. Built for Android from Cloudflare's unmodified source. Cloudflare's notes: https://github.com/cloudflare/cloudflared/releases/tag/$new
- The app itself is the same as ${base#v}, since the cloudflared update workflow made this release."
export ENTRY
tmp=$(mktemp "${TMPDIR:-/tmp}/changelog.XXXXXX")
trap 'rm -f -- "$tmp"' EXIT
awk -v tag="$tag" -v base="$base" '
	# 1.0.1.2 as a number that sorts right; Unreleased is above everything.
	function num(v, n) {
		if (v !~ /^[0-9]/) return 1e12
		sub(/-.*/, "", v)
		split(v, n, ".")
		return ((n[1] * 1000 + n[2]) * 1000 + n[3]) * 1000 + n[4]
	}
	function name(line) {
		sub(/^[^[]*\[/, "", line)
		sub(/\].*/, "", line)
		return line
	}
	BEGIN { ver = substr(tag, 2); mine = num(ver) }
	/^## \[/ && !entered && num(name($0)) < mine {
		printf "%s\n\n", ENVIRON["ENTRY"]
		entered = 1
	}
	/^\[[^]]+\]: / && !linked {
		if (num(name($0)) < mine) {
			repo = $2
			sub(/\/(compare|releases|commits)\/.*/, "", repo)
			printf "[%s]: %s/compare/%s...%s\n", ver, repo, base, tag
			linked = 1
		} else if (match($0, /\/compare\/v[0-9.]*[0-9]\.\.\./)) {
			from = substr($0, RSTART + 10, RLENGTH - 13)
			if (num(from) < mine)
				$0 = substr($0, 1, RSTART + 8) tag substr($0, RSTART + RLENGTH - 3)
		}
	}
	{ print }
	END { if (!entered || !linked) exit 1 }
' CHANGELOG.md >"$tmp" || die "CHANGELOG.md has no version entry older than ${tag#v}, or no link for one at the end"
# cat, not mv: mktemp files are private, and mv would carry that over.
cat -- "$tmp" >CHANGELOG.md
printf '%s\n' "$new" >cloudflared.version
printf 'cloudflared %s -> %s, CHANGELOG.md entry for %s\n' "$old" "$new" "${tag#v}"
