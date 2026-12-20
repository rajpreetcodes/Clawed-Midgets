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


def find(pattern, *, tap=False, tries=5, optional=False, tile=False):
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
                        if tile:
                            parents = {child: parent for parent in tree.iter() for child in parent}
                            while node in parents and node.get("clickable") != "true":
                                node = parents[node]
                        x, y, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                        adb("shell", "input", "tap", (x + right) // 2, (y + bottom) // 2)
                    print("Found", pattern, flush=True)
                    return True
    if optional:
        return False
    raise RuntimeError("Missing " + pattern)


package = "io.github.rajpreetcodes.clawedmidgets"
shots = Path("screenshots")
shots.mkdir(exist_ok=True)
try:
    adb("install", "-r", "app.apk")
    adb("shell", "am", "start", "-W", "-n", package + "/.MainActivity")
    find("New widget")
    find("Scan QR")
    screen("library")
    target = "/sdcard/Download/water.json"
    adb("push", "shared/examples/water.json", target)
    adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", "file://" + target)
    find("Import file", tap=True)
    if not find(r"water\.json", tries=2, optional=True):
        find("Show roots|Open navigation drawer|Show locations", tap=True)
        find("^Downloads$", tap=True)
    find(r"water\.json", tap=True, tile=True)
    if find(r"water\.json", tries=1, optional=True):
        screen("picker")
        find(r"water\.json", tap=True, tile=True)
    find("Glasses of water")
    screen("import")
    find("Save & pin", tap=True)
    find(r"^Add( to (the )?home screen| automatically)?$", tap=True)
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    find("Increase Glasses of water", tap=True)
    find(r"1 / 8")
    screen("home")
    find("Decrease Glasses of water", tap=True)
    find("0 / 8")
    for _ in range(8):
        find("Increase Glasses of water", tap=True)
    find("Goal reached")
    screen("goal")
    find("Increase Glasses of water", tap=True)
    find("9 / 8")
    for _ in range(2):
        find("Decrease Glasses of water", tap=True)
    find("7 / 8")
    assert "Goal reached" not in (shots / "latest.xml").read_text(encoding="utf-8")
    print("File import, save and pin, both native launcher actions, completion, overshoot and undo worked.")
finally:
    screen("last")
    (shots / "crash.txt").write_bytes(adb("logcat", "-b", "crash", "-d", "-t", 80))
