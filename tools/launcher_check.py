"""Exercise a fresh API 35 emulator. Run only on a disposable test device."""

from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)])


def screen(name):
    (shots / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p"))


def find(pattern, *, tap=False, tries=5):
    for _ in range(tries):
        time.sleep(1)
        adb("shell", "uiautomator", "dump", "/sdcard/launcher.xml")
        data = adb("exec-out", "cat", "/sdcard/launcher.xml")
        (shots / "latest.xml").write_bytes(data)
        tree = ET.fromstring(data)
        for node in tree.iter("node"):
            for attribute in ("text", "content-desc"):
                if re.search(pattern, node.get(attribute, ""), re.I):
                    if tap:
                        x, y, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                        adb("shell", "input", "tap", (x + right) // 2, (y + bottom) // 2)
                    print("Found", pattern, flush=True)
                    return
    raise RuntimeError("Missing " + pattern)


package = "io.github.rajpreetcodes.clawedmidgets"
shots = Path("screenshots")
shots.mkdir(exist_ok=True)
try:
    adb("install", "-r", "android/app/build/outputs/apk/debug/app-debug.apk")
    adb("shell", "am", "start", "-W", "-n", package + "/.MainActivity")
    find("New widget")
    screen("library")
    find("^Water$", tap=True)
    find("Glasses today")
    screen("editor")
    find("Save widget", tap=True)
    find("Pin saved", tap=True)
    find(r"^Add( to (the )?home screen| automatically)?$", tap=True)
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    find("Increase Glasses today", tap=True)
    find(r"1 / 8")
    screen("home")
    find("Decrease Glasses today", tap=True)
    find("0 / 8")
    print("Both native launcher actions worked.")
finally:
    screen("last")
    (shots / "crash.txt").write_bytes(adb("logcat", "-b", "crash", "-d", "-t", 80))
