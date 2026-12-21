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
}