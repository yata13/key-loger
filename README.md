# KeyLab — a safe, visible keystroke-logging demo

A small Flutter app for **learning** how keystroke capture and HTTP transport
work, built so it **cannot** be used as spyware.

## Why this is a demo and not a keylogger

| | Old "KeyBridge" (a keylogger) | KeyLab (this demo) |
|---|---|---|
| What it captures | **Every** app on the phone (passwords, chats, 2FA) | **Only** its own text box |
| Is it a system keyboard (IME)? | Yes — hooks all input | No — just a normal app |
| Visible to the user? | No, disguised as "KeyBridge" | Yes — big banner, honest name |
| Logging on by default? | Yes, silently | No — you must turn it on |
| Where does data go? | Hidden remote server | Your own PC, address shown |

The two things that make a keylogger dangerous are **stealth** and
**system-wide capture**. KeyLab removes both on purpose. The educational
value — understanding how capture + network send work, and how defenders
detect them — is fully preserved.

## Run it

You need the Flutter SDK (https://docs.flutter.dev/get-started/install).

```bash
# from the repo root, generate the Android/iOS scaffolding once:
flutter create .

# then run on a connected phone or emulator:
flutter pub get
flutter run
```

`lib/main.dart` is the whole app. `flutter create .` only adds the platform
folders around it; it will not overwrite `lib/main.dart` or `pubspec.yaml`.

## Optional: receive on your PC

If you turn on "Also send to my PC", run the demo sink on your computer and
paste the address it prints into the app:

```bash
python3 tools/receiver.py
```

It only prints what you deliberately typed into the app. Over a LAN this uses
plain HTTP; a real app would use HTTPS.

## For your notes

Good follow-up questions to explore: How would a mobile EDR flag a *real*
keylogging IME? What does the `POST /key` traffic look like on the wire? Why
does Android warn you when you enable a third-party keyboard?
