#!/usr/bin/env bash
# Installs a test APK in a running emulator, starts the server through the
# test-only DebugControlActivity, and checks that copyparty serves a file,
# takes an upload, makes thumbnails of common image types only, keeps its
# database in the app's own storage, and stops cleanly, and that it won't start
# on a port another app has. Then a second run with the tunnel on, which only warns on failure
# since Cloudflare rate-limits quick tunnels from CI.
#
# Usage: tools/test_app_smoke.sh APK
set -euo pipefail
export LC_ALL=C

pkg=tech.rimolde.partydrop.test
control="$pkg/tech.rimolde.partydrop.DebugControlActivity"
port=3923
share=/storage/emulated/0/pdtest
start_wait=300

die() {
	printf 'FAIL: %s\n' "$1" >&2
	dump_log
	exit 1
}

missing=""
for c in adb cksum curl head python3; do
	command -v "$c" >/dev/null 2>&1 || missing="$missing $c"
done
if [ -n "$missing" ]; then
	printf 'missing commands:%s\n' "$missing" >&2
	exit 1
fi

if [ $# -ne 1 ] || [ ! -f "$1" ]; then
	printf 'usage: %s APK\n' "$0" >&2
	exit 1
fi
apk=$1

work=$(mktemp -d "${TMPDIR:-/tmp}/pdsmoke.XXXXXX")
adv_pid=""
cleanup() {
	set +e
	[ -z "$adv_pid" ] || kill "$adv_pid" 2>/dev/null
	adb forward --remove "tcp:$port" >/dev/null 2>&1
	rm -rf -- "$work"
}
trap cleanup EXIT

dump_log() {
	set +e
	printf '\n----- server.log -----\n'
	adb shell run-as "$pkg" cat files/pdd/server.log
	printf '\n----- state.json -----\n'
	adb shell run-as "$pkg" cat files/pdd/state.json
	printf '\n----- processes -----\n'
	adb shell ps -A -o PID,PPID,PGID,S,NAME | grep -E 'PID|partydrop|cloudflared'
	pid=$(server_pid)
	if [ -n "$pid" ]; then
		printf '\n----- server process %s -----\n' "$pid"
		if adb root >/dev/null 2>&1; then
			sleep 3
			adb wait-for-device
			adb push "$(dirname -- "$0")/device_proc_dump.sh" /data/local/tmp/pd-dump.sh >/dev/null
			adb shell sh /data/local/tmp/pd-dump.sh "$pid"
		fi
	fi
	printf '\n----- logcat -----\n'
	adb logcat -d -b all | grep -E "partydrop|cloudflared|AndroidRuntime|Fatal signal|am_proc_died|am_kill|${pid:-NOPID}" | tail -n 200
	set -e
}

# Prints one field of the server's state file, or nothing.
state_field() {
	adb shell run-as "$pkg" cat files/pdd/state.json 2>/dev/null |
		python3 -c 'import json,sys
try:
    v = json.load(sys.stdin).get(sys.argv[1])
except Exception:
    v = None
print("" if v is None else v)' "$1"
}

# Waits until the state's phase is $1 (or STOPPED, which ends the wait early).
wait_phase() {
	want=$1
	limit=$2
	i=0
	while [ "$i" -lt "$limit" ]; do
		phase=$(state_field phase)
		if [ "$phase" = "$want" ]; then
			return 0
		fi
		if [ "$phase" = STOPPED ] && [ "$want" != STOPPED ] && [ "$i" -gt 5 ]; then
			printf 'server stopped: %s\n' "$(state_field message)"
			return 1
		fi
		sleep 2
		i=$((i + 2))
	done
	return 1
}

server_pid() {
	adb shell ps -A -o PID,NAME 2>/dev/null | tr -d '\r' | awk -v n="$pkg:server" '$2 == n { print $1 }'
}

start_server() {
	adb shell am start -n "$control" --es action start --es folder "$share" --ei port "$port" "$@" >/dev/null
}

stop_server() {
	asked=$(date +%s)
	adb shell am start -n "$control" --es action stop >/dev/null
	wait_phase STOPPED 60 || die "server did not report STOPPED"
	i=0
	while [ -n "$(server_pid)" ]; do
		[ "$i" -lt 30 ] || die "server process still running after stop"
		sleep 1
		i=$((i + 1))
	done
	printf 'stopped after %ss\n' "$(($(date +%s) - asked))"
	if adb shell run-as "$pkg" cat files/pdd/server.log | grep -q "didn't stop within"; then
		printf '::warning::copyparty did not stop by itself; the app ended it after the wait\n'
	fi
}

# Waits for a start that should stop by itself with a message other than $1
# (the one before it started); prints the new message.
wait_stopped_message() {
	i=0
	while [ "$i" -lt 120 ]; do
		msg=$(state_field message)
		if [ "$(state_field phase)" = STOPPED ] && [ -z "$(server_pid)" ] && [ "$msg" != "$1" ]; then
			printf '%s\n' "$msg"
			return 0
		fi
		sleep 2
		i=$((i + 2))
	done
	return 1
}

printf '== install %s\n' "$apk"
adb install -r -g "$apk"
# All files access is a special permission; -g doesn't cover it.
adb shell appops set --uid "$pkg" MANAGE_EXTERNAL_STORAGE allow
adb shell dumpsys deviceidle whitelist "+$pkg" >/dev/null || true

printf '== shared folder\n'
token="partydrop-smoke-$(date +%s)-$$"
printf '%s\n' "$token" >"$work/hello.txt"
adb shell mkdir -p "$share"
adb push "$work/hello.txt" "$share/hello.txt" >/dev/null

# Puts copyparty where the app keeps it, downloaded on the runner with its
# own GitHub token, for when the app's unauthenticated check is rate-limited.
seed_copyparty() {
	command -v gh >/dev/null 2>&1 || die "gh is needed to fetch copyparty here"
	tag=$(gh release view --repo 9001/copyparty --json tagName --jq .tagName)
	gh release download "$tag" --repo 9001/copyparty --pattern copyparty-sfx.py --dir "$work" --clobber
	printf 'copyparty=%s\n' "$tag" >"$work/versions.txt"
	adb push "$work/copyparty-sfx.py" /data/local/tmp/pd-sfx.py >/dev/null
	adb push "$work/versions.txt" /data/local/tmp/pd-versions.txt >/dev/null
	adb shell run-as "$pkg" mkdir -p files/pdd
	adb shell "cat /data/local/tmp/pd-sfx.py | run-as $pkg sh -c 'cat > files/pdd/copyparty-sfx.py'"
	adb shell "cat /data/local/tmp/pd-versions.txt | run-as $pkg sh -c 'cat > files/pdd/versions.txt'"
	printf 'seeded copyparty %s\n' "$tag"
}

printf '== start (first start downloads copyparty and unpacks Python)\n'
started=$(date +%s)
start_server
if ! wait_phase RUNNING "$start_wait"; then
	case $(state_field message) in
	"Could not download copyparty"*)
		printf '::warning::The app could not reach GitHub from this emulator (%s), so the copyparty download went untested; seeding it and starting offline\n' "$(state_field message)"
		seed_copyparty
		started=$(date +%s)
		start_server --ez offline true
		wait_phase RUNNING "$start_wait" || die "server did not reach RUNNING within ${start_wait}s"
		;;
	*)
		die "server did not reach RUNNING within ${start_wait}s"
		;;
	esac
