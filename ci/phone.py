"""Never lose a recording: run against an emulator with the debug APK.  python3 ci/phone.py app-debug.apk

A story is recorded and the app is killed outright; another with a phone call in the middle; a third, and the power is
cut. After each the app is opened again and what it kept is compared with what had been recorded. Writes
results/recovery.json and screenshots in shots/.
"""

import json
import re
import subprocess
import sys
import time
from pathlib import Path

PKG = "dadi.kahani"
DATA = f"/data/data/{PKG}/files/quilt"
SHOTS = Path("shots")


def adb(*args, check=True, binary=False, timeout=600):
    done = subprocess.run(["adb", *args], capture_output=True, check=False, timeout=timeout)
    if check and done.returncode:
        sys.exit(f"adb {' '.join(args)} failed: {done.stderr.decode(errors='replace')}")
    return done.stdout if binary else done.stdout.decode(errors="replace")


def shell(command, check=False):
    return adb("shell", command, check=check)


def own(command):
    """As the app, so that it works whether or not adb is root."""
    return shell(f"run-as {PKG} sh -c '{command}'")


def shot(name):
    SHOTS.mkdir(exist_ok=True)
    (SHOTS / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))


def screen():
    shell("uiautomator dump /data/local/tmp/ui.xml")
    return shell("cat /data/local/tmp/ui.xml; rm -f /data/local/tmp/ui.xml")


