"""Exercise real launcher layout with deterministic settings on CI debug APK only."""
import json
import re
import shlex
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "com.mokhalad.miratvlauncher"

def adb(*args, data=None):
    return subprocess.check_output(["adb", *args], input=data, timeout=40).decode(errors="replace")

def varint(n):
    b = bytearray()
    while n > 127:
        b.append((n & 127) | 128)
        n >>= 7
    b.append(n)
    return bytes(b)

def field(number, data):
    # DataStore preferences.proto: map entry = key (1) + Value (2), Value.string (5).
    return varint((number << 3) | 2) + varint(len(data)) + data

def seed(settings):
    adb("shell", "am", "force-stop", PKG)
    value = field(5, json.dumps(settings).encode())
    payload = field(1, field(1, b"mira_settings_json") + field(2, value))
    cmd = "mkdir -p files/datastore; cat > files/datastore/mira_tv_settings.preferences_pb"
    adb("shell", "-T", "run-as", PKG, "sh", "-c", shlex.quote(cmd), data=payload)
    adb("shell", "am", "start", "-W", "-n", PKG + "/.MainActivity")
    time.sleep(5)

def dump():
    for _ in range(3):
        try:
            adb("shell", "rm", "-f", "/sdcard/mira-layout.xml")
            adb("shell", "uiautomator", "dump", "/sdcard/mira-layout.xml")
            return ET.fromstring(adb("shell", "cat", "/sdcard/mira-layout.xml"))
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(1)
    raise RuntimeError("Cannot inspect real launcher")

def tag(n):
    return n.get("resource-id", "").split(":id/")[-1]

def bounds(n):
    return tuple(map(int, re.findall(r"\d+", n.get("bounds", ""))))

def find(root, name):
    found = [n for n in root.iter("node") if tag(n) == name]
    assert len(found) == 1, (name, [(tag(n), n.get("text"), n.get("bounds")) for n in root.iter("node")])
    return found[0]

def check_alignment(root, row_name, alignment, count, prefix="app-card-"):
    row = find(root, row_name)
    x1, y1, x2, y2 = bounds(row)
    cards = [bounds(n) for n in root.iter("node")
             if tag(n).startswith(prefix) and y1 <= (bounds(n)[1] + bounds(n)[3]) / 2 <= y2]
    assert len(cards) == count, (row_name, cards, bounds(row))
    left, right = min(b[0] for b in cards), max(b[2] for b in cards)
    tol = max(24, (x2 - x1) * .06)
    if alignment == "CENTER":
        assert abs((left + right) / 2 - (x1 + x2) / 2) <= tol, (row_name, alignment, left, right, bounds(row))
    elif alignment == "LEFT":
        assert abs(left - x1) <= tol, (row_name, alignment, left, right, bounds(row))
    else:
        assert abs(right - x2) <= tol, (row_name, alignment, left, right, bounds(row))
    print(f"{row_name}: {alignment}, count={count}, cards={left}..{right}, viewport={x1}..{x2}")

def check_weather(root, design):
    cx1, cy1, cx2, cy2 = bounds(find(root, "mira-clock"))
    wx1, wy1, wx2, wy2 = bounds(find(root, "mira-weather"))
    assert cx2 <= wx1 + 3 or wx2 <= cx1 + 3, (design, "weather overlaps clock", bounds(find(root, "mira-clock")), bounds(find(root, "mira-weather")))
    assert min(cy2, wy2) > max(cy1, wy1), (design, "weather is not beside clock")
    print(f"{design}: clock and weather are side-by-side")

# All installed launchable packages are emulator fixtures, not user information.
packages = set()
for cat in ("LAUNCHER", "LEANBACK_LAUNCHER"):
    result = adb("shell", "cmd", "package", "query-activities", "--brief",
                 "-a", "android.intent.action.MAIN", "-c", "android.intent.category." + cat)
    packages.update(re.findall(r"^\s*([\w.]+)/[^\s]+$", result, re.M))
candidates = packages - {PKG, PKG + ".compat"}
assert len(candidates) >= 2, packages
visible = sorted(candidates)[:2]
# Start with a clean debug build after release installation/long-press smoke.
adb("install", "-r", "android-project/app/build/outputs/apk/debug/app-debug.apk")
base = dict(version=4, languageCode="ar", homeDesign="CLASSIC", widgetsEnabled=False,
            showClock=True, showWeatherCard=True, disableAllEffects=True, screensaverEnabled=False,
            showAppChannels=False, cardWidthDp=100, cardHeightDp=80, itemSpacingDp=10,
            hiddenHomeSections=["recent", "folders", "inputs"], layoutStyle="HORIZONTAL_ROWS",
            gridColumns=5, heroRecommendationsEnabled=False)
