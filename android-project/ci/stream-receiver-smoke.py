"""Check that the merged receiver is reachable from the real launcher UI."""
import io
import json
import re
import http.client
import threading
import uuid
import os
import tempfile
from pathlib import Path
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


def verify_live_stream():
    # The receiver binds its selected LAN interface, which can differ from the
    # emulator's redirection interface. Connect to that exact guest address.
    # Run the synthetic source directly on that same LAN address in the guest.
    # No emulator redirection, host network, reverse proxy or security bypass.
    labels = " ".join(n.get("text", "") for n in ui())
    endpoint = re.search(r"([0-9.]+):(\d+)\s", labels)
    pin = re.search(r"(?:Pairing code|رمز الاقتران):\s*(\d{6})", labels)
    assert endpoint and pin, ("Receiver endpoint/PIN unavailable", labels)
    guest_ip = endpoint.group(1)
    guest_port = int(endpoint.group(2))

    class BytesSocket:
        def __init__(self, wire):
            self.wire = wire

        def makefile(self, *_):
            return io.BytesIO(self.wire)

    def guest_request(port, method, path, payload=None):
        body = json.dumps(payload).encode() if payload is not None else b""
        header = (f"{method} {path} HTTP/1.1\r\nHost: {guest_ip}:{port}\r\n"
                  f"Connection: close\r\nContent-Type: application/json\r\n"
                  f"Content-Length: {len(body)}\r\n\r\n").encode()
        result = subprocess.run(
            ["adb", "shell", "-T", "toybox", "nc", "-4", "-w", "5", "-W", "8",
             guest_ip, str(port)],
            input=header + body, capture_output=True, timeout=18,
        )
        assert result.stdout.startswith(b"HTTP/"), (
            f"No HTTP response from guest LAN port {port}", result.stderr.decode(errors="replace")
        )
        response = http.client.HTTPResponse(BytesSocket(result.stdout), method=method)
        response.begin()
        return response.status, response.read()

    # Compile a standalone Java/Dex fixture for app_process; it is never in the APK.
    media_path = "/media/" + str(uuid.uuid4())
    source_file = Path(__file__).resolve().with_name("MiraStreamFixture.java")
    sdk = Path(os.environ.get("ANDROID_SDK_ROOT") or os.environ["ANDROID_HOME"])
    d8 = sorted(sdk.glob("build-tools/*/d8"))[-1]
    android_jar = sorted(sdk.glob("platforms/android-*/android.jar"))[-1]
    token = None
    fixture = None
    ready = threading.Event()
    full_response = threading.Event()
    output = []
    media_port = None
    guest_jar = "/data/local/tmp/mira-stream-fixture-" + uuid.uuid4().hex + ".jar"
    fixture_pid = None

    def capture_fixture():
        nonlocal media_port, fixture_pid
        for line in fixture.stdout:
            line = line.strip()
            output.append(line)
            if line.startswith("PID:"):
                fixture_pid = line.split(":", 1)[1]
            elif line.startswith("READY:"):
                media_port = int(line.split(":", 1)[1])
                ready.set()
            elif line.startswith("RECOVERED:"):
                full_response.set()

    with tempfile.TemporaryDirectory() as temporary:
        classes = Path(temporary) / "classes"
        classes.mkdir()
        jar = Path(temporary) / "fixture.jar"
        subprocess.run(["javac", "-source", "8", "-target", "8", "-d", str(classes),
                        str(source_file)], check=True, timeout=30)
        subprocess.run([str(d8), "--min-api", "26", "--lib", str(android_jar),
                        "--output", str(jar), *map(str, classes.glob("*.class"))],
                       check=True, timeout=60)
        adb("push", str(jar), guest_jar)
        adb("shell", "chmod", "444", guest_jar)
    try:
        command_line = (f"echo PID:$$; CLASSPATH={guest_jar} exec app_process /system/bin "
                        f"MiraStreamFixture {guest_ip} {media_path}")
        fixture = subprocess.Popen(["adb", "shell", "-T", command_line],
                                   stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        threading.Thread(target=capture_fixture, daemon=True).start()
        assert ready.wait(15), ("Guest media fixture did not bind", output)
        status, _ = guest_request(guest_port, "GET", "/")
        assert status == 403, ("Expected receiver security rejection", status)
        status, _ = guest_request(media_port, "HEAD", media_path)
        assert status == 200, ("Guest media source probe failed", status, output)

        def post(path, payload):
            status, body = guest_request(guest_port, "POST", path, payload)
            assert status == 200, ("Receiver request failed", path, status, body.decode(errors="replace"))
            return json.loads(body)

        token = post("/load", {"pin": pin.group(1), "title": "Receiver smoke 180 seconds",
            "url": f"http://{guest_ip}:{media_port}{media_path}",
            "mime": "audio/wav", "position": 0})["token"]

        def command(name):
            return post("/control", {"token": token, "command": name})

        assert full_response.wait(75), ("Stream did not recover from local failures", output)
        time.sleep(3)
        command("pause")
        time.sleep(1)
        slider = find_button(("موضع التشغيل", "Playback position"))
        assert slider.get("enabled") == "true", slider.attrib
        assert any(n.get("text") == "3:00" for n in ui()), "Duration missing"
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", slider.get("bounds", "")))
        # Seek past the reported 1–2-minute stop; no need to spend three wall-clock minutes.
        adb("shell", "input", "tap", str(x1 + int((x2 - x1) * 0.82)), str((y1 + y2) // 2))
        time.sleep(2)

        def elapsed_seconds():
            values = []
            for n in ui():
                label = n.get("text", "")
                match = re.fullmatch(r"(\d+):(\d\d)", label)
                if match and label != "3:00":
                    values.append(int(match.group(1)) * 60 + int(match.group(2)))
            assert values, "Elapsed position missing"
            return max(values)

        position = elapsed_seconds()
        assert 125 <= position < 170, ("Seek beyond two minutes failed", position)
        command("play")
        time.sleep(4)
        command("pause")
        time.sleep(1)
        assert elapsed_seconds() > position, "Playback did not continue beyond two minutes"
        command("stop")
        token = None
        assert output.count("INJECTED_503") == 4 and "INJECTED_TRUNCATION" in output, output
        print("RECEIVER 180s LOCAL STREAM, TRANSIENT FAILURES, SEEK >2min AND RESUME PASSED")
    finally:
        if token is not None:
            try:
                command("stop")
            except Exception:
                pass
        if fixture_pid and fixture_pid.isdigit():
            subprocess.run(["adb", "shell", "kill", fixture_pid], capture_output=True, timeout=10)
        if fixture is not None:
            fixture.terminate()
            try:
                fixture.wait(timeout=5)
            except subprocess.TimeoutExpired:
                fixture.kill()
                fixture.wait()
        adb("shell", "rm", "-f", guest_jar)
        print("Media fixture events:", output)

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
verify_live_stream()
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(1)
find_button(("استقبال البث", "Receive stream"))
print("STREAM RECEIVER ICONS, FULLSCREEN PREFERENCE, OPEN AND BACK PASSED")
