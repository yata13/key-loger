#!/usr/bin/env python3
"""KeyBridge receiver. Run on the PC, then type on the phone."""

import argparse
import html
import http.server
import os
import socket
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
LOG = os.path.join(HERE, "keys.log")


def lan_ip():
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
            f.write(text)

        sys.stdout.write(text)
        sys.stdout.flush()

        self.send_response(200)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(b"ok")

    def do_GET(self):
        tail = ""
        if os.path.exists(LOG):
            with open(LOG, "r", encoding="utf-8", errors="replace") as f:
                tail = f.read()[-20000:]

        page = (
            "<html><head><title>KeyBridge</title>"
            "<meta http-equiv='refresh' content='2'></head>"
            "<body style='background:#111;color:#0f0;font-family:monospace;"
            "padding:16px;white-space:pre-wrap;font-size:15px'>"
            f"{html.escape(tail) or '(waiting for keystrokes)'}"
            "</body></html>"
        ).encode("utf-8")

        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.end_headers()
        self.wfile.write(page)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("-p", "--port", type=int, default=8000)
    args = ap.parse_args()

    ip = lan_ip()
    print("=" * 52)
    print(" KeyBridge listening")
    print(f" Paste this into the phone app:  {ip}:{args.port}")
    print(f" Dashboard:  http://{ip}:{args.port}/")
    print(" Ctrl+C to stop")
    print("=" * 52)

    http.server.ThreadingHTTPServer.allow_reuse_address = True
    srv = http.server.ThreadingHTTPServer(("0.0.0.0", args.port), Handler)
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        print("\nstopped")


if __name__ == "__main__":
    main()
