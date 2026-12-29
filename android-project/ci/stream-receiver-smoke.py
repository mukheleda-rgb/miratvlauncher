"""Check that the merged receiver is reachable from the real launcher UI."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=40)

def ui():
    for _ in range(3):
        try:
            adb("shell", "uiautomator", "dump", "/sdcard/mira-receiver.xml")
            return list(ET.fromstring(adb("shell", "cat", "/sdcard/mira-receiver.xml")).iter("node"))
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(1)
    raise RuntimeError("Cannot inspect receiver UI")

def tap(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
    x, y = (x1+x2)//2, (y1+y2)//2
    for bar in (n for n in ui() if n.get("resource-id") in
                ("android:id/navigationBarBackground", "android:id/statusBarBackground")):
        a, b, c, d = map(int, re.findall(r"\d+", bar.get("bounds", "")))
        assert not (a <= x < c and b <= y < d), ("Button under system bar", node.attrib, bar.attrib)
    adb("shell", "input", "tap", str(x), str(y))

def find_button(labels):
    for _ in range(3):
        tree = ui()
        node = next((n for n in tree if n.get("content-desc") in labels), None)
        if node is not None:
            return node
        time.sleep(0.5)
    raise AssertionError(("Missing button", labels, [
        (n.get("text"), n.get("content-desc"), n.get("bounds"), n.get("focused"))
        for n in tree if n.get("text") or n.get("content-desc")
    ]))

def open_receiver():
    tap(find_button(("استقبال البث", "Receive stream")))
    time.sleep(2)
    if "ReceiveStreamActivity" not in adb("shell", "dumpsys", "activity", "activities").split("topResumedActivity=")[-1]:
        adb("shell", "input", "keyevent", "KEYCODE_DPAD_CENTER")
        time.sleep(2)
    labels = [n.get("text", "") for n in ui()]
    assert any("MIRA — استقبال البث" in t or "MIRA — Receive stream" in t for t in labels), labels
    assert not any("تعذر بدء الاستقبال" in t or "Unable to start receiver" in t for t in labels), labels

open_receiver()
find_button(("تشغيل", "Play"))
find_button(("إيقاف", "Stop"))
tap(find_button(("ملء الشاشة", "Full screen")))
time.sleep(1)
find_button(("عرض داخل إطار", "Boxed view"))
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(1)
open_receiver()
tap(find_button(("عرض داخل إطار", "Boxed view")))
time.sleep(1)
find_button(("ملء الشاشة", "Full screen"))
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(1)
find_button(("استقبال البث", "Receive stream"))
print("STREAM RECEIVER ICONS, FULLSCREEN PREFERENCE, OPEN AND BACK PASSED")
