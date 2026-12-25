package com.example.keybridge

import android.content.Context
import android.os.Build
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object Status {
    private const val URL = "https://irapmugnkzyccyzsekyq.supabase.co"
    private const val ANON = "sb_publishable_ml8xhsXgxvF9ZjkAdMJUtw_kA728k8K"

    private val client = createSupabaseClient(URL, ANON) {
        install(Auth)
        install(Postgrest)
    }

    private fun prefs(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    suspend fun enroll(ctx: Context, code: String, role: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                client.auth.signInAnonymously()
                val id = client.postgrest.rpc(
                    function = "enroll_device",
                    parameters = buildJsonObject {
                        put("p_code", code)
                        put("p_label", "${Build.MANUFACTURER} ${Build.MODEL}")
                        put("p_role", role)
                        put("p_model", Build.MODEL)
                    }
                ).decodeSingle<String>()
                prefs(ctx).edit().putString("device_id", id).apply()
                id
            }
        }

    suspend fun heartbeat(ctx: Context, battery: Int?) = withContext(Dispatchers.IO) {
        val id = prefs(ctx).getString("device_id", null) ?: return@withContext
        runCatching {
            client.postgrest.rpc(
                function = "heartbeat",
                parameters = buildJsonObject {
                    put("p_id", id)
                    put("p_battery", battery)
                }
            )
        }
        Unit
    }

    /** step-by-step probe so the toast can stop lying to you */
    suspend fun diag(ctx: Context, code: String): String = withContext(Dispatchers.IO) {
        val out = StringBuilder()
        out.append("url: ").append(URL).append('\n')
        out.append("key: ").append(if (ANON.isBlank()) "EMPTY" else ANON.take(10) + "...").append('\n')
        out.append("code: ").append(code).append("\n\n")

        try {
            client.auth.signInAnonymously()
            out.append("1 auth  OK  uid=").append(client.auth.currentUserOrNull()?.id).append('\n')
        } catch (t: Throwable) {
            out.append("1 auth  FAIL  ").append(t::class.simpleName).append(": ").append(t.message).append('\n')
        }

        try {
            val rows = client.postgrest.from("devices").select().decodeList<JsonObject>()
            out.append("2 read  OK  rows=").append(rows.size).append('\n')
        } catch (t: Throwable) {
            out.append("2 read  FAIL  ").append(t::class.simpleName).append(": ").append(t.message).append('\n')
        }

        try {
            val id = client.postgrest.rpc(
                function = "enroll_device",
                parameters = buildJsonObject {
                    put("p_code", code)
                    put("p_label", "diag")
                    put("p_role", "keybridge")
                    put("p_model", Build.MODEL)
                }
            ).decodeSingle<String>()
            out.append("3 rpc   OK  id=").append(id).append('\n')
        } catch (t: Throwable) {
            out.append("3 rpc   FAIL  ").append(t::class.simpleName).append(": ").append(t.message).append('\n')
        }

        out.append("\nsee logcat tag: KeyBridge")
        out.toString().also { android.util.Log.d("KeyBridge", it) }
    }
}