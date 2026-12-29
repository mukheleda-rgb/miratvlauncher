"""Check that the merged receiver is reachable from the real launcher UI."""
import io
import json
import re
import http.client
import threading
import uuid
import wave
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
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
    # A guest LAN-bound source relay carries requests to the host test server. Both
    # control peer and media source therefore retain the receiver's LAN-IP check.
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

    # Three minutes of generated silent PCM, no downloaded content, codecs or ffmpeg.
    sample = io.BytesIO()
    with wave.open(sample, "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(8000)
        wav.writeframes(b"\0" * (8000 * 2 * 180))
    data = sample.getvalue()
    media_path = "/media/" + str(uuid.uuid4())
    state = {"failures": 4, "interrupted": False, "requests": 0}
    lock = threading.Lock()
    full_response = threading.Event()

    class Source(BaseHTTPRequestHandler):
        def log_message(self, *_):
            pass

        def do_HEAD(self):
            self.send_media(False)

        def do_GET(self):
            self.send_media(True)

        def send_media(self, body):
            if self.path != media_path:
                self.send_error(404)
                return
            with lock:
                state["requests"] += 1
                if body and state["failures"]:
                    state["failures"] -= 1
                    self.send_error(503)
                    return
                interrupt = body and not state["interrupted"]
                if interrupt:
                    state["interrupted"] = True
            start, end = 0, len(data) - 1
            range_header = self.headers.get("Range")
            if range_header:
                match = re.fullmatch(r"bytes=(\d+)-(\d*)", range_header)
                if not match:
                    self.send_error(416)
                    return
                start = int(match.group(1))
                end = min(end, int(match.group(2))) if match.group(2) else end
                if start > end:
                    self.send_error(416)
                    return
            self.send_response(206 if range_header else 200)
            self.send_header("Content-Type", "audio/wav")
            self.send_header("Content-Length", str(end - start + 1))
            self.send_header("Accept-Ranges", "bytes")
            if range_header:
                self.send_header("Content-Range", f"bytes {start}-{end}/{len(data)}")
            self.end_headers()
            if body:
                try:
                    last = min(end + 1, start + 16384) if interrupt else end + 1
                    if not interrupt:
                        # Don't wait for the complete 180-second file to fit ExoPlayer's buffer.
                        first = min(last, start + 16384)
                        self.wfile.write(data[start:first])
                        self.wfile.flush()
                        full_response.set()
                        self.wfile.write(data[first:last])
                    else:
                        self.wfile.write(data[start:last])
                        self.wfile.flush()
                        self.connection.shutdown(socket.SHUT_WR)
                        self.close_connection = True
                except OSError:
                    pass

    source = ThreadingHTTPServer(("127.0.0.1", 0), Source)
    threading.Thread(target=source.serve_forever, daemon=True).start()
    token = None
    reverse_port = 40000 + uuid.uuid4().int % 10000
    media_port = 50000 + uuid.uuid4().int % 10000
    relay = None
    relay_pid = None
    reverse_active = False
    try:
        adb("reverse", f"tcp:{reverse_port}", f"tcp:{source.server_port}")
        reverse_active = True
        # toybox netcat -L executes one child per connection. Bind to the selected
        # LAN IP rather than exposing the source relay on every guest interface.
        command_line = (f"echo $$; exec toybox nc -4 -s {guest_ip} -p {media_port} -L "
                        f"toybox nc -4 127.0.0.1 {reverse_port}")
        relay = subprocess.Popen(["adb", "shell", "-T", command_line],
                                 stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
        relay_pid = relay.stdout.readline().strip()
        assert relay_pid.isdigit(), "Cannot start guest media relay"
        time.sleep(1)
        assert relay.poll() is None, "Guest media relay stopped"
        status, _ = guest_request(guest_port, "GET", "/")
        assert status == 403, ("Expected receiver security rejection", status)
        status, _ = guest_request(media_port, "HEAD", media_path)
        assert status == 200, ("Guest media source probe failed", status)

        def post(path, payload):
            status, body = guest_request(guest_port, "POST", path, payload)
            assert status == 200, ("Receiver request failed", path, status, body.decode(errors="replace"))
            return json.loads(body)

        token = post("/load", {"pin": pin.group(1), "title": "Receiver smoke 180 seconds",
            "url": f"http://{guest_ip}:{media_port}{media_path}",
            "mime": "audio/wav", "position": 0})["token"]

        def command(name):
            return post("/control", {"token": token, "command": name})

        assert full_response.wait(75), ("Stream did not recover from local failures", state)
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
        assert state["failures"] == 0 and state["interrupted"], state
        print("RECEIVER 180s LOCAL STREAM, TRANSIENT FAILURES, SEEK >2min AND RESUME PASSED")
    finally:
        if token is not None:
            try:
                command("stop")
            except Exception:
                pass
        if relay_pid and relay_pid.isdigit():
            subprocess.run(["adb", "shell", "kill", relay_pid], capture_output=True, timeout=10)
        if relay is not None:
            relay.terminate()
            try:
                relay.communicate(timeout=5)
            except subprocess.TimeoutExpired:
                relay.kill()
                relay.communicate()
        if reverse_active:
            adb("reverse", "--remove", f"tcp:{reverse_port}")
        source.shutdown()
        source.server_close()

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
