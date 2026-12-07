# KeyBridge

Android keyboard that streams keystrokes to a PC listener on your LAN. No root.

## PC

python server.py

Prints the address to paste into the app. Open the firewall port once:

- Windows: netsh advfirewall firewall add rule name="KeyBridge" dir=in action=allow protocol=TCP localport=8000
- Linux: sudo ufw allow 8000/tcp
- macOS: allow incoming connections for Python in Firewall settings

Live view: http://<pc-ip>:8000/

## Phone

1. Open the project in Android Studio and let Gradle sync.
2. Run on the device.
3. Paste the address from the server, tap Save + Test until it says OK.
4. Enable keyboard -> turn on KeyBridge.
5. Choose input method -> KeyBridge.
6. Type anywhere.

## Build an APK without a local build

Push the repo to GitHub. The build workflow produces a downloadable app-debug artifact.

## Limits

- LAN only. Use Tailscale for remote.
- Cleartext HTTP.
- In-app numeric pads and some custom keyboards bypass IMEs.
- OEM battery savers can recycle the service; exempt the app.
