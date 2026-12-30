package com.example.ui.screens

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class AccountRow(val username: String, val plan: String, val expiresAt: Long, val createdAt: Long, val status: String) {
    val isOwner: Boolean get() = plan == "owner"
    val isPending: Boolean get() = status == "pending"
}

fun planLabel(plan: String): String = when (plan) {
    "harian" -> "Harian"
    "bulanan" -> "Bulanan"
    "tahunan" -> "Tahunan"
    "owner" -> "Owner"
    else -> plan
}

fun formatExpiry(millis: Long): String =
    java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale("id", "ID"))
        .format(java.util.Date(millis))

/** Panggil fungsi Postgres di Supabase lewat PostgREST:
 *  POST <url>/rest/v1/rpc/<fungsi> dengan apikey + Bearer anon. */
private suspend fun supabaseRpcRaw(function: String, body: JSONObject): String =
    withContext(Dispatchers.IO) {
        val conn = URL("$SUPABASE_URL/rest/v1/rpc/$function").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20000
            conn.readTimeout = 30000
            conn.doOutput = true
            conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
            conn.setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val ok = conn.responseCode < 400
            val text = (if (ok) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            if (!ok) {
                val json = runCatching { JSONObject(text) }.getOrNull()
                val msg = json?.optString("message").orEmpty()
                    .ifBlank { json?.optString("details").orEmpty() }
                    .ifBlank { text.ifBlank { "HTTP ${conn.responseCode}" } }
                error(msg)
            }
            text
        } finally {
            conn.disconnect()
        }
    }

suspend fun supabaseRpcObject(function: String, body: JSONObject): JSONObject =
    JSONObject(supabaseRpcRaw(function, body))

suspend fun supabaseRpcArray(function: String, body: JSONObject): JSONArray =
    JSONArray(supabaseRpcRaw(function, body))

fun accountFromJson(o: JSONObject): AccountRow = AccountRow(
    o.getString("username"),
    o.optString("plan"),
    o.optLong("expires_at"),
    o.optLong("created_at"),
    o.optString("status"),
)

fun accountsFromArray(arr: JSONArray): List<AccountRow> =
    (0 until arr.length()).map { i -> accountFromJson(arr.getJSONObject(i)) }
