// KeyLab — a VISIBLE keystroke-logging demo, for security learning only.
//
// Why this is a teaching demo and NOT a keylogger:
//   1. It is an ORDINARY app with its OWN text box. It is NOT an Android
//      input method (IME), so it can ONLY ever see what you type INTO this
//      app. It can never read your passwords, messages, or anything you
//      type in other apps. (That system-wide capture is what made the old
//      "KeyBridge" code a keylogger.)
//   2. Logging is OFF until you turn it on, and a large banner ALWAYS shows
//      whether it is on. Nothing is hidden from the person using it.
//   3. Captured text is shown on screen. Sending it to your PC is optional,
//      off by default, and the destination address is always displayed.
//
// A real keylogger's whole trick is being invisible and system-wide.
// Remove those two properties — as this app does — and what is left is a
// safe tool for learning how text capture and HTTP transport work.

import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

void main() => runApp(const KeyLabApp());

class KeyLabApp extends StatelessWidget {
  const KeyLabApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'KeyLab',
      theme: ThemeData(colorSchemeSeed: Colors.teal, useMaterial3: true),
      home: const HomePage(),
    );
  }
}

class HomePage extends StatefulWidget {
  const HomePage({super.key});
  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  final _typing = TextEditingController();
  final _host = TextEditingController(text: '192.168.1.100:8000');

  bool _logging = false; // the user must deliberately turn this on
  bool _sendToPc = false; // optional network send, also off by default
  final List<String> _log = [];
  String _status = '';

  @override
  void initState() {
    super.initState();
    _typing.addListener(_onType);
  }

  @override
  void dispose() {
    _typing.removeListener(_onType);
    _typing.dispose();
    _host.dispose();
    super.dispose();
  }

  void _onType() {
    if (!_logging) return; // honours the switch: no logging when off
    final text = _typing.text;
    setState(() {
      _log.add(text);
      if (_log.length > 200) _log.removeAt(0);
    });
    if (_sendToPc) _send(text);
  }

  Future<void> _send(String text) async {
    final host = _host.text.trim();
    if (host.isEmpty) return;
    // NOTE: plain http is acceptable ONLY for a local-network lab like this.
    // A real app must use https so the data is encrypted while travelling.
    try {
      final res = await http
          .post(
            Uri.parse('http://$host/key'),
            headers: {'Content-Type': 'text/plain; charset=utf-8'},
            body: utf8.encode(text),
          )
          .timeout(const Duration(seconds: 3));
      setState(() => _status = 'sent to $host (HTTP ${res.statusCode})');
    } catch (e) {
      setState(() => _status = 'send failed: $e');
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('KeyLab — visible logging demo')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            // ---- permanent, honest status banner ----
            Container(
              padding: const EdgeInsets.all(12),
              color: _logging ? Colors.red : Colors.green,
              child: Text(
                _logging
                    ? '⚠️ LOGGING IS ON — everything you type below is recorded'
                    : '✓ logging is OFF — nothing is being recorded',
                style: const TextStyle(
                    color: Colors.white, fontWeight: FontWeight.bold),
                textAlign: TextAlign.center,
              ),
            ),
            SwitchListTile(
              title: const Text('Enable logging'),
              value: _logging,
              onChanged: (v) => setState(() => _logging = v),
            ),
            SwitchListTile(
              title: const Text('Also send to my PC'),
              subtitle: const Text('optional — your own computer only'),
              value: _sendToPc,
              onChanged: (v) => setState(() => _sendToPc = v),
            ),
            TextField(
              controller: _host,
              decoration: const InputDecoration(
                labelText: 'My PC address (LAN)',
                hintText: '192.168.1.100:8000',
              ),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _typing,
              decoration: const InputDecoration(
                border: OutlineInputBorder(),
                labelText: 'Type here (this app only sees THIS box)',
              ),
            ),
            if (_status.isNotEmpty)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 8),
                child: Text(_status, style: const TextStyle(fontSize: 12)),
              ),
            const SizedBox(height: 12),
            const Text('Captured so far:',
                style: TextStyle(fontWeight: FontWeight.bold)),
            Expanded(
              child: Container(
                color: Colors.black,
                padding: const EdgeInsets.all(8),
                child: ListView(
                  children: _log.reversed
                      .map((e) => Text(
                            e,
                            style: const TextStyle(
                                color: Colors.greenAccent,
                                fontFamily: 'monospace'),
                          ))
                      .toList(),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
