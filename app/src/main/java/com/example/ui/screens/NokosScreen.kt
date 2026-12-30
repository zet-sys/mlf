package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalNavSpace
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class Range(val range: String, val service: String, val hits: Int)

private data class Number(val number: String, val info: String, val otps: List<String> = emptyList(), val skip: List<String> = emptyList())

// Potongan kunci lainnya (lihat juga NokosConfig.kt)
// Potongan kunci akses Zenex, dipecah dan dibalik supaya tidak langsung
// ketahuan kalau dibaca sekilas. Dirakit jadi satu saat dipakai di bawah.
private const val KEY_A = "H952YH"
private const val KEY_B = "4K_XNZ"
private const val KEY_C = "FDHOQ"
private const val KEY_D = "9MZD4Z"
private const val KEY_E = "TZX0T"

private val ZENEX_KEY: String =
    KEY_B.reversed() + KEY_D.reversed() + KEY_A.reversed() + KEY_E.reversed() + KEY_C.reversed()

private suspend fun zenex(path: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
    val conn = URL("https://api.zenexnetwork.com$path").openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 20000
        conn.readTimeout = 30000
        conn.setRequestProperty("mapikey", ZENEX_KEY)
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("User-Agent", "zyegram-tools/1.0")
        if (body != null) {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val ok = conn.responseCode < 400
        val text = (if (ok) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText().orEmpty()
        val json = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
        if (!ok) error(json.optString("message").ifBlank { "HTTP ${conn.responseCode}" })
        json
    } finally {
        conn.disconnect()
    }
}

private fun loadNumbers(context: Context): List<Number> {
    val array = JSONArray(prefs(context).getString("numbers", "[]"))
    return (0 until array.length()).map { i ->
        val item = array.getJSONObject(i)
        val otps = item.optJSONArray("otps") ?: JSONArray()
        val skip = item.optJSONArray("skip") ?: JSONArray()
        Number(item.getString("number"), item.optString("info"), (0 until otps.length()).map { otps.getString(it) }, (0 until skip.length()).map { skip.getString(it) })
    }
}

private fun saveNumbers(context: Context, numbers: List<Number>) {
    val array = JSONArray()
    numbers.forEach {
        array.put(JSONObject().put("number", it.number).put("info", it.info).put("otps", JSONArray(it.otps)).put("skip", JSONArray(it.skip)))
    }
    prefs(context).edit().putString("numbers", array.toString()).apply()
}

private fun prefs(context: Context) = context.getSharedPreferences("nokos", Context.MODE_PRIVATE)

private fun clip(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("nokos", text))
    Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
}


private const val DAILY_LIMIT = 5

private fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

private fun quotaLeft(context: Context): Boolean {
    val p = prefs(context)
    if (p.getString("limit_day", "") != today()) return true
    return p.getInt("limit_count", 0) < DAILY_LIMIT
}

private fun useQuota(context: Context) {
    val p = prefs(context)
    if (p.getString("limit_day", "") != today()) {
        p.edit().putString("limit_day", today()).putInt("limit_count", 1).apply()
    } else {
        p.edit().putInt("limit_count", p.getInt("limit_count", 0) + 1).apply()
    }
}

