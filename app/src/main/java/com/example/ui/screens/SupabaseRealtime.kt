package com.example.ui.screens

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Realtime Supabase (protokol Phoenix v1.0.0) untuk satu baris akun:
 * memberi tahu saat baris berubah (misal pending -> active).
 * Tanpa library tambahan: OkHttp WebSocket yang sudah ada di aplikasi.
 * Kalau koneksi putus, sambung ulang sendiri; layar pending juga tetap
 * mengecek status tiap 15 detik sebagai cadangan.
 */
class SupabaseRealtime(
    private val scope: CoroutineScope,
    private val username: String,
    private val onAccountChanged: () -> Unit,
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private var socket: WebSocket? = null
    private var heartbeatJob: kotlinx.coroutines.Job? = null
    private var ref = 0
    private var started = false

    fun start() {
        if (started) return
        started = true
        connect()
    }

    private fun connect() {
        val base = SUPABASE_URL.trimEnd('/')
        if (base.isBlank() || SUPABASE_ANON_KEY.isBlank()) return
        val url = base.replace("https://", "wss://").replace("http://", "ws://") +
            "/realtime/v1/websocket?apikey=$SUPABASE_ANON_KEY&vsn=1.0.0"
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                sendJoin()
                heartbeatJob?.cancel()
                heartbeatJob = scope.launch {
                    while (isActive) {
                        delay(25000)
                        sendHeartbeat()
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val json = JSONObject(text)
                    if (json.optString("event") == "postgres_changes") {
                        onAccountChanged()
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        heartbeatJob?.cancel()
        socket = null
        if (!started) return
        scope.launch {
            delay(5000)
            if (started) connect()
        }
    }

    private fun sendJoin() {
        val change = JSONObject()
            .put("event", "UPDATE")
            .put("schema", "public")
            .put("table", "accounts")
            .put("filter", "username=eq.$username")
        val payload = JSONObject()
            .put("config", JSONObject().put("postgres_changes", JSONArray().put(change)))
        val join = JSONObject()
            .put("topic", "realtime:public:accounts")
            .put("event", "phx_join")
            .put("payload", payload)
            .put("ref", (++ref).toString())
        socket?.send(join.toString())
    }

    private fun sendHeartbeat() {
        val hb = JSONObject()
            .put("topic", "phoenix")
            .put("event", "heartbeat")
            .put("payload", JSONObject())
            .put("ref", (++ref).toString())
        socket?.send(hb.toString())
    }

    fun stop() {
        started = false
        heartbeatJob?.cancel()
        socket?.close(1000, "stop")
        socket = null
    }
}