fi
printf 'running after %ss\n' "$(($(date +%s) - started))"

user=$(state_field user)
pass=$(state_field password)
printf 'login: %s / (%s characters)\n' "$user" "${#pass}"
[ -n "$user" ] && [ -n "$pass" ] || die "no login in the state file"
printf 'lan urls: %s\n' "$(state_field lanUrls)"
printf 'python: %s\n' "$(state_field pythonVersion)"

adb forward "tcp:$port" "tcp:$port" >/dev/null
base="http://127.0.0.1:$port"

printf '== upload request size without a tunnel\n'
if adb shell run-as "$pkg" cat files/pdd/copyparty.conf | grep -q '^ *u2sz: 1'; then
	die "copyparty.conf has u2sz: 1 without a tunnel"
fi
printf 'ok\n'

printf '== no login, no file\n'
code=$(curl -s -o /dev/null -w '%{http_code}' "$base/hello.txt" || true)
printf 'status without login: %s\n' "$code"
[ "$code" != 200 ] || die "served a file without a login"

printf '== download\n'
got=$(curl -fsS -u "$user:$pass" "$base/hello.txt") || die "download with the login failed"
[ "$got" = "$token" ] || die "downloaded '$got', wanted '$token'"
printf 'ok\n'

printf '== upload\n'
printf 'uploaded %s\n' "$token" >"$work/up.txt"
curl -fsS -u "$user:$pass" -T "$work/up.txt" "$base/up.txt" >/dev/null || die "upload failed"
on_disk=$(adb shell cat "$share/up.txt" | tr -d '\r')
[ "$on_disk" = "uploaded $token" ] || die "uploaded file not in the shared folder (got '$on_disk')"
printf 'ok\n'

