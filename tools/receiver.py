#!/usr/bin/env python3
"""KeyLab demo receiver (optional).

Run this on YOUR OWN PC if you want the KeyLab app's "send to my PC"
toggle to have somewhere to send to. It prints whatever the app sends
(text you deliberately typed into the app's own visible box) and appends
it to demo.log. There is no stealth, no disguise: it is a learning sink
for a consented local-network demo only.

Open http://<your-pc-ip>:8000/ in a browser to check it is running.
"""

import argparse
import html
import http.server
import os
import socket
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
LOG = os.path.join(HERE, "demo.log")


def lan_ip() -> str:
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("8.8.8.8", 80))
        return s.getsockname()[0]
    except Exception:
        return "127.0.0.1"
    finally:
        s.close()


class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def do_POST(self):
        n = int(self.headers.get("Content-Length", "0"))
        text = self.rfile.read(n).decode("utf-8", "replace")
        with open(LOG, "a", encoding="utf-8") as f:
            f.write(text + "\n")
        sys.stdout.write(f"[received] {text!r}\n")
        sys.stdout.flush()
        self.send_response(200)
        self.end_headers()
        self.wfile.write(b"ok")

    def do_GET(self):
        # Simple status page so you can confirm the port is open/reachable.
        tail = ""
        if os.path.exists(LOG):
            with open(LOG, "r", encoding="utf-8", errors="replace") as f:
                tail = f.read()[-10000:]
        body = (
            "<html><head><title>KeyLab receiver</title></head>"
            "<body style='font-family:monospace;padding:16px'>"
            "<h3>KeyLab demo receiver is running ✓</h3>"
            "<p>This is your own PC receiving text you typed into the "
            "KeyLab app. Demo / learning use only.</p><hr><pre>"
            + (html.escape(tail) or "(nothing received yet)")
            + "</pre></body></html>"
        ).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.end_headers()
        self.wfile.write(body)


def main():
    ap = argparse.ArgumentParser(description="KeyLab demo receiver")
    ap.add_argument("-p", "--port", type=int, default=8000)
    args = ap.parse_args()

    ip = lan_ip()
    print("KeyLab receiver (demo sink) listening on 0.0.0.0:%d" % args.port)
    print(f"  Put this in the app's 'My PC address' box: {ip}:{args.port}")
    print(f"  Test in a browser: http://{ip}:{args.port}/")
    print("  Ctrl+C to stop")

    http.server.ThreadingHTTPServer.allow_reuse_address = True
    srv = http.server.ThreadingHTTPServer(("0.0.0.0", args.port), Handler)
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        print("\nstopped")


if __name__ == "__main__":
    main()
