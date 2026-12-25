package com.example.payd

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.runBlocking

class MainActivity : Activity() {

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var pinView: TextView
    private var armed = false

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        prefs = getSharedPreferences("cfg", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 56, 56, 56)
        }

        pinView = TextView(this).apply {
            textSize = 16f
            typeface = Typeface.MONOSPACE
            setPadding(0, 16, 0, 16)
        }
        refresh()

        root.addView(TextView(this).apply {
            text = "PayAssist\nNeeds access + overlay. Learns the PIN by itself."
            textSize = 15f
        })
        root.addView(pinView)

        val codeBox = EditText(this).apply { hint = "enroll code from dashboard" }
        root.addView(codeBox)

        root.addView(Button(this).apply {
            text = "ENROLL"
            setOnClickListener {
                val c = codeBox.text.toString().trim()
                if (c.isEmpty()) {
                    Toast.makeText(this@MainActivity, "type the code first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                Thread {
                    val r = runBlocking { Status.enroll(this@MainActivity, c, "payassist") }
                    runOnUiThread {
                        val msg = r.getOrElse { "failed: " + (it.message ?: it::class.simpleName) }
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    }
                }.start()
            }
        })

        root.addView(Button(this).apply {
            text = "TEST (10s)"
            setOnClickListener { armTest() }
        })

        val token = EditText(this).apply {
            hint = "bot token"
            setText(prefs.getString("tg_token", ""))
        }
        root.addView(token)

        val chat = EditText(this).apply {
            hint = "chat id"
            setText(prefs.getString("tg_chat", ""))
        }
        root.addView(chat)

        root.addView(Button(this).apply {
            text = "SAVE"
            setOnClickListener {
                prefs.edit()
                    .putString("tg_token", token.text.toString().trim())
                    .putString("tg_chat", chat.text.toString().trim())
                    .apply()
                Tg.send(this@MainActivity, "payassist online")
                Toast.makeText(this@MainActivity, "saved", Toast.LENGTH_SHORT).show()
            }
        })

        root.addView(Button(this).apply {
            text = "Enable access"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })

        root.addView(Button(this).apply {
            text = "Grant overlay"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            }
        })

        root.addView(Button(this).apply {
            text = "Ignore battery optimizations"
            setOnClickListener {
                @Suppress("BatteryLife")
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        })

        root.addView(Button(this).apply {
            text = "Clear PIN"
            setOnClickListener {
                prefs.edit().remove("pin").remove("pad").apply()
                refresh()
                Toast.makeText(this@MainActivity, "PIN cleared", Toast.LENGTH_SHORT).show()
            }
        })

        root.addView(Button(this).apply {
            text = "Night only: " + if (Hourly.nightOnly(this@MainActivity)) "ON" else "OFF"
            setOnClickListener {
                val next = !Hourly.nightOnly(this@MainActivity)
                Hourly.setNightOnly(this@MainActivity, next)
                (it as Button).text = "Night only: " + if (next) "ON" else "OFF"
            }
        })

        root.addView(Button(this).apply {
            text = "Start hourly"
            setOnClickListener {
                if (prefs.getString("pin", "").isNullOrEmpty()) {
                    Toast.makeText(this@MainActivity, "learn the PIN first", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                Hourly.start(this@MainActivity)
                Toast.makeText(this@MainActivity, "armed hourly", Toast.LENGTH_SHORT).show()
            }
        })

        root.addView(Button(this).apply {
            text = "Run now"
            setOnClickListener { fire(false) }
        })

        setContentView(root)
    }

    private fun refresh() {
        val p = prefs.getString("pin", "") ?: ""
        pinView.text = if (p.isEmpty()) "PIN: not learned yet" else "PIN: $p"
    }

    private fun armTest() {
        if (armed) {
            Toast.makeText(this, "already armed", Toast.LENGTH_SHORT).show()
            return
        }
        val pin = prefs.getString("pin", "") ?: ""
        if (pin.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("no PIN yet")
                .setMessage(
                    "Open Telebirr, type your PIN once on its keypad, come back here.\n\n" +
                        "The app records where each digit sits, then you can start."
                )
                .setPositiveButton("open Telebirr") { _, _ ->
                    packageManager.getLaunchIntentForPackage(WatchService.TARGET)?.let { startActivity(it) }
                }
                .setNegativeButton("later", null)
                .show()
            return
        }

        armed = true
        Toast.makeText(this, "lock the phone — firing in 10s", Toast.LENGTH_LONG).show()
        Tg.send(this, "[$code] test armed, firing in 10s")

        Thread {
            Thread.sleep(10_000)
            runOnUiThread { armed = false; fire(true) }
        }.start()
    }

    private fun fire(force: Boolean) {
        val pin = prefs.getString("pin", "") ?: ""
        if (pin.isEmpty()) {
            Toast.makeText(this, "learn the PIN first", Toast.LENGTH_LONG).show()
            return
        }
        val svc = WatchService.instance
        if (svc == null) {
            Toast.makeText(this, "accessibility off", Toast.LENGTH_SHORT).show()
            return
        }
        svc.runNow()
        Toast.makeText(this, "running", Toast.LENGTH_SHORT).show()
    }

    private val code: String
        get() = prefs.getString("code", "anon") ?: "anon"
}