#!/usr/bin/env bash
# Runs a cloudflared binary inside a running Android emulator and proves a
# Cloudflare quick tunnel works end to end: the tunnel registers, and a file
# served from this machine comes back through the trycloudflare.com link.
#
# Usage: tools/test_cloudflared_tunnel.sh BINARY [expect-dns-failure]
#   BINARY              cloudflared built for the emulator's CPU
#   expect-dns-failure  for Cloudflare's plain Linux build: passes when DNS
#                       fails the way it does on Android, and says so either way
#
# Exit codes: 0 passed, 1 failed, 2 Cloudflare refused the tunnel (rate limit,
# provisioning), which says nothing about the build since DNS already worked.
#
# Needs: adb with one emulator attached, python3, curl.

set -euo pipefail

die() {
    printf 'test_cloudflared_tunnel: %s\n' "$*" >&2
    exit 1
}

[ "$#" -ge 1 ] && [ "$#" -le 2 ] || die "usage: tools/test_cloudflared_tunnel.sh BINARY [expect-dns-failure]"
bin=$1
mode=${2:-normal}
[ -f "$bin" ] || die "no such file: $bin"
case $mode in normal | expect-dns-failure) ;; *) die "unknown mode: $mode" ;; esac

missing=""
for c in adb python3 curl grep sed mktemp head sleep od tr; do
    command -v "$c" >/dev/null 2>&1 || missing="$missing $c"
done
[ -z "$missing" ] || die "missing commands:$missing"

export LC_ALL=C
port=8789
dir=/data/local/tmp/pdtest
work=$(mktemp -d "${TMPDIR:-/tmp}/cftest.XXXXXX")
log=$work/cloudflared.log
server_pid=""
tunnel_pid=""

stop_tunnel() {
    if [ -n "$tunnel_pid" ]; then kill "$tunnel_pid" 2>/dev/null || true; fi
    tunnel_pid=""
    adb shell "pkill -f $dir/cloudflared" >/dev/null 2>&1 || true
}

# Runs on every exit. Nothing in here may fail, or it replaces the exit code.
cleanup() {
    set +e
    stop_tunnel
    if [ -n "$server_pid" ]; then kill "$server_pid" 2>/dev/null; fi
    rm -rf -- "$work"
}
trap cleanup EXIT

# A file with a random token, served from this machine. The emulator reaches
# this machine's localhost as 10.0.2.2.
token=$(od -An -N8 -tx1 /dev/urandom | tr -d ' \n')
mkdir -p -- "$work/www"
printf '%s\n' "$token" >"$work/www/token.txt"
python3 -m http.server "$port" --bind 127.0.0.1 --directory "$work/www" >"$work/http.log" 2>&1 &
server_pid=$!

adb shell "rm -rf $dir && mkdir -p $dir" >/dev/null
adb push "$bin" "$dir/cloudflared" >/dev/null
adb shell "chmod 755 $dir/cloudflared && echo 'no-autoupdate: true' > $dir/cloudflared.yml"

# For the log only: what the emulator's own tools make of the network.
printf '== Emulator network, for reference\n'
adb shell "getprop net.dns1; ping -c 1 -W 2 api.trycloudflare.com" 2>&1 | sed 's/^/    /' || true

printf '== cloudflared --version on the emulator\n'
adb shell "$dir/cloudflared --version" || die "cloudflared doesn't run on the emulator"

