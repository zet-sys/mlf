package com.example.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun enc(text: String) = URLEncoder.encode(text.trim(), "UTF-8").replace("+", "%20")

private fun download(url: String): ByteArray {
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 20000
        conn.readTimeout = 30000
        conn.setRequestProperty("User-Agent", "ZyeGramTools/1.0")
        if (conn.responseCode !in 200..299) error("Server membalas ${conn.responseCode}")
        return conn.inputStream.readBytes()
    } finally {
        conn.disconnect()
    }
}

private fun json(url: String) = JSONObject(String(download(url)))

/** Tombol yang mengambil data di latar lalu menampilkan teks hasilnya. */
@Composable
private fun Fetch(button: String, enabled: Boolean = true, copyable: Boolean = false, work: () -> String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Action(if (busy) "Memuat..." else button, enabled && !busy) {
        busy = true
        scope.launch {
            result = try {
                withContext(Dispatchers.IO) { work() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Gagal: ${e.message}. Cek koneksi internet."
            }
            busy = false
        }
    }
    if (result.isNotBlank()) {
        Info(result)
        if (copyable) TextButton({ copyText(context, result) }) { Text("Salin") }
    }
}

@Composable
fun WeatherTool() {
    var city by remember { mutableStateOf("Jakarta") }
    Input(city, "Nama kota") { city = it }
    Fetch("Cek Cuaca", city.isNotBlank()) {
        val place = json("https://geocoding-api.open-meteo.com/v1/search?count=1&language=id&name=${enc(city)}")
            .optJSONArray("results")?.optJSONObject(0) ?: error("Kota tidak ditemukan")
        val data = json(
            "https://api.open-meteo.com/v1/forecast?latitude=${place.getDouble("latitude")}" +
                "&longitude=${place.getDouble("longitude")}" +
                "&current=temperature_2m,relative_humidity_2m,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1",
        )
        val now = data.getJSONObject("current")
        val day = data.getJSONObject("daily")
        "${place.optString("name")}, ${place.optString("country")}\n" +
            "Sekarang ${now.getDouble("temperature_2m")} °C, lembap ${now.getInt("relative_humidity_2m")}%, " +
            "angin ${now.getDouble("wind_speed_10m")} km/j\n" +
            "Hari ini ${day.getJSONArray("temperature_2m_min").get(0)} - ${day.getJSONArray("temperature_2m_max").get(0)} °C, " +
            "peluang hujan ${day.getJSONArray("precipitation_probability_max").get(0)}%\nSumber: Open-Meteo"
    }
}

@Composable
fun PrayerTool() {
    var city by remember { mutableStateOf("Jakarta") }
    Input(city, "Nama kota") { city = it }
    Fetch("Lihat Jadwal", city.isNotBlank()) {
        val data = json("https://api.aladhan.com/v1/timingsByCity?country=Indonesia&method=20&city=${enc(city)}")
            .getJSONObject("data")
        val times = data.getJSONObject("timings")
        listOf("Imsak" to "Imsak", "Subuh" to "Fajr", "Terbit" to "Sunrise", "Dzuhur" to "Dhuhr", "Ashar" to "Asr", "Maghrib" to "Maghrib", "Isya" to "Isha")
            .joinToString("\n", "${data.getJSONObject("date").optString("readable")}\n") { (label, key) ->
                "$label: ${times.getString(key)}"
            }
    }
}

@Composable
fun QuakeTool() {
    Fetch("Cek Gempa Terbaru") {
        val g = json("https://data.bmkg.go.id/DataMKG/TEWS/autogempa.json").getJSONObject("Infogempa").getJSONObject("gempa")
        "${g.optString("Tanggal")} ${g.optString("Jam")}\nMagnitudo ${g.optString("Magnitude")}, kedalaman ${g.optString("Kedalaman")}\n" +
            "${g.optString("Wilayah")}\n${g.optString("Potensi")}\nSumber: BMKG"
    }
}

@Composable
fun TranslateTool() {
    var text by remember { mutableStateOf("") }
    var toEnglish by remember { mutableStateOf(true) }
    Row { FilterChip(true, { toEnglish = !toEnglish }, { Text(if (toEnglish) "Indonesia → Inggris" else "Inggris → Indonesia") }) }
    Input(text, "Teks (maksimal 500 karakter)", 3) { text = it.take(500) }
    Fetch("Terjemahkan", text.isNotBlank(), copyable = true) {
        val pair = if (toEnglish) "id|en" else "en|id"
        json("https://api.mymemory.translated.net/get?q=${enc(text)}&langpair=${enc(pair)}")
            .getJSONObject("responseData").getString("translatedText")
    }
}

@Composable
fun CurrencyTool() {
    var amount by remember { mutableStateOf("1") }
    var from by remember { mutableStateOf("USD") }
    var to by remember { mutableStateOf("IDR") }
    Input(amount, "Jumlah") { amount = it }
    Input(from, "Dari (kode, mis. USD)") { from = it.uppercase().take(3) }
    Input(to, "Ke (kode, mis. IDR)") { to = it.uppercase().take(3) }
    Fetch("Konversi", amount.toDoubleOrNull() != null && from.length == 3 && to.length == 3) {
        val rate = json("https://open.er-api.com/v6/latest/$from").getJSONObject("rates").getDouble(to)
        String.format(Locale("id"), "%s %s = %,.2f %s", amount, from, amount.toDouble() * rate, to)
    }
}

@Composable
fun ShortLinkTool() {
    var link by remember { mutableStateOf("") }
    Input(link, "Link panjang (https://...)") { link = it }
    Fetch("Pendekkan", link.startsWith("http"), copyable = true) {
        String(download("https://is.gd/create.php?format=simple&url=${enc(link)}"))
    }
}

@Composable
fun WikiTool() {
    var query by remember { mutableStateOf("") }
    Input(query, "Cari di Wikipedia") { query = it }
    Fetch("Cari", query.isNotBlank()) {
        val page = json("https://id.wikipedia.org/api/rest_v1/page/summary/${enc(query)}")
        "${page.optString("title")}\n\n${page.optString("extract", "Tidak ditemukan")}\n\nSumber: Wikipedia"
    }
}

@Composable
fun IpTool() {
    Fetch("Cek IP Saya") {
        val d = json("https://ipwho.is/")
        "IP: ${d.optString("ip")}\n${d.optString("city")}, ${d.optString("country")}\n" +
            "Provider: ${d.optJSONObject("connection")?.optString("isp").orEmpty()}"
    }
}

@Composable
fun QrTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var image by remember { mutableStateOf<ByteArray?>(null) }
    var status by remember { mutableStateOf("") }
    Input(text, "Teks atau link", 2) { text = it.take(500) }
    Action("Buat QR", text.isNotBlank()) {
        status = "Memuat..."
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { download("https://api.qrserver.com/v1/create-qr-code/?size=600x600&margin=20&data=${enc(text)}") }
            }.onSuccess { image = it; status = "" }.onFailure { status = "Gagal: ${it.message}" }
        }
    }
    if (status.isNotBlank()) Info(status)
    image?.let { bytes ->
        val bitmap = remember(bytes) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } ?: return
        Image(bitmap.asImageBitmap(), "Kode QR", Modifier.fillMaxWidth().aspectRatio(1f))
        Action("Simpan QR") {
            status = runCatching { saveQr(context, bytes) }.getOrElse { "Gagal menyimpan" }
        }
    }
}

private fun saveQr(context: Context, bytes: ByteArray): String {
    val temp = File(context.cacheDir, "qr.png").apply { writeBytes(bytes) }
    return "Tersimpan di " + saveFile(context, temp, "zyegram_qr_${System.currentTimeMillis()}.png", "image/png", false)
}