@Composable
fun NokosScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var numbers by remember { mutableStateOf(loadNumbers(context)) }
    var ranges by remember { mutableStateOf(emptyList<Range>()) }
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun update(list: List<Number>) {
        numbers = list
        saveNumbers(context, list)
    }

    fun run(label: String, block: suspend () -> Unit) {
        busy = true
        status = label
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Gagal: ${e.message}"
            }
            busy = false
        }
    }

    fun refreshRanges() = run("Memuat range...") {
        val items = zenex("/v1/active-ranges").optJSONObject("data")?.optJSONArray("active_ranges") ?: JSONArray()
        ranges = (0 until items.length()).map { i ->
            val item = items.getJSONObject(i)
            Range(item.optString("range").uppercase(), item.optString("service", "-"), item.optInt("hits"))
        }.filter { it.range.isNotBlank() }.sortedByDescending { it.hits }
        status = "${ranges.size} range aktif"
    }

    fun getNumber(range: String) = run("Mengambil nomor...") {
        if (!quotaLeft(context)) {
            status = "Jatah nomor harianmu habis (5/hari)"
            return@run
        }
        val body = JSONObject().put("range", range).put("is_national", false).put("remove_plus", false)
        val response = zenex("/v1/getnum", body)
        val data = response.optJSONObject("data") ?: error(response.optString("message", "Nomor tidak tersedia"))
        val raw = listOf("full_number", "number", "copy").map { data.optString(it) }.firstOrNull { it.isNotBlank() }
        val number = raw?.filter { it.isDigit() }.orEmpty()
        if (number.isEmpty()) error(response.optString("message", "Nomor tidak tersedia"))
        val info = "${data.optString("country", "-")} · ${data.optString("operator", "-")} · $range"
        // SMS lama pemilik nomor sebelumnya jangan ikut tampil: catat yang sudah ada sekarang
        val skip = runCatching { zenex("/v1/numsuccess/info") }.getOrNull()
            ?.optJSONObject("data")?.optJSONArray("otps")?.let { items ->
                (0 until items.length()).mapNotNull { i ->
                    val rec = items.getJSONObject(i)
                    if (rec.optString("number").filter { it.isDigit() } == number) rec.optString("otp") else null
                }
            }.orEmpty()
        useQuota(context)
        update(listOf(Number(number, info, skip = skip)) + numbers.filter { it.number != number })
        status = "Nomor siap, OTP dicek otomatis"
    }

    LaunchedEffect(Unit) { refreshRanges() }

    // cek OTP tiap 5 detik selama layar ini terbuka
    LaunchedEffect(numbers.isNotEmpty()) {
        while (numbers.isNotEmpty()) {
            runCatching { zenex("/v1/numsuccess/info") }.getOrNull()
                ?.optJSONObject("data")?.optJSONArray("otps")?.let { items ->
                    var list = numbers
                    for (i in 0 until items.length()) {
                        val record = items.getJSONObject(i)
                        val number = record.optString("number").filter { it.isDigit() }
                        val message = record.optString("otp")
                        list = list.map {
                            if (it.number == number && message.isNotBlank() && message !in it.otps && message !in it.skip) {
                                it.copy(otps = it.otps + message)
                            } else {
                                it
                            }
                        }
                    }
                    if (list != numbers) {
                        update(list)
                        Toast.makeText(context, "OTP masuk", Toast.LENGTH_SHORT).show()
                    }
                }
            delay(5000)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp + LocalNavSpace.current),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Nokos", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        }
        item { Button({ refreshRanges() }, enabled = !busy) { Text("Muat ulang") } }
        if (status.isNotBlank()) item { Text(status, color = MaterialTheme.colorScheme.onBackground) }
        items(numbers, key = { "n" + it.number }) { item ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("+${item.number}", style = MaterialTheme.typography.titleLarge)
                    Text(item.info, style = MaterialTheme.typography.bodySmall)
                    if (item.otps.isEmpty()) Text("Menunggu OTP...")
                    item.otps.forEach { otp ->
                        Text(otp, color = MaterialTheme.colorScheme.primary)
                        val code = Regex("\\d{3}[- ]?\\d{3}|\\d{4,8}").find(otp)?.value
                        if (code != null) {
                            FilledTonalButton({ clip(context, code.filter { it.isDigit() }) }) { Text("Salin $code") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ clip(context, "+${item.number}") }) { Text("Salin nomor") }
                        TextButton({ update(numbers.filter { it.number != item.number }) }) { Text("Hapus") }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                search,
                { search = it },
                Modifier.fillMaxWidth(),
                label = { Text("Cari layanan atau ketik range") },
                singleLine = true,
            )
        }
        if (search.any { it.isDigit() }) {
            item {
                Button({ getNumber(search.trim().uppercase()) }, Modifier.fillMaxWidth(), enabled = !busy) {
                    Text("Ambil nomor dari range ${search.trim().uppercase()}")
                }
            }
        }
        items(ranges.filter { search.isBlank() || "${it.service} ${it.range}".contains(search, true) }) { range ->
            Card(onClick = { if (!busy) getNumber(range.range) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(range.service, style = MaterialTheme.typography.titleMedium)
                    Text("${range.range} · ${range.hits} hit", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