# GitHub's runners share addresses, so Cloudflare often rate-limits quick
# tunnels from them, and right after boot the emulator's network may not be
# up yet. Four tries, 45 seconds apart.
attempt=1
while :; do
    printf '== Starting a quick tunnel to http://10.0.2.2:%s\n' "$port"
    # The same arguments partydrop's scripts use, with HOME in a writable folder.
    adb shell "cd $dir && HOME=$dir ./cloudflared tunnel --config $dir/cloudflared.yml --no-autoupdate --url http://10.0.2.2:$port 2>&1" >"$log" 2>&1 &
    tunnel_pid=$!

    url=""
    result=""
    i=0
    while [ "$i" -lt 90 ]; do
        sleep 1
        i=$((i + 1))
        if [ -z "$url" ]; then
            url=$(grep -o 'https://[a-z0-9-]*\.trycloudflare\.com' "$log" | head -n 1 || true)
        fi
        if [ -n "$url" ] && grep -q 'Registered tunnel connection' "$log"; then
            result=registered
            break
        fi
        if grep -q 'status 429\|quick tunnel provisioning failed\|Too Many Requests' "$log"; then
            result=refused
            break
        fi
        # The first lookup, api.trycloudflare.com, is the one that shows
        # which resolver the build uses.
        if grep -q 'failed to request quick Tunnel' "$log"; then
            if grep -q 'api\.trycloudflare\.com on \(\[::1\]\|127\.0\.0\.1\):53' "$log"; then
                result=dns-failed
            else
                result=request-failed
            fi
            break
        fi
    done
    case $result in refused | request-failed) ;; *) break ;; esac
    [ "$attempt" -lt 4 ] && [ "$mode" = normal ] || break
    printf 'No tunnel (%s, try %s of 4), trying again in 45 seconds.\n' "$result" "$attempt"
    sed 's/^/    /' "$log"
    stop_tunnel
    attempt=$((attempt + 1))
    sleep 45
done

printf '== cloudflared output\n'
sed 's/^/    /' "$log"

if [ "$mode" = expect-dns-failure ]; then
    case $result in
        dns-failed)
            printf 'As expected: this build looked for DNS at localhost and failed.\n'
            exit 0
            ;;
        *)
            printf 'This build did NOT hit the DNS failure (result: %s).\n' "${result:-timeout}"
            exit 1
            ;;
    esac
fi

case $result in
    registered) ;;
    dns-failed) die "DNS lookups went to localhost: this build can't resolve names on Android" ;;
    request-failed) die "the quick tunnel request failed (see the output above)" ;;
    refused)
        printf '::warning::Cloudflare refused the quick tunnel (rate limit). DNS worked, since it reached Cloudflare.\n'
        exit 2
        ;;
    *) die "no registered tunnel after 90 seconds" ;;
esac

if grep -q 'on \[::1\]:53\|on 127\.0\.0\.1:53' "$log"; then
    # SRV and TXT lookups always use Go's own resolver, which reads the
    # missing /etc/resolv.conf. cloudflared then finds its servers with
    # DNS-over-TLS to 1.1.1.1 instead, which needs port 853 to be open.
    printf '::notice::Edge discovery fell back to DNS-over-TLS (port 853): SRV lookups cannot use Android'"'"'s resolver.\n'
fi

printf '== Fetching %s/token.txt through the tunnel\n' "$url"
# A new trycloudflare.com name can take a little while to resolve everywhere.
got=""
status=""
i=0
while [ "$i" -lt 30 ]; do
    status=$(curl -sS --max-time 10 -o "$work/got" -w '%{http_code}' "$url/token.txt" 2>"$work/curl.err" || true)
    got=$(cat "$work/got" 2>/dev/null || true)
    [ "$status" = 200 ] && [ "$got" = "$token" ] && break
    sleep 2
    i=$((i + 1))
done
if [ "$status" != 200 ] || [ "$got" != "$token" ]; then
    printf '== Last answer through the tunnel: HTTP %s\n' "${status:-none}"
    head -c 600 "$work/got" 2>/dev/null | sed 's/^/    /'
    printf '\n'
    sed 's/^/    /' "$work/curl.err"
    printf '== cloudflared output since it registered\n'
    sed -n '/Registered tunnel connection/,$p' "$log" | sed 's/^/    /'
    printf '== This machine reaching the test server directly: '
    curl -sS --max-time 5 -o /dev/null -w '%{http_code}\n' "http://127.0.0.1:$port/token.txt" || true
    die "the file didn't come back through the tunnel"
fi
printf 'Passed: the tunnel registered from Android and served the file.\n'
