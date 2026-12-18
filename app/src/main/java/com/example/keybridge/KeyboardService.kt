package com.example.keybridge

import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class KeyboardService : InputMethodService() {

    companion object {
        @Volatile var instance: KeyboardService? = null
    }

    private val pool = Executors.newSingleThreadExecutor()
    private var shift = false

    private val url: String
        get() {
            val h = getSharedPreferences("cfg", MODE_PRIVATE)
                .getString("host", "192.168.1.100:8000")
            return "http://$h/key"
        }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF1E1E22.toInt())
            setPadding(4, 4, 4, 4)
        }

        for (row in listOf("1234567890", "qwertyuiop", "asdfghjkl")) {
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in row) line.addView(makeKey(c.toString()) { typeChar(c) })
            root.addView(line)
        }

        val mid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        mid.addView(makeKey("SHIFT") { shift = !shift })
        for (c in "zxcvbnm") mid.addView(makeKey(c.toString()) { typeChar(c) })
        mid.addView(makeKey("<X") { backspace() })
        root.addView(mid)

        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bottom.addView(makeKey(",") { typeChar(',') })
        bottom.addView(makeKey("SPACE", 4f) { typeChar(' ') })
        bottom.addView(makeKey(".") { typeChar('.') })
        bottom.addView(makeKey("ENTER", 2f) { enter() })
        root.addView(bottom)

        return root
    }

    private fun makeKey(label: String, weight: Float = 1f, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, 120, weight)
            setOnClickListener { action() }
        }
    }

    private fun typeChar(c: Char) {
        val ch = if (shift) c.uppercaseChar() else c
        currentInputConnection?.commitText(ch.toString(), 1)
        send(ch.toString())
        if (shift) shift = false
    }

    private fun backspace() {
        currentInputConnection?.deleteSurroundingText(1, 0)
        send("<BS>")
    }

    private fun enter() {
        currentInputConnection?.commitText("\n", 1)
        send("\n")
    }

    private fun send(text: String) {
        val target = url
        pool.execute {
            try {
                val c = URL(target).openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.connectTimeout = 2500
                c.readTimeout = 2500
                c.doOutput = true
                c.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                OutputStreamWriter(c.outputStream, "UTF-8").use { it.write(text) }
                c.responseCode
                c.disconnect()
            } catch (_: Exception) {
            }
        }
    }
}