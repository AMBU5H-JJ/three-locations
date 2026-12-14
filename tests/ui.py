"""Exercise real map taps on one connected Android emulator."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "app.threelocations"
BUILD = Path("build")


def adb(*args, timeout=120):
    return subprocess.check_output(["adb", *map(str, args)], timeout=timeout)


def screenshot(name):
    data = adb("exec-out", "screencap", "-p")
    if not data.startswith(b"\x89PNG"):
        raise RuntimeError("Invalid screenshot")
    (BUILD / f"{name}.png").write_bytes(data)


def snapshot(expected):
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/window.xml")
        xml = adb("exec-out", "cat", "/sdcard/window.xml")
        tree = ET.fromstring(xml)
        deny = next((n for n in tree.iter("node")
                     if n.get("package", "").endswith("permissioncontroller")
                     and n.get("resource-id", "").endswith("/permission_deny_button")), None)
        if deny is not None:
            tap([deny], deny.get("text"))
            continue
        nodes = [n for n in tree.iter("node") if n.get("package") == PACKAGE]
        if any(n.get("text") == expected for n in nodes):
            print("Found", expected, flush=True)
            return nodes
        time.sleep(1)
    raise AssertionError((expected, [n.get("text") for n in nodes]))


def tap(nodes, label, x=.5, y=.5):
    n = next(n for n in nodes if label in (n.get("text"), n.get("content-desc")))
    l, t, r, b = map(int, re.findall(r"-?\d+", n.get("bounds")))
    adb("shell", "input", "tap", int(l+x*(r-l)), int(t+y*(b-t)))
    time.sleep(.8)


def distances(nodes):
    result = [n.get("text") for n in nodes if n.get("text").endswith((" 公里", " 米"))]
    if len(result) != 2 or "0 米" in result:
        raise AssertionError(result)
    return result


def run():
    print(adb("install", "-r", BUILD / "three-locations.apk", timeout=240).decode())
    print(adb("shell", "am", "start", "-W", "-S", "-n", PACKAGE + "/.MainActivity").decode())
    nodes = snapshot("等待选点")
    for layer in ("矢量图 ▾", "标准图 ▾"):
        if any(n.get("text") == layer for n in nodes):
            tap(nodes, layer)
            choice = "离线概览 · Natural Earth"
            tap(snapshot(choice), choice)
            nodes = snapshot("离线图 ▾")
            break
    screenshot("01-start")
    for x, y, expected in [
        (.25, .33, "点击地图设置对方出发点 · 直线距离"),
        (.70, .35, "点击地图设置见面地点 · 直线距离"),
        (.51, .72, "直线距离已更新 · 点下方位置可重选"),
    ]:
        tap(nodes, "地图选点", x, y)
        nodes = snapshot(expected)
    first = distances(nodes)
    screenshot("02-result")
    tap(nodes, "见面地点")
    nodes = snapshot("点击地图设置见面地点 · 直线距离")
    tap(nodes, "地图选点", .24, .68)
    nodes = snapshot("直线距离已更新 · 点下方位置可重选")
    if any(a == b for a, b in zip(first, distances(nodes))):
        raise AssertionError("Distances did not refresh")
    screenshot("03-edited")
    tap(nodes, "清空")
    tap(snapshot("清空位置"), "清空位置")
    nodes = snapshot("等待选点")
    if sum(n.get("text") == "—" for n in nodes) != 2:
        raise AssertionError("Reset failed")
    print("UI test passed")


if __name__ == "__main__":
    try:
        run()
    except Exception:
        screenshot("failure")
        raise
    finally:
        (BUILD / "logcat.log").write_bytes(adb("logcat", "-d", "-t", "2000"))
