#!/system/bin/sh
# Runs on the emulator as root (the smoke test pushes it there): the state of
# one process, each of its threads, and their backtraces.
pid=$1
grep -E 'State|Sig|Threads' "/proc/$pid/status"
for t in /proc/"$pid"/task/*; do
	printf '%s state=%s wchan=%s\n' "$(cat "$t/comm")" "$(cut -d' ' -f3 "$t/stat")" "$(cat "$t/wchan" 2>/dev/null)"
done
debuggerd -b "$pid" 2>&1 | head -n 500