printf '== thumbnails of common image types only\n'
python3 -I "$(dirname -- "$0")/make_test_images.py" "$work/img"
# Prints what copyparty answers when asked for a thumbnail of file $1.
thumb_type() {
	curl -s -m 60 -o /dev/null -w '%{http_code} %{content_type}' -u "$user:$pass" "$base/$1?th=w"
}
for f in photo.png psd.png; do
	curl -fsS -u "$user:$pass" -T "$work/img/$f" "$base/$f" >/dev/null || die "uploading $f failed"
done
got=$(thumb_type photo.png)
printf 'photo.png: %s\n' "$got"
case $got in
"200 image/webp"* | "200 image/jpeg"*) ;;
*) die "no thumbnail for a normal PNG" ;;
esac
# A Photoshop file named .png. Pillow's reader for those has a known memory bug.
got=$(thumb_type psd.png)
printf 'psd.png: %s\n' "$got"
case $got in
"200 image/webp"* | "200 image/jpeg"*) die "copyparty opened a Photoshop file" ;;
esac
printf 'ok\n'

printf '== database stays in the app, not the shared folder\n'
adb shell run-as "$pkg" ls files/pdd/hist >/dev/null 2>&1 || die "no files/pdd/hist"
if adb shell ls "$share/.hist" >/dev/null 2>&1; then
	die "copyparty wrote .hist into the shared folder"
fi
printf 'ok\n'

printf '== stop\n'
stop_server
if curl -s -o /dev/null -m 5 "$base/" 2>/dev/null; then
	die "port $port still answers after stop"
fi
printf 'ok\n'

printf '== a port another app has\n'
before=$(state_field message)
adb shell "toybox nc -s 127.0.0.1 -p $port -L cat" >/dev/null 2>&1 &
nc_pid=$!
sleep 3
start_server --ez tunnel true --ez offline true
msg=$(wait_stopped_message "$before") || die "start on a taken port did not finish"
printf 'message: %s\n' "$msg"
case $msg in
*"already in use"*) ;;
*) die "start on a taken port gave an unexpected result" ;;
esac
if adb shell run-as "$pkg" cat files/pdd/server.log | grep -q cloudflared:; then
	die "the tunnel was started for another app's port"
fi
kill "$nc_pid" 2>/dev/null || true
adb shell "pkill -f 'nc -s 127.0.0.1 -p $port'" || true
i=0
while adb shell "toybox nc -w 1 127.0.0.1 $port </dev/null" >/dev/null 2>&1; do
	[ "$i" -lt 10 ] || die "the test's own listener on port $port won't stop"
	sleep 1
	i=$((i + 1))
done
printf 'ok\n'

printf '== restart with the same login, offline\n'
start_server --ez reuseLogin true --ez offline true
wait_phase RUNNING 120 || die "second start did not reach RUNNING"
[ "$(state_field user)" = "$user" ] || die "login was not reused"
curl -fsS -u "$user:$pass" "$base/hello.txt" >/dev/null || die "download on the second run failed"
stop_server
printf 'ok\n'

# Waits until a start has ended with copyparty's security advisory stop.
wait_advisory() {
	i=0
	while [ "$i" -lt 120 ]; do
		if [ "$(state_field phase)" = STOPPED ] && [ -n "$(state_field advisoryUrl)" ]; then
			return 0
		fi
		sleep 2
		i=$((i + 2))
	done
	return 1
}

printf '== security advisory stop, then Update and start\n'
# A fake advisory saying every copyparty before 99.0.0 is vulnerable, served
# to the emulator (which reaches this machine as 10.0.2.2) and pointed at
# with vc-url in custom.conf.
mkdir -p "$work/adv"
printf '%s' '[{"state":"published","severity":"high","vulnerabilities":[{"package":{"name":"copyparty"},"patched_versions":"99.0.0"}]}]' >"$work/adv/adv.json"
python3 -m http.server --bind 127.0.0.1 --directory "$work/adv" 8791 >/dev/null 2>&1 &
adv_pid=$!
adb shell run-as "$pkg" cat files/pdd/custom.conf >"$work/custom.orig"
{
	cat -- "$work/custom.orig"
	printf '\n[global]\n  vc-url: http://10.0.2.2:8791/adv.json\n'
} >"$work/custom.adv"
put_custom() {
	adb push "$1" /data/local/tmp/pd-custom.conf >/dev/null
	adb shell "cat /data/local/tmp/pd-custom.conf | run-as $pkg sh -c 'cat > files/pdd/custom.conf'"
}
put_custom "$work/custom.adv"