def tap(label, tries=20):
    for _ in range(tries):
        xml = screen()
        found = re.search(rf'text="{re.escape(label)}[^"]*"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
        if found:
            a, b, c, d = map(int, found.groups())
            shell(f"input tap {(a + c) // 2} {(b + d) // 2}")
            return
        if "isn't responding" in xml:
            shell("input keyevent ENTER")
        elif _ % 3 == 2:
            # A small phone may have it further down the page.
            shell("input swipe 160 500 160 200 300")
        time.sleep(2)
    print(screen()[:4000])
    sys.exit(f"no button {label}")


def clock():
    return float(shell("date +%s.%N", check=True))


def size(path):
    found = own(f"stat -c %s {path} 2>/dev/null").strip()
    return int(found) if found.isdigit() else 0


def recording():
    names = [n for n in own(f"ls {DATA}/rec 2>/dev/null").split() if n.endswith(".aac")]
    return f"{DATA}/rec/{names[0]}" if names else None


def on_disk(path):
    """Seconds of sound in the file being written: AAC frames of 1024 samples, counted by their headers."""
    data = adb("exec-out", f"run-as {PKG} cat {path}", binary=True)
    at = frames = 0
    while at + 7 <= len(data) and data[at] == 0xFF and data[at + 1] & 0xF0 == 0xF0:
        n = (data[at + 3] & 3) << 11 | data[at + 4] << 3 | data[at + 5] >> 5
        if n < 7 or at + n > len(data):
            break
        at += n
        frames += 1
    return frames * 1024 / 44100


def stories():
    text = own(f"cat {DATA}/collection.json 2>/dev/null")
    return json.loads(text).get("stories", []) if text.strip().startswith("{") else []


def why():
    """What was on the screen and what the app said. The shell's own complaints about run-as are left out."""
    print("on the screen:", re.findall(r'text="([^"]+)"', screen())[:40])
    print(shell(f"dumpsys package {PKG} | grep -E 'RECORD_AUDIO|POST_NOTIFICATIONS'"))
    print(own(f"ls -lR {DATA}"))
    print(shell("df /data | tail -1; dumpsys audio | grep -iE 'silenc|mode \\(|AudioRecord' | tail -15"))
    print(shell(f"logcat -d -v brief | grep -v 'avc:' | grep -E 'AndroidRuntime|AudioRecord|AudioFlinger|APM_|MediaCodec|CCodec|ActivityManager.*{PKG}|ForegroundService|Toast|{PKG}' | tail -80"))


def telephone():
    """What Android says of the call, and of who may hear the microphone."""
    lines = shell("dumpsys telephony.registry | grep -m1 mCallState; dumpsys audio | grep -m2 -iE 'mode( |\\()|actual mode'; dumpsys audio | grep -iE 'silenced' | tail -3")
    return " / ".join(line.strip() for line in lines.splitlines())


def launch():
    shell("input keyevent WAKEUP; wm dismiss-keyguard")
    shell(f"am start -W -n {PKG}/dadi.app.MainActivity")


def home():
    """Back to the first page, as a person would go: the app comes back where it was left."""
    for _ in range(5):
        xml = screen()
        if 'text="वे बोलने लगी हैं' in xml or 'text="वापस' not in xml:
            return
        tap("वापस", tries=1)
        time.sleep(1)


def answer():
    """
    Answer the ringing telephone. Which way works differs between Android versions, so try the headset's
    button, the call key and then the dialler's own word, until the telephone says the call is on.
    """
    def on():
        time.sleep(3)
        return "mCallState=2" in telephone()

    for key in ("KEYCODE_HEADSETHOOK", "KEYCODE_CALL"):
        shell(f"input keyevent {key}")
        if on():
            print("answered with", key)
            return
    found = re.search(r'(?:text|content-desc)="(?i:answer)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', screen())
    if found:
        a, b, c, d = map(int, found.groups())
        shell(f"input tap {(a + c) // 2} {(b + d) // 2}")
        if on():
            print("answered by touching Answer")
            return
    print("could not answer the call; on the screen:", re.findall(r'(?:text|content-desc)="([^"]+)"', screen())[:40])


def still(limit=30):
    """Wait until the screen is the same twice running. A phone just restarted redraws its pages, and a press can be lost."""
    before = None
    for _ in range(limit // 2):
        xml = screen()
        if xml == before:
            return
        before = xml
        time.sleep(2)
    print("the screen never held still")


def begin():
    """Press the one button, and note when sound first reached the disk. Returns how often it had to be pressed."""
    launch()
    home()
    for press in range(1, 4):
        still()
        tap("वे बोलने लगी हैं")
        for _ in range(50):
            path = recording()
            if path and size(path) > 0:
                return path, clock(), press
            time.sleep(0.2)
        print(f"nothing written after press {press};", "still on the first page" if 'text="वे बोलने लगी हैं' in screen() else "the first page is gone", flush=True)
    shot("no-sound")
    why()
    pid = shell(f"pidof {PKG}").strip()
    print("what the app logged:", shell(f"logcat -d -v time --pid={pid or 0} | tail -60"))
    sys.exit("nothing is being written")


def newest(before):
    for _ in range(60):
        new = [s for s in stories() if s["id"] not in before]
        if new:
            return new[0]
        time.sleep(1)
    print(own(f"ls -l {DATA} {DATA}/rec {DATA}/audio"))
    sys.exit("the story did not come back")


def killed():
    # Killed outright, with the screen off.
    before = {s["id"] for s in stories()}
    path, started, _ = begin()
    time.sleep(5)
    shot("recording")
    shell("input keyevent SLEEP")
    a = size(path)
    time.sleep(20)
    grew = size(path) - a
    pid = shell(f"pidof {PKG}").strip()
    killed = clock()
    written = on_disk(path)
    own(f"kill -9 {pid}")
    time.sleep(2)
    launch()
    story = newest(before)
    time.sleep(2)
    shot("after-kill")
    return {"clock_seconds": round(killed - started, 1), "on_disk_before_seconds": round(written, 2), "kept_seconds": story["ms"] / 1000, "grew_with_screen_off_bytes": grew}


def power_cut():
    # The power goes: the kernel is restarted with nothing written out that was not already.
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    before = {s["id"] for s in stories()}
    path, started, _ = begin()
    time.sleep(30)
    cut = clock()
    written = on_disk(path)
    subprocess.run(["adb", "shell", "echo b > /proc/sysrq-trigger"], capture_output=True, check=False, timeout=30)
    time.sleep(15)
    adb("wait-for-device")
    for _ in range(120):
        if shell("getprop sys.boot_completed").strip() == "1":
            break
        time.sleep(5)
    time.sleep(20)
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    launch()
    story = newest(before)
    time.sleep(2)
    shot("after-power-cut")
    result = {"clock_seconds": round(cut - started, 1), "on_disk_before_seconds": round(written, 2), "kept_seconds": story["ms"] / 1000}
    # And the next story can be begun straight away.
    result["presses_to_record_again"] = begin()[2]
    result["records_again"] = True
    shell(f"am force-stop {PKG}")
    return result


def call():
    # A telephone call in the middle. The emulator can ring itself.
    before = {s["id"] for s in stories()}
    path, started, _ = begin()
    time.sleep(10)
    adb("emu", "gsm", "call", "5551234")
    time.sleep(3)
    ringing = telephone()
    answer()
    talking = telephone()
    a = size(path)
    time.sleep(8)
    grew = size(path) - a
    shot("during-call")
    adb("emu", "gsm", "cancel", "5551234")
    time.sleep(3)
    launch()
    time.sleep(10)
    shot("after-call")
    tap("बस, पूरी हुई")
    tap("हाँ, पूरी हुई")
    # Timed here: the screen can be slow to be read, and the recording goes on until this press.
    ended = clock()
    story = newest(before)
    marks = len(story.get("marks", []))
    print("the telephone while ringing:", ringing, "| after answering:", talking, flush=True)
    return {"elapsed_seconds": round(ended - started, 1), "kept_seconds": story["ms"] / 1000, "bytes_written_during_call": grew, "marks": marks,
            "call_was_answered": "mCallState=2" in talking}


def main():
    results = {}
    adb("wait-for-device")
    adb("install", "-r", "-g", sys.argv[1])
    # Said outright: clearing the app's data after the last test took its permissions with it.
    shell(f"pm grant {PKG} android.permission.RECORD_AUDIO", check=True)
    shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS", check=True)
    shell("settings put system screen_off_timeout 600000")
    shell("settings put secure immersive_mode_confirmations confirmed")

    failed = []
    # The power cut comes last: a telephone that has just been restarted should not decide how the call goes.
    for scenario in (killed, call, power_cut):
        # One that goes wrong must not hide what the others would have shown.
        try:
            results[scenario.__name__] = scenario()
        except SystemExit as error:
            failed.append(f"{scenario.__name__}: {error}")
            shell(f"am force-stop {PKG}")

    Path("results").mkdir(exist_ok=True)
    Path("results/recovery.json").write_text(json.dumps(results, indent=1) + "\n")
    print(json.dumps(results, indent=1))
    for name in ("killed", "power_cut"):
        if name not in results:
            continue
        r = results[name]
        # What was in the file the moment before must still be there; the clock is shown beside it.
        lost = r["on_disk_before_seconds"] - r["kept_seconds"]
        if lost > (1.5 if name == "power_cut" else 0.1) or r["kept_seconds"] < 3:
            failed.append(f"{name}: lost {lost:.1f} s of {r['on_disk_before_seconds']}")
    # The emulator hears silence, which encodes to very little: any steady growth counts.
    if "killed" in results and results["killed"]["grew_with_screen_off_bytes"] < 3000:
        failed.append("recording stopped with the screen off")
    call_ = results.get("call")
    if call_ and call_["call_was_answered"] and not call_["marks"]:
        failed.append("a call was answered and the app did not notice it")
    if failed:
        sys.exit("; ".join(failed))


main()
