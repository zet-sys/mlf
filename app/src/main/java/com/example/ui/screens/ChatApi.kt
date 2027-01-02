package com.example.ui.screens

import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Chat Global + Kelola Akun (Supabase).
 *
 * Chat memakai tabel public.global_chat_messages lewat PostgREST
 * (anon key, sama seperti AuthApi). Pesan diambil dengan polling
 * (tiap 4 detik) — lebih sederhana dan tahan banting daripada
 * websocket realtime, dan cukup untuk chat global aplikasi ini.
 *
 * Moderasi yang ada: pesan max 500 karakter, kirim dibatasi
 * 1 pesan / 3 detik (client-side), hapus hanya pesan sendiri
 * (atau owner boleh hapus pesan siapa pun — dicek server-side
 * di fungsi delete_chat_message). Tidak ada filter kata kasar
 * otomatis — owner menghapus manual dari chat / Panel Owner.
 *
 * SEBELUM DIPAKAI: jalankan project/supabase_chat_account.sql
 * di Supabase SQL Editor (sekali saja). Tanpa itu, tabel dan
 * fungsi RPC-nya belum ada dan semua panggilan di sini gagal.
 */

data class ChatMessage(
    val id: Long,
    val username: String,
    val message: String,
    val replyTo: Long?,
    val replyUsername: String?,
    val replyText: String?,
    val isOwner: Boolean,
    val createdAtMillis: Long,
)

data class ExtendRequest(
    val id: Long,
    val username: String,
    val unit: String, // "hari" | "bulan" | "tahun"
    val count: Int,
    val status: String,
    val createdAtMillis: Long,
)

fun extendRequestFromJson(o: JSONObject): ExtendRequest = ExtendRequest(
    o.optLong("id"),
    o.optString("username"),
    o.optString("unit"),
    o.optInt("count"),
    o.optString("status"),
    o.optLong("created_at"),
)

fun durationLabel(unit: String, count: Int): String {
    val u = when (unit) {
        "hari" -> if (count == 1) "hari" else "hari"
        "bulan" -> "bulan"
        "tahun" -> "tahun"
        else -> unit
    }
    return "$count $u"
}