start_server --ez offline true --ez reuseLogin true
wait_advisory || die "copyparty did not stop for the fake advisory"
msg=$(state_field message)
printf 'message: %s\n' "$msg"
case $msg in
*"Offline is on"*) ;;
*) die "the advisory message doesn't mention that Offline is on" ;;
esac
i=0
while [ -n "$(server_pid)" ]; do
	[ "$i" -lt 30 ] || die "server process still running after the advisory stop"
	sleep 1
	i=$((i + 1))
done

# Update and start, still with Offline on: it must go online, find nothing
# newer than the copyparty it has, and say so instead of starting.
before=$msg
start_server --ez offline true --ez reuseLogin true --ez updateCopyparty true
msg=$(wait_stopped_message "$before") || die "Update and start did not finish"
printf 'message: %s\n' "$msg"
case $msg in
*"No newer copyparty"*) printf 'ok\n' ;;
*"Could not check"*) printf '::warning::Update and start could not reach GitHub from this emulator: %s\n' "$msg" ;;
*) die "Update and start gave an unexpected result" ;;
esac
put_custom "$work/custom.orig"
kill "$adv_pid" 2>/dev/null || true
adv_pid=""

printf '== tunnel (warning only)\n'
start_server --ez tunnel true --ez offline true --ez reuseLogin true
if wait_phase RUNNING 120; then
	url=$(state_field tunnelUrl)
	if [ -n "$url" ]; then
		printf 'tunnel: %s\n' "$url"
		# 1 MiB upload requests through the tunnel; see copyparty.conf.in.
		adb shell run-as "$pkg" cat files/pdd/copyparty.conf | grep -q '^ *u2sz: 1' ||
			die "copyparty.conf has no u2sz: 1 with the tunnel up"
		printf 'copyparty.conf has u2sz: 1\n'
		ok=0
		i=0
		while [ "$i" -lt 20 ]; do
			if body=$(curl -fsS -m 15 -u "$user:$pass" "$url/hello.txt" 2>/dev/null) && [ "$body" = "$token" ]; then
				ok=1
				break
			fi
			sleep 3
			i=$((i + 1))
		done
		if [ "$ok" -eq 1 ]; then
			printf 'file came back through the tunnel\n'
		else
			printf '::warning::tunnel came up but the file did not come back through it\n'
		fi

		# For the record only: cloudflared picks QUIC, or HTTP/2 when QUIC
		# can't connect.
		proto=$(adb shell run-as "$pkg" cat files/pdd/server.log | grep 'Registered tunnel connection' |
			sed -n 's/.*protocol=\([a-z0-9]*\).*/\1/p' | head -n 1)
		printf 'tunnel protocol: %s\n' "${proto:-unknown}"

		if [ "$ok" -eq 1 ]; then
			head -c 33554432 /dev/urandom >"$work/big.bin"
			sent=$(date +%s)
			if curl -fsS -m 300 -u "$user:$pass" -T "$work/big.bin" "$url/big.bin" >/dev/null; then
				took=$(($(date +%s) - sent))
				want=$(cksum <"$work/big.bin")
				got=$(adb shell "cksum < $share/big.bin" | tr -d '\r')
				if [ "$want" = "$got" ]; then
					printf '32 MB upload through the tunnel arrived intact in %ss\n' "$took"
				else
					printf '::warning::32 MB upload through the tunnel arrived different (cksum %s, wanted %s)\n' "$got" "$want"
				fi
			else
				printf '::warning::32 MB upload through the tunnel failed\n'
			fi
		fi
	else
		printf '::warning::no tunnel: %s\n' "$(state_field tunnelProblem)"
		adb shell run-as "$pkg" cat files/pdd/server.log | grep 'cloudflared' | tail -n 30 || true
	fi
	stop_server
else
	printf '::warning::server with the tunnel did not reach RUNNING\n'
	dump_log
fi

printf '\nPASS\n'