for count, app, fav in [(1, "CENTER", "CENTER"), (2, "LEFT", "RIGHT"), (2, "RIGHT", "LEFT")]:
    seed(dict(base, hiddenPackages=sorted(packages - set(visible[:count])),
              favoritePackages=visible[:count], appRowAlignment=app, favoriteRowAlignment=fav))
    tree = dump()
    check_alignment(tree, "app-row", app, count)
    check_alignment(tree, "favorite-row", fav, count)
    check_weather(tree, "CLASSIC")
# In a grid with room for five cards, two remaining apps must center as a group.
for alignment in ("CENTER", "LEFT", "RIGHT"):
    seed(dict(base, layoutStyle="GRID", hiddenHomeSections=["recent", "folders", "inputs", "favorites"],
              hiddenPackages=sorted(packages - set(visible)), appRowAlignment=alignment))
    check_alignment(dump(), "app-grid-row-0", alignment, 2)
for design in ("MAIN", "SPLIT", "ZEN", "HERO"):
    seed(dict(base, homeDesign=design, hiddenPackages=sorted(packages - set(visible)),
              hiddenHomeSections=["recent", "folders", "inputs", "favorites"]))
    check_weather(dump(), design)
for alignment in ("CENTER", "LEFT", "RIGHT"):
    seed(dict(base, homeDesign="MAIN", widgetsEnabled=True, visibleWidgets=["DEVICE"],
              compactWidgetWidthDp=140, compactWidgetHeightDp=110,
              widgetRowAlignment=alignment, hiddenPackages=sorted(packages - set(visible)),
              hiddenHomeSections=["recent", "folders", "inputs", "favorites"]))
    check_alignment(dump(), "widget-row", alignment, 1, prefix="widget-card-")
# Settings header must retain its own clock size and hide home-only controls.
settings_clock_heights = []
for clock_size in (20, 105):
    seed(dict(base, homeClockSizeSp=clock_size,
              hiddenPackages=sorted(packages - set(visible)),
              hiddenHomeSections=["recent", "folders", "inputs", "favorites"]))
    root = dump()
    button = next(n for n in find(root, "top-controls").iter("node")
                  if n.get("content-desc") == "الإعدادات")
    bx1, by1, bx2, by2 = bounds(button)
    adb("shell", "input", "tap", str((bx1+bx2)//2), str((by1+by2)//2))
    time.sleep(2)
    root = dump()
    top = find(root, "top-controls")
    labels = {n.get("content-desc", "") for n in top.iter("node")}
    assert "الرئيسية" in labels and "استقبال البث" not in labels, labels
    assert "بحث عن تطبيق" not in labels and "طريقة العرض" not in labels, labels
    assert "الطقس" in labels, labels
    clock = bounds(find(root, "mira-clock"))
    settings_clock_heights.append(clock[3] - clock[1])
assert abs(settings_clock_heights[0] - settings_clock_heights[1]) <= 2, settings_clock_heights
print("SETTINGS HEADER HIDES HOME CONTROLS AND CLOCK SIZE IS INDEPENDENT")
# Real RSS widget, using two independently verified public category feeds.
# Providers are external; if both are inaccessible, the explicit offline notice must
# appear. The deterministic unit suite also verifies queue advancement and source merging.
for mode in ("CARDS", "TICKER"):
    seed(dict(base, homeDesign="MAIN", widgetsEnabled=True, visibleWidgets=["NEWS"],
              compactWidgetWidthDp=320, compactWidgetHeightDp=220,
              newsSources=["BBC_SPORT_ENGLISH", "BBC_BUSINESS_ENGLISH"],
              newsRotationSeconds=5, newsDisplayMode=mode,
              hiddenPackages=sorted(packages - set(visible)),
              hiddenHomeSections=["recent", "folders", "inputs", "favorites"]))
    observed = set()
    deadline = time.monotonic() + 65
    while time.monotonic() < deadline and len(observed) < 2:
        tree = dump()
        for n in tree.iter("node"):
            if tag(n) == "news-current-headline" and n.get("text"):
                observed.add(n.get("text"))
            elif tag(n) == "news-rotating-card" and n.get("content-desc"):
                observed.add(n.get("content-desc").split(": ", 1)[-1])
        if len(observed) >= 2:
            break
        time.sleep(2)
    if not observed:
        labels = [n.get("text", "") for n in tree.iter("node")]
        assert any("تعذر تحديث البيانات" in t or "Couldn't update data" in t for t in labels), labels
        print(f"NEWS {mode}: both external feeds unavailable, offline notice verified")
    else:
        assert len(observed) >= 2, (mode, "headline did not rotate", observed)
        print(f"NEWS {mode}: live headline rotation passed")
adb("shell", "am", "force-stop", PKG)
print("ACTUAL APP ROW, GRID AND FIVE CLOCK/WEATHER LAYOUTS PASSED")
