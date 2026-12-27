"""Behaviour checks for the review branch. Prints what happens; never fails the run by itself."""
import json, re, subprocess, sys, time, traceback, urllib.request
import xml.etree.ElementTree as ET

PKG = "tech.rimolde.partydrop.test"
CTL = PKG + "/tech.rimolde.partydrop.DebugControlActivity"
UI = PKG + "/tech.rimolde.partydrop.MainActivity"
SHARE = "/storage/emulated/0/pdtest"


def host(*a, t=120):
    return subprocess.run(a, capture_output=True, text=True, errors="replace", timeout=t).stdout


def sh(cmd, t=120):
    return host("adb", "shell", cmd, t=t).replace("\r", "")


def say(*a):
    print("RESULT", *a, flush=True)


def state():
    try:
        return json.loads(sh(f"run-as {PKG} cat files/pdd/state.json"))
    except Exception:
        return {}


def brief(s=None):
    s = s if s is not None else state()
    return {k: s.get(k) for k in ("phase", "message", "tunnelUrl", "tunnelProblem", "lanUrls")}


def pid(name=PKG + ":server"):
    for l in sh("ps -A -o PID,NAME").splitlines():
        f = l.split()
        if len(f) == 2 and f[1] == name:
            return f[0]
    return ""


def log(n=8, pat="partydrop:"):
    out = re.sub(r"\x1b\[[0-9;]*m", "", sh(f"run-as {PKG} cat files/pdd/server.log"))
    return [l[:170] for l in out.splitlines() if re.search(pat, l)][-n:]


def start(extra=""):
    sh(f"am start -n {CTL} --es action start --es folder {SHARE} --ei port 3923 --ez offline true --ez reuseLogin true {extra}")


def stop():
    sh(f"am start -n {CTL} --es action stop")


def wait(phase, limit=60):
    end = time.time() + limit
    while time.time() < end:
        if state().get("phase") == phase:
            return True
        time.sleep(1)
    return False


def reset():
    if pid():
        stop()
        for _ in range(20):
            if not pid():
                break
            time.sleep(1)
    time.sleep(1)


def texts():
    for _ in range(4):
        sh("uiautomator dump /sdcard/ui.xml")
        try:
            root = ET.fromstring(sh("cat /sdcard/ui.xml"))
            return [(n.get("text"), n.get("bounds"), n.get("class")) for n in root.iter("node") if n.get("text")]
        except ET.ParseError:
            time.sleep(1)
    return []


def words():
    return [t[:140] for t, _, _ in texts()]


def tap(label, scroll=False):
    for _ in range(8 if scroll else 2):
        for t, b, _ in texts():
            if t == label:
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", b))
                sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
                time.sleep(1.5)
                return True
        if scroll:
            w, h = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
            sh(f"input swipe {w // 2} {h * 7 // 10} {w // 2} {h * 4 // 10} 400")
        time.sleep(0.7)
    say("tap: not found:", label, words()[:12])
    return False


def ui():
    sh(f"am start -n {UI}")
    time.sleep(3)


def crashes():
    out = host("adb", "logcat", "-d", "-b", "crash")
    return [l[-190:] for l in out.splitlines() if "AndroidRuntime" in l][:7]


def clear_log():
    host("adb", "logcat", "-b", "all", "-c")


def c_baseline():
    t = time.time()
    start()
    say("first start reached RUNNING:", wait("RUNNING", 300), round(time.time() - t), "s", brief())
    reset()


def c_stop_sweep():
    for d in [round(0.8 + 0.07 * i, 2) for i in range(22)]:
        sh(f"am start -n {CTL} --es action start --es folder {SHARE} --ei port 3923 --ez offline true --ez reuseLogin true >/dev/null; "
           f"sleep {d}; am start -n {CTL} --es action stop >/dev/null")
        t = time.time()
        while pid() and time.time() - t < 25:
            time.sleep(0.3)
        say(f"stop {d}s after start: gone after {time.time() - t:.1f}s", state().get("message"), "| listened:", bool(log(1, "listening @")), log(2)[-2:])
        time.sleep(1)