private suspend fun supabaseGet(path: String): String = withContext(Dispatchers.IO) {
    val conn = URL("$SUPABASE_URL$path").openConnection() as HttpURLConnection
    try {
        conn.requestMethod = "GET"
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
        conn.setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
        conn.setRequestProperty("Accept", "application/json")
        val ok = conn.responseCode < 400
        val text = (if (ok) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText().orEmpty()
        if (!ok) error(text.ifBlank { "HTTP ${conn.responseCode}" })
        text
    } finally {
        conn.disconnect()
    }
}

private suspend fun supabasePost(path: String, body: JSONObject): String = withContext(Dispatchers.IO) {
    val conn = URL("$SUPABASE_URL$path").openConnection() as HttpURLConnection
    try {
        conn.requestMethod = "POST"
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.doOutput = true
        conn.setRequestProperty("apikey", SUPABASE_ANON_KEY)
        conn.setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("Prefer", "return=representation")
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

/** "2027-01-02T04:00:00+00:00" -> milidetik (UTC -> waktu lokal HP). */
fun parseSupabaseTime(iso: String): Long {
    if (iso.isBlank()) return 0L
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )
    for (p in patterns) {
        try {
            val fmt = SimpleDateFormat(p, Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return fmt.parse(iso)?.time ?: 0L
        } catch (_: Exception) {
        }
    }
    return 0L
}

fun formatChatTime(millis: Long): String {
    if (millis <= 0L) return ""
    val fmt = SimpleDateFormat("HH:mm", Locale("id", "ID"))
    fmt.timeZone = TimeZone.getDefault()
    return fmt.format(java.util.Date(millis))
}

fun formatChatDate(millis: Long): String {
    if (millis <= 0L) return ""
    val fmt = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
    fmt.timeZone = TimeZone.getDefault()
    return fmt.format(java.util.Date(millis))
}

private fun chatMessageFromJson(o: JSONObject): ChatMessage = ChatMessage(
    o.optLong("id"),
    o.optString("username"),
    o.optString("message"),
    if (o.isNull("reply_to")) null else o.optLong("reply_to"),
    o.optString("reply_username").takeIf { it.isNotBlank() },
    o.optString("reply_text").takeIf { it.isNotBlank() },
    o.optBoolean("is_owner"),
    parseSupabaseTime(o.optString("created_at")),
)

/** 60 pesan terakhir, urutan kronologis (lama -> baru). */
suspend fun fetchChatMessages(limit: Int = 60): List<ChatMessage> {
    val text = supabaseGet(
        "/rest/v1/global_chat_messages" +
            "?select=id,username,message,reply_to,reply_username,reply_text,is_owner,created_at" +
            "&deleted_at=is.null&order=created_at.desc&limit=$limit"
    )
    val arr = JSONArray(text)
    val list = (0 until arr.length()).map { chatMessageFromJson(arr.getJSONObject(it)) }
    return list.reversed()
}

suspend fun sendChatMessage(
    username: String,
    message: String,
    isOwner: Boolean,
    replyTo: ChatMessage? = null,
): ChatMessage {
    val body = JSONObject().apply {
        put("username", username)
        put("message", message)
        put("is_owner", isOwner)
        if (replyTo != null) {
            put("reply_to", replyTo.id)
            put("reply_username", replyTo.username)
            put("reply_text", replyTo.message.take(200))
        }
    }
    val text = supabasePost("/rest/v1/global_chat_messages", body)
    val arr = JSONArray(text)
    if (arr.length() == 0) error("Gagal mengirim pesan")
    return chatMessageFromJson(arr.getJSONObject(0))
}

/** Hapus pesan sendiri (atau owner hapus pesan siapa pun). */
suspend fun deleteChatMessage(id: Long, username: String) {
    supabaseRpcObject(
        "delete_chat_message",
        JSONObject().put("p_id", id).put("p_username", username),
    )
}

/** Ubah kata sandi sendiri (verifikasi kata sandi lama di server). */
suspend fun changePassword(username: String, oldPassword: String, newPassword: String) {
    supabaseRpcObject(
        "change_password",
        JSONObject()
            .put("p_username", username)
            .put("p_old_password", oldPassword)
            .put("p_new_password", newPassword),
    )
}

/** Ajukan perpanjang masa aktif ke owner. */
suspend fun requestExtension(username: String, unit: String, count: Int) {
    supabaseRpcObject(
        "request_extension",
        JSONObject()
            .put("p_username", username)
            .put("p_unit", unit)
            .put("p_count", count),
    )
}

/** Permintaan perpanjang milik sendiri yang masih pending (null kalau tidak ada). */
suspend fun myExtendRequest(username: String): ExtendRequest? {
    val json = supabaseRpcObject(
        "my_extend_request",
        JSONObject().put("p_username", username),
    )
    val req = json.optJSONObject("request") ?: return null
    return extendRequestFromJson(req)
}

/** Daftar permintaan perpanjang pending (owner saja). */
suspend fun listExtendRequests(ownerPassword: String): List<ExtendRequest> {
    // Fungsi mengembalikan jsonb array; PostgREST mengirim array-nya
    // langsung sebagai body, jadi pakai supabaseRpcArray.
    val arr = supabaseRpcArray(
        "list_extend_requests",
        JSONObject().put("p_owner_password", ownerPassword),
    )
    return (0 until arr.length()).map { extendRequestFromJson(arr.getJSONObject(it)) }
}

/** Tandai permintaan selesai (owner, setelah extend_account kalau disetujui). */
suspend fun decideExtendRequest(id: Long, approved: Boolean, ownerPassword: String) {
    supabaseRpcObject(
        "decide_extend_request",
        JSONObject()
            .put("p_id", id)
            .put("p_approved", approved)
            .put("p_owner_password", ownerPassword),
    )
}
