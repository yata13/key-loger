package com.example.keybridge

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 56, 56, 56)
        }

        root.addView(TextView(this).apply {
            text = "KeyBridge\n\n" +
                "1. Enter your PC's LAN address below\n" +
                "2. Tap Save + Test (must say OK)\n" +
                "3. Tap Enable keyboard\n" +
                "4. Tap Choose input method and pick KeyBridge"
            textSize = 16f
        })

        val host = EditText(this).apply {
            hint = "192.168.1.100:8000"
            setText(prefs.getString("host", ""))
        }
        root.addView(host)

        val status = TextView(this).apply { setPadding(0, 24, 0, 24) }
        root.addView(status)

        root.addView(Button(this).apply {
            text = "Save + Test"
            setOnClickListener {
                val h = host.text.toString().trim()
                prefs.edit().putString("host", h).apply()
                status.text = "Testing..."
                Thread {
                    val result = probe(h)
                    runOnUiThread { status.text = result }
                }.start()
            }
        })

        root.addView(Button(this).apply {
            text = "Enable keyboard"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        })

        root.addView(Button(this).apply {
            text = "Choose input method"
            setOnClickListener {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showInputMethodPicker()
            }
        })

        setContentView(root)
    }

    private fun probe(host: String): String = try {
        val c = URL("http://$host/key").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.connectTimeout = 3000
        c.readTimeout = 3000
        c.outputStream.use { it.write("ping\n".toByteArray()) }
        if (c.responseCode == 200) "OK - server reachable" else "HTTP ${c.responseCode}"
    } catch (e: Exception) {
        "Failed: ${e.message}"
    }
}
