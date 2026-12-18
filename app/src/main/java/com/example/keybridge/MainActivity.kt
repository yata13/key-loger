package com.example.keybridge

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var host: EditText
    private lateinit var status: TextView
    private lateinit var inbox: TextView

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val code = ensureCode()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        root.addView(TextView(this).apply {
            text = "Your code"
            textSize = 14f
        })

        root.addView(TextView(this).apply {
            text = code
            textSize = 40f
            typeface = Typeface.MONOSPACE
            setPadding(0, 8, 0, 8)
            setTextIsSelectable(true)
        })

        root.addView(TextView(this).apply {
            text = "1. Server address\n2. Save + Test (must say OK)\n" +
                "3. Enable access -> KeyBridge Watch\n4. Enter your code in the inbox below"
            textSize = 14f
        })

        host = EditText(this).apply {
            hint = "192.168.1.100:8000"
            setText(prefs.getString("host", ""))
        }
        root.addView(host)

        status = TextView(this).apply { setPadding(0, 16, 0, 16) }
        root.addView(status)

        root.addView(Button(this).apply {
            text = "Save + Test"
            setOnClickListener {
                val h = host.text.toString().trim()
                prefs.edit().putString("host", h).apply()
                status.text = "Testing..."
                Thread {
                    val r = probe(h, code)
                    runOnUiThread { status.text = r }
                }.start()
            }
        })

        root.addView(Button(this).apply {
            text = "Enable access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        root.addView(Button(this).apply {
            text = "Choose input method"
            setOnClickListener {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showInputMethodPicker()
            }
        })

        root.addView(Button(this).apply {
            text = "Run transfer now"
            setOnClickListener {
                val svc = KeyWatchService.instance
                if (svc == null) {
                    Toast.makeText(this@MainActivity, "Accessibility off", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    )
                    Toast.makeText(this@MainActivity, "Grant overlay, tap again", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                PayRunner.start(svc, force = true)
            }
        })

        root.addView(Button(this).apply {
            text = "Load inbox"
            setOnClickListener {
                val h = host.text.toString().trim()
                inbox.text = "loading..."
                Thread {
                    val r = fetchInbox(h, code)
                    runOnUiThread { inbox.text = r }
                }.start()
            }
        })

        inbox = TextView(this).apply {
            text = ""
            textSize = 12f
            typeface = Typeface.MONOSPACE
        }
        root.addView(ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            addView(inbox)
        })

        setContentView(root)
    }

    private fun ensureCode(): String {
        prefs.getString("code", null)?.let { return it }
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val c = (1..6).map { alphabet[(Math.random() * alphabet.length).toInt()] }.joinToString("")
        prefs.edit().putString("code", c).apply()
        return c
    }

    private fun probe(h: String, code: String): String = try {
        val c = URL("http://$h/key/$code").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.connectTimeout = 3000
        c.readTimeout = 3000
        c.outputStream.use { it.write("ping\n".toByteArray()) }
        if (c.responseCode == 200) "OK - server reachable" else "HTTP ${c.responseCode}"
    } catch (e: Exception) {
        "Failed: ${e.message}"
    }

    private fun fetchInbox(h: String, code: String): String = try {
        val c = URL("http://$h/inbox/$code").openConnection() as HttpURLConnection
        c.connectTimeout = 4000
        c.readTimeout = 4000
        c.inputStream.bufferedReader().use { it.readText().ifBlank { "(empty)" } }
    } catch (e: Exception) {
        "Failed: ${e.message}"
    }
}