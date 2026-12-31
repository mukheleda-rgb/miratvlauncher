"""Exercise long press on the top screensaver control, including release."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=40)

def ui():
    for _ in range(4):
        try:
            adb("shell", "uiautomator", "dump", "/sdcard/mira-saver-menu.xml")
            return list(ET.fromstring(adb("shell", "cat", "/sdcard/mira-saver-menu.xml")).iter("node"))
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(1)
    raise RuntimeError("Could not inspect screensaver menu")

button = next((n for n in ui() if n.get("content-desc", "") in
               ("شاشة التوقف؛ ضغط مطول للإعدادات", "Screensaver; long press for settings")), None)
assert button is not None, "Missing screensaver button"
x1,y1,x2,y2=map(int,re.findall(r"\d+",button.get("bounds","")))
x,y=str((x1+x2)//2),str((y1+y2)//2)
adb("shell","input","swipe",x,y,x,y,"900")
time.sleep(2)
labels=[n.get("text","") for n in ui()]
assert any(t in ("إعدادات شاشة التوقف","Screensaver settings") for t in labels), labels
assert any(t in ("موقع الساعة","Clock position") for t in labels), labels
assert any(t in ("موقع الودجت","Widget position") for t in labels), labels
adb("shell","input","keyevent","KEYCODE_BACK")
time.sleep(1)
assert not any(n.get("text") in ("إعدادات شاشة التوقف","Screensaver settings") for n in ui())
print("SCREENSAVER LONG PRESS MENU REMAINS OPEN AND BACK PASSED")
