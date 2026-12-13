#!/usr/bin/env python3
"""Acts as a DLNA sender: finds the renderer, plays a local video on it and checks every control.

usage: dlna_test.py <tv-ip> <video.mp4>     (use a video of at least 20 seconds)

Serves the video from this computer, so the TV must be able to reach it on port 8765.
"""
import html, http.server, os, re, socket, sys, threading, time, urllib.error, urllib.request
import xml.dom.minidom as minidom

if len(sys.argv) != 3:
    sys.exit(__doc__)
TV, VIDEO = sys.argv[1], sys.argv[2]
DATA = open(VIDEO, "rb").read()
with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
    s.connect((TV, 9))
    ME = s.getsockname()[0]
fails = 0
events = []


def check(name, good, info=""):
    global fails
    fails += not good
    print("ok  " if good else "FAIL", name, info)


class Media(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    def do_GET(self):
        if not self.path.startswith("/video"):
            return self.send_error(404)
        m = re.match(r"bytes=(\d+)-(\d*)", self.headers.get("Range", ""))
        a = int(m[1]) if m else 0
        b = int(m[2]) if m and m[2] else len(DATA) - 1
        self.send_response(206 if m else 200)
        self.send_header("Content-Type", "video/mp4")
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", str(b - a + 1))
        if m:
            self.send_header("Content-Range", f"bytes {a}-{b}/{len(DATA)}")
        self.end_headers()
        try:
            self.wfile.write(DATA[a:b + 1])
        except OSError:
            self.close_connection = True

    def do_NOTIFY(self):
        events.append(self.rfile.read(int(self.headers["Content-Length"])).decode())
        self.send_response(200)
        self.send_header("Content-Length", "0")
        self.end_headers()


http.server.ThreadingHTTPServer.handle_error = lambda *a: None
server = http.server.ThreadingHTTPServer((ME, 8765), Media)
threading.Thread(target=server.serve_forever, daemon=True).start()


def search():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    s.setsockopt(socket.IPPROTO_IP, socket.IP_MULTICAST_IF, socket.inet_aton(ME))
    s.settimeout(0.5)
    msg = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 1\r\n"
           "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n")
    found, end = set(), time.time() + 5
    for _ in range(3):
        s.sendto(msg.encode(), ("239.255.255.250", 1900))
        time.sleep(0.2)
    while time.time() < end:
        try:
            d, a = s.recvfrom(4096)
        except socket.timeout:
            continue
        m = re.search(r"(?i)location:\s*(\S+/device\.xml)", d.decode(errors="replace"))
        if a[0] == TV and m:
            found.add(m[1])
    return found


found = search()
check("discovered", len(found) == 1, found or "is DLNA turned on?")
if not found:
    sys.exit(1)
base = found.pop().rsplit("/", 1)[0]
SERVICES = {"avt": "AVTransport", "rc": "RenderingControl", "cm": "ConnectionManager"}


def get(path):
    return urllib.request.urlopen(base + path, timeout=5).read().decode()


def call(service, action, **args):
    t = f"urn:schemas-upnp-org:service:{SERVICES[service]}:1"
    body = ('<?xml version="1.0"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body>'
            f'<u:{action} xmlns:u="{t}"><InstanceID>0</InstanceID>'
            + "".join(f"<{k}>{html.escape(str(v))}</{k}>" for k, v in args.items())
            + f"</u:{action}></s:Body></s:Envelope>")
    req = urllib.request.Request(f"{base}/{service}/control", body.encode(),
                                 {"SOAPACTION": f'"{t}#{action}"', "Content-Type": 'text/xml; charset="utf-8"'})
    try:
        r = urllib.request.urlopen(req, timeout=6).read().decode()
    except urllib.error.HTTPError as e:
        return {"error": re.search(r"<errorCode>(\d+)", e.read().decode())[1]}
    minidom.parseString(r)
    return {k: html.unescape(v) for k, v in re.findall(r"<(\w+)>([^<]*)</\1>", r)}


def subscribe(callback):
    req = urllib.request.Request(base + "/avt/event", method="SUBSCRIBE",
                                 headers={"CALLBACK": f"<{callback}>", "NT": "upnp:event", "TIMEOUT": "Second-300"})
    try:
        return urllib.request.urlopen(req, timeout=5).headers["SID"]
    except urllib.error.HTTPError as e:
        return e.code


def state():
    return call("avt", "GetTransportInfo")["CurrentTransportState"]


def position():
    return sum(int(x) * m for x, m in zip(call("avt", "GetPositionInfo")["RelTime"].split(":"), (3600, 60, 1)))


def wait(want, seconds=15):
    end = time.time() + seconds
    while time.time() < end:
        if state() == want:
            return True
        time.sleep(0.3)
    return False


def load(path):
    call("avt", "SetAVTransportURI", CurrentURI=f"http://{ME}:8765/{path}", CurrentURIMetaData=(
        '<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/">'
        "<item><dc:title>Test &amp;amp; video</dc:title></item></DIDL-Lite>"))
    call("avt", "Play", Speed=1)


minidom.parseString(get("/device.xml"))
for p in SERVICES:
    minidom.parseString(get(f"/{p}/scpd.xml"))
check("descriptions are valid xml", True)
check("event subscription", str(subscribe(f"http://{ME}:8765/ev")).startswith("uuid:"))
check("refuses to send events to a third party", subscribe("http://192.0.2.1/x") == 412)
for uri in ("file:///etc/hosts", "content://media/external"):
    check(f"refuses {uri.split(':')[0]} urls", call("avt", "SetAVTransportURI", CurrentURI=uri).get("error") == "716")
load("video.mp4")
check("plays", wait("PLAYING", 25))
time.sleep(2)
load("video-no-extension")
check("replaces a running video", wait("PLAYING"))
time.sleep(2)
call("avt", "Pause")
check("pauses", wait("PAUSED_PLAYBACK", 4))
at = position()
time.sleep(2)
check("stays paused", position() == at)
call("avt", "Seek", Unit="REL_TIME", Target="00:00:12")
time.sleep(1.5)
check("seeks", position() == 12, position())
call("avt", "Play", Speed=1)
check("resumes", wait("PLAYING", 4))
before = int(call("rc", "GetVolume", Channel="Master")["CurrentVolume"])
target = 40 if before != 40 else 50
call("rc", "SetVolume", Channel="Master", DesiredVolume=target)
time.sleep(0.5)
now = int(call("rc", "GetVolume", Channel="Master")["CurrentVolume"])
call("rc", "SetVolume", Channel="Master", DesiredVolume=before)
check("sets the volume", abs(now - target) <= 7, (before, now))
call("avt", "Stop")
call("avt", "Play", Speed=1)
check("plays again right after a stop", wait("PLAYING"))
call("avt", "Stop")
check("stops", wait("STOPPED", 4))
load("missing.mp4")
check("ends on a broken url", wait("STOPPED", 15))
check("sent state events", any("PLAYING" in e for e in events) and any("STOPPED" in e for e in events), len(events))
print("failures:", fails)
sys.exit(bool(fails))
