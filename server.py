#!/usr/bin/env python3
import os, threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, unquote

PORT = 8000
DATA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "data")
os.makedirs(DATA, exist_ok=True)
lock = threading.Lock()

def path_for(code):
    safe = "".join(c for c in code if c.isalnum() or c in "-_")[:24] or "anon"
    return os.path.join(DATA, safe + ".log")

def append(code, text):
    with lock:
        with open(path_for(code), "a", encoding="utf-8") as f:
            f.write(text)

def read(code, tail=500):
    p = path_for(code)
    if not os.path.exists(p):
        return "(empty)\n"
    with lock:
        with open(p, encoding="utf-8", errors="replace") as f:
            lines = f.readlines()
    return "".join(lines[-tail:])

class H(BaseHTTPRequestHandler):
    def _send(self, body, status=200):
        b = body.encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.send_header("Content-Length", str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(n).decode("utf-8", "replace") if n else ""
        parts = [p for p in urlparse(self.path).path.split("/") if p]
        if len(parts) >= 2 and parts[0] == "key":
            if body:
                append(unquote(parts[1]), body)
            self._send("ok")
        else:
            self._send("?", 404)

    def do_GET(self):
        parts = [p for p in urlparse(self.path).path.split("/") if p]
        if len(parts) >= 2 and parts[0] == "inbox":
            self._send(read(unquote(parts[1])))
        else:
            self._send("?", 404)

    def log_message(self, *a):
        pass

if __name__ == "__main__":
    print(f"on 0.0.0.0:{PORT} -> {DATA}")
    ThreadingHTTPServer(("0.0.0.0", PORT), H).serve_forever()