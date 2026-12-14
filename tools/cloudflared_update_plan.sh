#!/usr/bin/env bash
# Decides whether a cloudflared-only release is due, for the cloudflared
# update workflow. One is due when Cloudflare's newest cloudflared is newer
# than the one in the latest stable release, is at least WAIT_DAYS old (they
# sometimes replace a bad release within days), and isn't marked "do not use".
#
# Prints key=value lines for $GITHUB_OUTPUT:
#   go       true or false
#   reason   one line saying why
#   base     the latest stable release's tag, which the new release builds from
#   tag      the new release's tag: base with its fourth number plus one
#   new old  the new and the current cloudflared versions
#
# With DRY_RUN=true it skips the age and newness checks, so the build and the
# tests can be tried with whatever cloudflared is newest. Nothing gets
# published on a dry run.
#
# Needs: GITHUB_REPOSITORY, GH_TOKEN, and the repo's tags fetched.
set -euo pipefail
export LC_ALL=C

WAIT_DAYS=3

die() {
	printf '%s\n' "$1" >&2
	exit 1
}

missing=""
for c in gh git sort tail tr; do
	command -v "$c" >/dev/null 2>&1 || missing="$missing $c"
done
[ -z "$missing" ] || die "missing commands:$missing"

repo=${GITHUB_REPOSITORY:?GITHUB_REPOSITORY is not set}
dry=${DRY_RUN:-false}

out() {
	printf '%s=%s\n' "$1" "$2"
}

skip() {
	out go false
	out reason "$1"
	exit 0
}

# True when version $1 is newer than $2 (both YYYY.M.N, like cloudflared's).
newer() {
	[ "$1" != "$2" ] &&
		[ "$(printf '%s\n%s\n' "$1" "$2" | sort -t. -k1,1n -k2,2n -k3,3n | tail -n 1)" = "$1" ]
}

base=$(gh api "repos/$repo/releases/latest" --jq .tag_name 2>/dev/null) ||
	skip "There's no published release yet, so there's nothing to update."
[[ $base =~ ^v([0-9]+\.[0-9]+\.[0-9]+)\.([0-9]+)$ ]] ||
	die "The latest release, $base, isn't vX.Y.Z.C."
app=${BASH_REMATCH[1]}
count=${BASH_REMATCH[2]}
old=$(git show "$base:cloudflared.version" | tr -d '[:space:]')

# Cloudflare's newest release: its tag, its age in whole days, and whether its
# name or notes say not to use it.
IFS=$'\t' read -r new age donotuse < <(gh api repos/cloudflare/cloudflared/releases/latest --jq \
	'[.tag_name, ((now - (.published_at | fromdateiso8601)) / 86400 | floor), ((.name + " " + (.body // "")) | test("do not use"; "i"))] | @tsv')
[[ $new =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "cloudflared's newest release tag, '$new', isn't a version."

if [ "$dry" != true ]; then
	[ "$donotuse" = false ] || skip "Cloudflare marks cloudflared $new as do not use."
	newer "$new" "$old" || skip "$base already has cloudflared $old, and Cloudflare's newest is $new."
	[ "$age" -ge "$WAIT_DAYS" ] ||
		skip "cloudflared $new came out $age day(s) ago. Waiting until it's $WAIT_DAYS days old, in case Cloudflare replaces it."
fi

next=$((10#$count + 1))
[ "$next" -le 99 ] || die "$base is the 99th cloudflared-only release of $app; the version can't count higher. Release a new app version."
tag="v$app.$next"
if [ "$dry" != true ] && git rev-parse -q --verify "refs/tags/$tag" >/dev/null; then
	die "$tag already exists, so an earlier run stopped part way. Delete its draft release and its tag, then run this again."
fi

out go true
out base "$base"
out tag "$tag"
out new "$new"
out old "$old"
if [ "$dry" = true ]; then
	out reason "Dry run: building $base with cloudflared $new as $tag, testing it, and publishing nothing."
else
	out reason "cloudflared $new is $age days old and newer than $old in $base, so releasing $tag."
fi
