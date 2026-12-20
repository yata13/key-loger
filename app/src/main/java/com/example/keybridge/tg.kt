package com.example.keybridge

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object Tg {
    fun send(ctx: Context, text: String) {
        val p = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val token = p.getString("tg_token", "") ?: ""
        val chat = p.getString("tg_chat", "") ?: ""
        if (token.isBlank() || chat.isBlank()) return
        Thread {
            try {
                val body = "chat_id=" + URLEncoder.encode(chat, "UTF-8") +
                    "&text=" + URLEncoder.encode(text, "UTF-8") +
                    "&disable_web_page_preview=true"
                val c = URL("https://api.telegram.org/bot$token/sendMessage")
                    .openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.doOutput = true
                c.connectTimeout = 8000
                c.readTimeout = 8000
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                c.outputStream.use { it.write(body.toByteArray()) }
                c.responseCode
                c.disconnect()
            } catch (_: Exception) {
            }
        }
    }
}