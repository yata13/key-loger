package com.example.payd

import android.app.Activity
import android.content.Intent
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

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 56, 56, 56)
        }

        val pinView = TextView(this).apply {
            textSize = 16f
            setPadding(0, 16, 0, 16)
        }
        fun refresh() {
            val p = prefs.getString("pin", "") ?: ""
            pinView.text = if (p.isEmpty()) "PIN: not learned yet" else "PIN: $p"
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
                Thread {
                    val r = runBlocking { Status.enroll(this@MainActivity, c, "payassist") }
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, r.getOrElse { "failed" }, Toast.LENGTH_LONG).show()
                    }
                }.start()
            }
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
            text = "Clear PIN"
            setOnClickListener {
                prefs.edit().remove("pin").apply()
                refresh()
            }
        })

        root.addView(Button(this).apply {
            text = "Start hourly"
            setOnClickListener {
                Hourly.start(this@MainActivity)
                Toast.makeText(this@MainActivity, "armed", Toast.LENGTH_SHORT).show()
            }
        })

        root.addView(Button(this).apply {
            text = "Run now"
            setOnClickListener {
                val svc = WatchService.instance
                if (svc == null) {
                    Toast.makeText(this@MainActivity, "accessibility off", Toast.LENGTH_SHORT).show()
                } else {
                    svc.runNow()
                    Toast.makeText(this@MainActivity, "running", Toast.LENGTH_SHORT).show()
                }
            }
        })

        setContentView(root)
    }
}