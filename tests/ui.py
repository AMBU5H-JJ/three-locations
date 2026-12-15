"""Exercise real map taps on one connected Android emulator."""
import re
import secrets
import sys
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "app.threelocations"
BUILD = Path("build")


def adb(*args, timeout=120):
    return subprocess.check_output(["adb", "-e", *map(str, args)], timeout=timeout,
                                   stderr=subprocess.DEVNULL)


def hierarchy():
    # Use a fresh shell-private path, never the shared sdcard or a host file.
    path = "/data/local/tmp/three-" + secrets.token_hex(12) + ".xml"
    try:
        adb("shell", "uiautomator", "dump", path)
        return ET.fromstring(adb("exec-out", "cat", path))
    finally:
        adb("shell", "rm", "-f", path)


def snapshot(expected):
    for _ in range(6):
        tree = hierarchy()
        deny = next((n for n in tree.iter("node")
                     if n.get("package", "").endswith("permissioncontroller")
                     and n.get("resource-id", "").endswith("/permission_deny_button")), None)
        if deny is not None:
            tap([deny], deny.get("text"))
            continue
        nodes = [n for n in tree.iter("node") if n.get("package") == PACKAGE]
        if any(n.get("text") == expected for n in nodes):
            return nodes
        time.sleep(1)
    raise AssertionError("Expected UI state missing")


def tap(nodes, label, x=.5, y=.5):
    n = next(n for n in nodes if label in (n.get("text"), n.get("content-desc")))
    l, t, r, b = map(int, re.findall(r"-?\d+", n.get("bounds")))
    adb("shell", "input", "tap", int(l+x*(r-l)), int(t+y*(b-t)))
    time.sleep(.8)


def distances(nodes):
    result = [n.get("text") for n in nodes if n.get("text").endswith((" 公里", " 米"))]
    if len(result) != 2 or "0 米" in result:
        raise AssertionError("Invalid distance state")
    return result


def run():
    if adb("shell", "getprop", "ro.kernel.qemu").strip() != b"1":
        raise RuntimeError("Dedicated emulator required")
    adb("install", "-r", BUILD / "three-locations.apk", timeout=240)
    adb("shell", "am", "start", "-W", "-S", "-n", PACKAGE + "/.MainActivity")
    nodes = snapshot("等待选点")
    print("Startup passed", flush=True)
    for x, y, expected in [
        (.25, .33, "点击地图设置对方出发点 · 直线距离"),
        (.70, .35, "点击地图设置见面地点 · 直线距离"),
        (.51, .72, "直线距离已更新 · 点下方位置可重选"),
    ]:
        tap(nodes, "地图选点", x, y)
        nodes = snapshot(expected)
    first = distances(nodes)
    print("Three points passed", flush=True)
    # Use either resource locale. Do not submit any coordinates to the network.
    chinese = any(n.get("text") == "实际车程" for n in nodes)
    tap(nodes, "实际车程" if chinese else "Driving")
    check = "查车程" if chinese else "Check drive"
    nodes = snapshot(check)
    if sum(n.get("text") == "—" for n in nodes) != 2:
        raise AssertionError("Straight distances shown as road trips")
    tap(nodes, check)
    snapshot("确认查询" if chinese else "Confirm")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap(snapshot(check), "推荐" if chinese else "Suggest")
    snapshot("确认查询" if chinese else "Confirm")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap(snapshot(check), "直线距离" if chinese else "Straight line")
    nodes = snapshot("直线距离已更新 · 点下方位置可重选")
    if distances(nodes) != first:
        raise AssertionError("Mode change changed selection")
    tap(nodes, "见面地点")
    nodes = snapshot("点击地图设置见面地点 · 直线距离")
    tap(nodes, "地图选点", .24, .68)
    nodes = snapshot("直线距离已更新 · 点下方位置可重选")
    if any(a == b for a, b in zip(first, distances(nodes))):
        raise AssertionError("Distances did not refresh")
    print("Replacement passed", flush=True)
    tap(nodes, "清空")
    tap(snapshot("清空位置"), "清空位置")
    nodes = snapshot("等待选点")
    if sum(n.get("text") == "—" for n in nodes) != 2:
        raise AssertionError("Reset failed")
    print("UI test passed")


def main():
    try:
        run()
    except Exception:
        # Never emit command output, UI text, XML, device logs or screen pixels.
        print("UI test failed", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
