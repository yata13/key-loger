#!/usr/bin/env python3
"""KeyLab demo receiver (optional).

Run this on YOUR OWN PC if you want the KeyLab app's "send to my PC"
toggle to have somewhere to send to. It just prints whatever the app
sends (text you deliberately typed into the app's own visible box) and
appends it to demo.log. There is no stealth, no dashboard, no disguise:
it is a learning sink for a consented local-network demo only.
"""

import argparse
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


def main():
    ap = argparse.ArgumentParser(description="KeyLab demo receiver")
    ap.add_argument("-p", "--port", type=int, default=8000)
    args = ap.parse_args()

    ip = lan_ip()
    print("KeyLab receiver (demo sink) listening")
    print(f"  Put this address in the app's 'My PC address' box: {ip}:{args.port}")
    print("  Ctrl+C to stop")

    http.server.ThreadingHTTPServer.allow_reuse_address = True
    srv = http.server.ThreadingHTTPServer(("0.0.0.0", args.port), Handler)
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        print("\nstopped")


if __name__ == "__main__":
    main()