def c_port_in_use():
    p = subprocess.Popen(["adb", "shell", "toybox nc -s 127.0.0.1 -p 3923 -L cat"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(2)
    start()
    seen = []
    for _ in range(40):
        s = state()
        k = (s.get("phase"), s.get("message"))
        if not seen or seen[-1] != k:
            seen.append(k)
        if s.get("phase") == "STOPPED" and len(seen) > 2:
            break
        time.sleep(0.15)
    say("port in use, states seen:", seen, log(6))
    p.kill()
    sh("pkill -f 'nc -s 127.0.0.1'")
    reset()


def c_kill_server():
    ui()
    start("--ez tunnel true")
    say("with tunnel:", wait("RUNNING", 90), brief())
    ui()
    cf = pid("libcloudflared.so")
    if state().get("tunnelUrl") and cf:
        sh(f"kill -9 {cf}")
        time.sleep(12)
        say("cloudflared killed, 12 s later:", brief(), "| Home:", words())
        reset()
        start("--ez tunnel true")
        wait("RUNNING", 90)
        ui()
    say("before killing the server: server", pid(), "cloudflared", pid("libcloudflared.so"))
    sh(f"kill -9 {pid()}")
    time.sleep(5)
    say("server killed, 5 s later: server", repr(pid()), "cloudflared", repr(pid("libcloudflared.so")), brief(), "| Home:", words())
    say("notification left:", "Sharing" in sh("dumpsys notification --noredact"))
    start()
    say("starts again:", wait("RUNNING", 60))
    reset()


def c_kill_shade():
    start()
    wait("RUNNING", 60)
    sh(f"kill -9 {pid()}")
    time.sleep(4)
    sh("cmd statusbar expand-notifications")
    time.sleep(2)
    say("shade 4 s after the server was killed:", [w for w in words() if "Sharing" in w or w == "Stop"])
    sh("cmd statusbar collapse")


def c_update_start():
    start("--ez updateCopyparty true")
    time.sleep(12)
    wait("STOPPED", 30)
    ui()
    say("update and start with nothing newer:", state().get("message"), "| advisoryUrl:", state().get("advisoryUrl"), "| Home:", words()[2:9])


def c_wifi():
    sh("svc wifi disable; svc data disable")
    time.sleep(6)
    start()
    wait("RUNNING", 60)
    say("started without a network:", brief()["lanUrls"])
    sh("svc wifi enable; svc data enable")
    time.sleep(40)
    say("40 s after the network came back:", brief()["lanUrls"], "| device has:", re.findall(r"(\S+)\s+inet (\S+)", sh("ip -o -4 addr")))
    ui()
    say("Home:", words())
    reset()


def c_rotate():
    ui()
    tap("Settings")
    tap("Custom copyparty settings", scroll=True)
    f = [b for t, b, c in texts() if "EditText" in (c or "")]
    if not f:
        return say("rotate: no editor", words())
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", f[0]))
    sh(f"input tap {(x1 + x2) // 2} {y1 + 40}")
    sh("input text UNSAVEDTEXT")
    time.sleep(1)
    say("typed, in editor:", any("UNSAVEDTEXT" in w for w, _, _ in texts()))
    sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
    time.sleep(4)
    w = words()
    say("after rotating:", w[:8])
    sh("settings put system user_rotation 0")
    time.sleep(3)
    tap("Settings")
    tap("Custom copyparty settings", scroll=True)
    say("back in the editor, text kept:", any("UNSAVEDTEXT" in w for w, _, _ in texts()))
    sh("input keyevent BACK; input keyevent BACK")


def c_theme():
    def bars():
        m = re.findall(r"apr=([A-Z_| ]+)", sh("dumpsys window windows | grep -A25 'partydrop.test/tech'"))
        return m[:2]
    sh("cmd uimode night no")
    sh(f"am force-stop {PKG}")
    ui()
    say("system light, app theme System:", bars())
    tap("Settings")
    tap("Dark", scroll=True)
    say("system light, app theme Dark:", bars())
    sh(f"am force-stop {PKG}")
    ui()
    say("same, app reopened:", bars())
    tap("Settings")
    tap("System", scroll=True)


def c_notification():
    def shade():
        sh("cmd statusbar expand-notifications")
        time.sleep(2)
        r = [w for w in words() if "Sharing" in w or w == "Stop"]
        sh("cmd statusbar collapse")
        return r
    sh(f"pm revoke {PKG} android.permission.POST_NOTIFICATIONS; pm set-permission-flags {PKG} android.permission.POST_NOTIFICATIONS user-set")
    time.sleep(1)
    start()
    wait("RUNNING", 60)
    say("notification without the permission:", shade())
    sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    time.sleep(5)
    say("5 s after granting it, still running:", state().get("phase"), shade())
    reset()
    start()
    wait("RUNNING", 60)
    say("next run:", shade())
    reset()


def c_log_select():
    start()
    wait("RUNNING", 60)
    host("adb", "forward", "tcp:3923", "tcp:3923")
    clear_log()
    ui()
    tap("Log")
    sh("input swipe 400 900 400 900 1500")
    for i in range(12):
        for j in range(15):
            try:
                urllib.request.urlopen(f"http://127.0.0.1:3923/no-{i}-{j}", timeout=3)
            except Exception:
                pass
        sh("input swipe 400 1300 400 700 200" if i % 2 else "input swipe 400 700 400 1300 200")
    time.sleep(2)
    say("Log screen with a selection while it fills: app alive", bool(pid(PKG)), crashes())
    reset()


def c_full():
    start()
    wait("RUNNING", 60)
    ui()
    clear_log()
    free = int(sh("df -k /data | tail -1").split()[3])
    sh(f"run-as {PKG} fallocate -l {max(free - 20000, 0)}k files/filler", t=300)
    sh(f"run-as {PKG} sh -c 'cat /dev/zero >files/filler2'", t=300)
    sh(f"run-as {PKG} sh -c 'cat /dev/zero >files/filler3'", t=60)
    say("storage:", sh("df -k /data | tail -1").split()[3:5], "write test:", sh(f"run-as {PKG} sh -c 'echo x >files/x' 2>&1").strip()[-60:])
    stop()
    time.sleep(6)
    say("Stop on full storage: server", repr(pid()), brief(), crashes())
    clear_log()
    start()
    time.sleep(6)
    say("Start on full storage: server", repr(pid()), state().get("phase"), crashes()[:3])
    sh(f"run-as {PKG} rm -f files/filler files/filler2 files/filler3 files/x")
    reset()


def main():
    apk = sys.argv[1]
    print(host("adb", "install", "-r", "-g", apk))
    host("adb", "root")
    time.sleep(4)
    host("adb", "wait-for-device")
    sh(f"appops set --uid {PKG} MANAGE_EXTERNAL_STORAGE allow; dumpsys deviceidle whitelist +{PKG}; mkdir -p {SHARE}; echo hi >{SHARE}/hello.txt")
    tag = host("gh", "release", "view", "--repo", "9001/copyparty", "--json", "tagName", "--jq", ".tagName").strip()
    host("gh", "release", "download", tag, "--repo", "9001/copyparty", "--pattern", "copyparty-sfx.py", "--dir", "/tmp", "--clobber")
    host("adb", "push", "/tmp/copyparty-sfx.py", "/data/local/tmp/sfx.py")
    sh(f"chmod 644 /data/local/tmp/sfx.py; run-as {PKG} mkdir -p files/pdd; run-as {PKG} sh -c 'cat /data/local/tmp/sfx.py >files/pdd/copyparty-sfx.py; echo copyparty={tag} >files/pdd/versions.txt'")
    for f in (c_baseline, c_stop_sweep, c_rotate, c_theme, c_kill_shade, c_update_start, c_full):
        print("==", f.__name__, flush=True)
        try:
            f()
        except Exception:
            say(f.__name__, "did not finish:", traceback.format_exc()[-400:])
            try:
                reset()
            except Exception:
                pass


main()
