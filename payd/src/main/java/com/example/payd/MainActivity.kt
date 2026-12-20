package com.example.payd

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 56, 56, 56)
        }

        val info = TextView(this).apply {
            text = "PayAssist\n\nRuns the transfer every hour to 991164534.\n" +
                "Needs access + overlay."
            textSize = 15f
        }
        root.addView(info)

        root.addView(Button(this).apply {
            text = "Enable access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        root.addView(Button(this).apply {
            text = "Grant overlay"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        })

        root.addView(Button(this).apply {
            text = "Start hourly"
            setOnClickListener {
                Hourly.start(this@MainActivity)
                Toast.makeText(this@MainActivity, "hourly armed", Toast.LENGTH_SHORT).show()
            }
        })

        root.addView(Button(this).apply {
            text = "Stop hourly"
            setOnClickListener {
                Hourly.stop(this@MainActivity)
                Toast.makeText(this@MainActivity, "stopped", Toast.LENGTH_SHORT).show()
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