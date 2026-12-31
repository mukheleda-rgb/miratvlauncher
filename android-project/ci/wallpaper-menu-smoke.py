"""Verify the real floating menu survives the opening touch long press."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=30)

def nodes():
    for _ in range(4):
        try:
            adb("shell", "rm", "-f", "/sdcard/mira-wallpaper-test.xml")
            adb("shell", "uiautomator", "dump", "/sdcard/mira-wallpaper-test.xml")
            return list(ET.fromstring(
                adb("shell", "cat", "/sdcard/mira-wallpaper-test.xml")).iter("node"))
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(1)
    raise RuntimeError("Could not inspect launcher UI")

def menu_visible(items):
    return any(n.get("text") in ("Online wallpapers", "الخلفيات المتجددة") for n in items)

# The screensaver now also has a long-press settings menu. Match the
# wallpaper control itself, not the generic long-press hint.
# Cold start may finish Activity launch before the first Compose home frame.
# Wait for the actual control, not a stale dump, and preserve the full assertion.
button = None
closed_pixel_anr = False
deadline = time.monotonic() + 45
while button is None:
    items = nodes()
    # Fresh emulator Pixel Launcher can ANR during boot and put a system
    # dialog over the successfully launched MIRA activity. Dismiss only
    # that exact unrelated ANR, once, then reassert real MIRA UI.
    if not closed_pixel_anr and any(
            n.get("package") == "android" and
            n.get("text") == "Pixel Launcher isn't responding" for n in items):
        close = next(n for n in items if n.get("package") == "android"
                     and n.get("text") == "Close app")
        a, b, c, d = map(int, re.findall(r"\d+", close.get("bounds", "")))
        adb("shell", "input", "tap", str((a+c)//2), str((b+d)//2))
        adb("shell", "am", "start", "-W", "-n",
            "com.mokhalad.miratvlauncher/.MainActivity")
        closed_pixel_anr = True
        print("Dismissed unrelated Pixel Launcher startup ANR; rechecking MIRA")
        time.sleep(2)
        continue
    button = next((n for n in items if n.get("content-desc", "") in
                   ("Next wallpaper; long press for options",
                    "خلفية جديدة؛ ضغط مطول للإعدادات")), None)
    if button is not None or time.monotonic() >= deadline:
        break
    time.sleep(1)
assert button is not None, "Wallpaper control not found: " + repr([
    (n.get("package"), n.get("text"), n.get("content-desc"))
    for n in items if n.get("text") or n.get("content-desc")
])
x1, y1, x2, y2 = map(int, re.findall(r"\d+", button.get("bounds", "")))
x, y = str((x1 + x2) // 2), str((y1 + y2) // 2)
adb("shell", "input", "swipe", x, y, x, y, "900")
time.sleep(2)
menu = nodes()
assert menu_visible(menu), "Wallpaper menu disappeared or did not open: " + repr([(n.get("text"), n.get("content-desc"), n.get("focused")) for n in menu if n.get("text") or n.get("content-desc")])
labels = [n.get("text", "") for n in menu]
assert any("Bing" in t for t in labels), labels
assert any("Picsum Photos" in t for t in labels), labels
assert not any("Google Photos" in t or "صور غوغل" in t for t in labels), labels
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(1)
assert not menu_visible(nodes()), "Wallpaper menu did not close on Back"
print("WALLPAPER MENU LONG-PRESS, PROVIDERS AND BACK PASSED")
