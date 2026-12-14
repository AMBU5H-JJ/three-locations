import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=30)


def screenshot(name):
    data = adb("exec-out", "screencap", "-p")
    if not data.startswith(b"\x89PNG"):
        raise RuntimeError("Invalid screenshot")
    Path(f"build/{name}.png").write_bytes(data)


def button(label):
    for _ in range(8):
        adb("shell", "uiautomator", "dump", "/sdcard/window.xml")
        root = ET.fromstring(adb("exec-out", "cat", "/sdcard/window.xml"))
        for node in root.iter("node"):
            if node.get("text") == label and node.get("package") == package:
                return map(int, re.findall(r"\d+", node.get("bounds")))
        time.sleep(0.5)
    raise AssertionError(label)


package = "app.threelocations.demo"
try:
    print(adb("install", "-r", "build/demo.apk").decode())
    print(adb("shell", "am", "start", "-W", "-S", "-n", package + "/.MainActivity").decode())
    left, top, right, bottom = button("Clicks: 0")
    screenshot("before")
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
    button("Clicks: 1")
    screenshot("after")
    print("UI test passed")
except Exception:
    screenshot("failure")
    raise
finally:
    Path("build/logcat.log").write_bytes(adb("logcat", "-d", "-t", "2000"))
