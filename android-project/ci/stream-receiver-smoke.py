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

button = next((n for n in ui() if n.get("content-desc") in ("استقبال البث", "Receive stream")), None)
assert button is not None, "Receiver button missing"
x1, y1, x2, y2 = map(int, re.findall(r"\d+", button.get("bounds", "")))
adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
time.sleep(2)
if "ReceiveStreamActivity" not in adb("shell", "dumpsys", "activity", "activities").split("topResumedActivity=")[-1]:
    adb("shell", "input", "keyevent", "KEYCODE_DPAD_CENTER")
    time.sleep(2)
labels = [n.get("text", "") for n in ui()]
assert any("MIRA — استقبال البث" in t or "MIRA — Receive stream" in t for t in labels), labels
assert not any("تعذر بدء الاستقبال" in t or "Unable to start receiver" in t for t in labels), labels
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(1)
assert any(n.get("content-desc") in ("استقبال البث", "Receive stream") for n in ui())
print("STREAM RECEIVER UI OPEN AND BACK PASSED")
