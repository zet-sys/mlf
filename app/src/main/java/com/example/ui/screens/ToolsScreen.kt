package com.example.ui.screens

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalNavSpace
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Tool yang sedang terbuka; null = menu utama Tools. */
object ToolsNav {
    var open by mutableStateOf<String?>(null)
    var category by mutableStateOf(0)
}

private data class Tool(val id: String, val category: String, val title: String, val desc: String, val icon: ImageVector)

private val categories = listOf("Mobile Legends", "Downloader", "Alight Motion", "Image/Video", "Online", "Nekopoi", "Roblox", "Lainnya")

private val tools = listOf(
    Tool("search", "Mobile Legends", "Cek Pemain & Skin", "Cari nickname dan lihat koleksi skin MLBB", Icons.Rounded.Search),
    Tool("winrate", "Mobile Legends", "Kalkulator Win Rate", "Hitung win streak untuk mencapai target WR", Icons.Rounded.Calculate),
    Tool("nick", "Mobile Legends", "Nama Keren", "Ubah nickname jadi gaya unik", Icons.Rounded.TextFields),
    Tool("tiktok", "Downloader", "TikTok Downloader", "Unduh video tanpa watermark atau audionya", Icons.Rounded.Download),
    Tool("am", "Alight Motion", "Edit Preset", "Impor link / XML preset, ganti foto, teks, lagu, lalu export", Icons.Rounded.Movie),
    Tool("finder", "Alight Motion", "Preset Finder", "Cari preset dari link atau judul TikTok", Icons.Rounded.TravelExplore),
    Tool("enhance", "Image/Video", "Enhance Foto", "Perjelas foto 2x / 4x offline di HP, before after", Icons.Rounded.AutoFixHigh),
    Tool("compress", "Image/Video", "Kompres Foto", "Perkecil ukuran foto", Icons.Rounded.Compress),
    Tool("audio", "Image/Video", "Ekstrak Audio", "Ambil suara dari video jadi M4A", Icons.Rounded.MusicNote),
    Tool("b64", "Lainnya", "Base64", "Encode dan decode teks", Icons.Rounded.Code),
    Tool("count", "Lainnya", "Penghitung Teks", "Hitung kata, karakter, dan baris", Icons.Rounded.FormatListNumbered),
    Tool("disc", "Lainnya", "Kalkulator Diskon", "Hitung harga setelah diskon", Icons.Rounded.Percent),
    Tool("pick", "Lainnya", "Pengacak Pilihan", "Pilih acak dari daftar", Icons.Rounded.Casino),
    Tool("watch", "Lainnya", "Stopwatch", "Hitung waktu", Icons.Rounded.Timer),
    Tool("torch", "Lainnya", "Senter", "Nyalakan flash HP", Icons.Rounded.FlashlightOn),
    Tool("device", "Lainnya", "Info HP", "Model, Android, dan penyimpanan", Icons.Rounded.PhoneAndroid),
    Tool("pdf", "Image/Video", "Foto ke PDF", "Gabungkan foto jadi satu PDF", Icons.Rounded.PictureAsPdf),
    Tool("frame", "Image/Video", "Ambil Frame Video", "Simpan satu gambar dari video", Icons.Rounded.Image),
    Tool("unit", "Lainnya", "Konversi Satuan", "Panjang, berat, suhu, data", Icons.Rounded.SwapHoriz),
    Tool("hash", "Lainnya", "Hash Teks", "MD5, SHA-1, SHA-256", Icons.Rounded.Tag),
    Tool("morse", "Lainnya", "Kode Morse", "Teks ke morse dan sebaliknya", Icons.Rounded.Sensors),
    Tool("color", "Lainnya", "Pemilih Warna", "Campur warna, salin HEX", Icons.Rounded.Palette),
    Tool("split", "Lainnya", "Patungan", "Bagi tagihan rata", Icons.Rounded.Groups),
    Tool("age", "Lainnya", "Hitung Umur", "Umur dalam tahun dan hari", Icons.Rounded.Cake),
    Tool("compass", "Lainnya", "Kompas", "Arah mata angin", Icons.Rounded.Explore),
    Tool("weather", "Online", "Cuaca", "Cuaca hari ini di kotamu", Icons.Rounded.WbSunny),
    Tool("prayer", "Online", "Jadwal Sholat", "Waktu sholat per kota", Icons.Rounded.Schedule),
    Tool("quake", "Online", "Info Gempa", "Gempa terbaru dari BMKG", Icons.Rounded.Warning),
    Tool("translate", "Online", "Penerjemah", "Indonesia dan Inggris", Icons.Rounded.Translate),
    Tool("currency", "Online", "Kurs Mata Uang", "Konversi mata uang", Icons.Rounded.CurrencyExchange),
    Tool("qr", "Online", "Pembuat QR", "Buat dan simpan kode QR", Icons.Rounded.QrCode),
    Tool("short", "Online", "Pemendek Link", "Persingkat URL panjang", Icons.Rounded.Link),
    Tool("wiki", "Online", "Wikipedia", "Ringkasan artikel", Icons.Rounded.MenuBook),
    Tool("ip", "Online", "Cek IP", "IP dan provider kamu", Icons.Rounded.Public),
    Tool("pass", "Lainnya", "Generator Password", "Buat password acak yang kuat", Icons.Rounded.Password),
    Tool("nekopoi", "Nekopoi", "Nekopoi (18+)", "Cari & tonton video langsung di APK via streampoi HLS", Icons.Rounded.PlayCircle),
    Tool("roblox", "Roblox", "Buat Akun Roblox", "Daftar akun Roblox di APK, captcha diselesaikan sendiri", Icons.Rounded.PersonAdd),
)

private fun openPresetEditor(context: Context, link: String? = null, file: File? = null) {
    val engineReady = Build.VERSION.SDK_INT >= 26 && runCatching { System.loadLibrary("amengine") }.isSuccess
    if (!engineReady) {
        Toast.makeText(context, "Editor preset belum mendukung HP ini (butuh Android 8+)", Toast.LENGTH_LONG).show()
        return
    }
    val intent = Intent(context, com.amstudio.app.MainActivity::class.java)
    if (link != null) {
        intent.setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
    }
    if (file != null) intent.putExtra("preset_path", file.absolutePath)
    context.startActivity(intent)
}

private data class Preset(val url: String, val title: String, val from: String)

private val presetLink = Regex(
    "(?:https?://)?(?:[\\w-]+\\.)*(?:alightcreative\\.com/am/share|alight\\.link|mediafire\\.com|drive\\.google\\.com|drive\\.usercontent\\.google\\.com|docs\\.google\\.com|sfile\\.mobi|sfile\\.co|mega\\.nz|bit\\.ly|s\\.id|tinyurl\\.com|linktr\\.ee|sfl\\.gl)/[^\\s\"'<>]+",
    RegexOption.IGNORE_CASE,
)

private suspend fun tikwm(path: String): JSONObject {
    kotlinx.coroutines.delay(1100) // batas layanan gratis: 1 permintaan per detik
    return withContext(Dispatchers.IO) {
        val conn = URL("https://www.tikwm.com/api/$path").openConnection() as HttpURLConnection
        conn.connectTimeout = 20000
        conn.readTimeout = 30000
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
        try {
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            if (json.optInt("code", -1) != 0) error(json.optString("msg", "Gagal mengambil data"))
            json.optJSONObject("data") ?: JSONObject()
        } finally {
            conn.disconnect()
        }
    }
}

private fun links(text: String, from: String, title: String) = presetLink.findAll(text).map {
    val raw = it.value.trimEnd('.', ',', ')', '!')
    Preset(if (raw.startsWith("http", true)) raw else "https://$raw", title, from)
}.toList()

/** Ambil link preset dari caption, komentar, dan balasan satu video. */
private suspend fun scanVideo(video: String, caption: String, found: (List<Preset>) -> Unit) {
    val title = caption.take(80).ifBlank { "Preset" }
    found(links(caption, "caption", title))
    // Link sering ditaruh di bio pembuat video
    Regex("tiktok\\.com/@([\\w.]+)").find(video)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }?.let { author ->
        runCatching { tikwm("user/info?unique_id=$author") }.getOrNull()?.let { data ->
            val user = data.optJSONObject("user")
            val bio = user?.optString("signature").orEmpty() + " " + (user?.optJSONObject("bioLink")?.optString("link") ?: "")
            found(links(bio, "bio @$author", title))
        }
    }
    val url = URLEncoder.encode(video, "UTF-8")
    var cursor = "0"
    var replyBudget = 8
    repeat(3) {
        val page = tikwm("comment/list/?url=$url&count=50&cursor=$cursor")
        val comments = page.optJSONArray("comments") ?: return
        for (i in 0 until comments.length()) {
            val comment = comments.getJSONObject(i)
            val user = "@" + (comment.optJSONObject("user")?.optString("unique_id") ?: "komentar")
            found(links(comment.optString("text"), user, title))
            if (comment.optInt("reply_total") > 0 && replyBudget > 0) {
                replyBudget--
                val id = comment.optString("id")
                val videoId = comment.optString("video_id")
                val replies = runCatching { tikwm("comment/reply/?video_id=$videoId&comment_id=$id&count=30") }
                    .getOrNull()?.optJSONArray("comments") ?: continue
                for (k in 0 until replies.length()) found(links(replies.getJSONObject(k).optString("text"), "balasan", title))
            }
        }
        if (!page.optBoolean("hasMore")) return
        cursor = page.optString("cursor")
    }
}

private fun driveId(url: String): String? =
    if ("google.com" !in url) null
    else Regex("(?:/d/|[?&]id=)([\\w-]{20,})").find(url)?.groupValues?.get(1)

/** Unduh file preset (XML / ZIP) dari Google Drive. */
private fun downloadDrive(context: Context, id: String): File {
    val conn = URL("https://drive.usercontent.google.com/download?id=$id&export=download&confirm=t")
        .openConnection() as HttpURLConnection
    conn.connectTimeout = 20000
    conn.readTimeout = 120000
    try {
        if (conn.responseCode != 200) error("Drive membalas ${conn.responseCode}")
        val bytes = conn.inputStream.readBytes()
        val head = String(bytes.copyOf(minOf(bytes.size, 300))).trimStart()
        if (head.startsWith("<!DOCTYPE html", true) || head.startsWith("<html", true)) {
            error("File tidak publik atau bukan file langsung")
        }
        val zip = bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (!zip && !head.startsWith("<")) error("File bukan XML / ZIP preset")
        return File(context.cacheDir, "drive_preset." + if (zip) "zip" else "xml").apply { writeBytes(bytes) }
    } finally {
        conn.disconnect()
    }
}

@Composable
private fun PresetFinder() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val results = remember { mutableStateListOf<Preset>() }
    val found: (List<Preset>) -> Unit = { list ->
        list.forEach { preset -> if (results.none { it.url == preset.url }) results.add(preset) }
    }

    Field(query, "Link video TikTok atau judul preset") { query = it }
    Button(
        enabled = !busy && query.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            results.clear()
            scope.launch {
                try {
                    val input = query.trim()
                    val link = Regex("https?://\\S*tiktok\\.com/\\S+").find(input)?.value
                    if (link != null) {
                        status = "Memindai video..."
                        val info = tikwm("?url=" + URLEncoder.encode(link, "UTF-8"))
                        scanVideo(link, info.optString("title"), found)
                    } else {
                        status = "Mencari video..."
                        val words = URLEncoder.encode("$input preset alight motion", "UTF-8")
                        val videos = tikwm("feed/search?keywords=$words&count=10").optJSONArray("videos")
                        val total = videos?.length() ?: 0
                        for (i in 0 until total) {
                            val video = videos!!.getJSONObject(i)
                            status = "Memindai video ${i + 1}/$total..."
                            val author = video.optJSONObject("author")?.optString("unique_id").orEmpty()
                            val videoUrl = "https://www.tiktok.com/@$author/video/${video.optString("video_id")}"
                            runCatching { scanVideo(videoUrl, video.optString("title"), found) }
                        }
                    }
                    status = if (results.isEmpty()) "Tidak ada link preset ditemukan" else "${results.size} preset ditemukan"
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status = "Gagal: ${e.message}. Cek koneksi internet."
                }
                busy = false
            }
        },
    ) { Text(if (busy) "Mencari..." else "Cari Preset") }
    if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.onBackground)

    results.forEach { preset ->
        val alight = "alightcreative.com" in preset.url || "alight.link" in preset.url
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(preset.title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                Text("${preset.from} · ${preset.url}", style = MaterialTheme.typography.bodySmall, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val drive = driveId(preset.url)
                    Button({
                        val browser = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(preset.url))) }
                        }
                        when {
                            alight -> openPresetEditor(context, preset.url)
                            drive != null -> scope.launch {
                                status = "Mengunduh dari Drive..."
                                runCatching { withContext(Dispatchers.IO) { downloadDrive(context, drive) } }
                                    .onSuccess {
                                        status = "Membuka di editor..."
                                        openPresetEditor(context, file = it)
                                    }
                                    .onFailure {
                                        status = "${it.message}. Dibuka di browser."
                                        browser()
                                    }
                            }
                            else -> browser()
                        }
                    }) { Text(if (alight || drive != null) "Buka di Editor" else "Buka Link") }
                    OutlinedButton({ copy(context, preset.url) }) { Text("Salin") }
                }
            }
        }
    }
}

@Composable
fun ToolsScreen(searchContent: @Composable () -> Unit) {
    val open = ToolsNav.open
    BackHandler(enabled = open != null) { ToolsNav.open = null }
    if (open == "search") {
        searchContent()
        return
    }
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (open != null) {
                IconButton(onClick = { ToolsNav.open = null }) { Icon(Icons.Rounded.Close, "Tutup") }
            }
            Text(
                tools.firstOrNull { it.id == open }?.title ?: "ZyeGram Tools",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        when (open) {
            "finder" -> PresetFinder()
            "enhance" -> EnhanceTool()
            "weather" -> WeatherTool()
            "prayer" -> PrayerTool()
            "quake" -> QuakeTool()
            "translate" -> TranslateTool()
            "currency" -> CurrencyTool()
            "qr" -> QrTool()
            "short" -> ShortLinkTool()
            "wiki" -> WikiTool()
            "ip" -> IpTool()
            "pdf" -> PdfTool()
            "frame" -> FrameTool()
            "unit" -> UnitTool()
            "hash" -> HashTool()
            "morse" -> MorseTool()
            "color" -> ColorTool()
            "split" -> SplitTool()
            "age" -> AgeTool()
            "compass" -> CompassTool()
            "compress" -> CompressTool()
            "audio" -> AudioTool()
            "b64" -> Base64Tool()
            "count" -> CounterTool()
            "disc" -> DiscountTool()
            "pick" -> PickerTool()
            "watch" -> StopwatchTool()
            "torch" -> TorchTool()
            "device" -> DeviceTool()
            "tiktok" -> TikTokTool()
            "winrate" -> WinRateTool()
            "nick" -> NickTool()
            "pass" -> PasswordTool()
            "nekopoi" -> NekopoiTool()
            "roblox" -> RobloxTool()
            else -> {
                ScrollableTabRow(
                    selectedTabIndex = ToolsNav.category,
                    edgePadding = 0.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                ) {
                    categories.forEachIndexed { index, name ->
                        Tab(
                            selected = ToolsNav.category == index,
                            onClick = { ToolsNav.category = index },
                            text = { Text(name) },
                        )
                    }
                }
                tools.filter { it.category == categories[ToolsNav.category] }.forEach { tool ->
                    ToolCard(tool) { if (tool.id == "am") openPresetEditor(context) else ToolsNav.open = tool.id }
                }
            }
        }
        Spacer(Modifier.height(LocalNavSpace.current))
    }
}

@Composable
private fun ToolCard(tool: Tool, onClick: () -> Unit) {
    Card(onClick = onClick, shape = MaterialTheme.shapes.extraLarge) {
        Row(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(tool.icon, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(tool.title, style = MaterialTheme.typography.titleMedium)
                Text(tool.desc, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("ZyeGram", text))
    Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
}

@Composable
private fun Field(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)
}

private data class TikTok(val title: String, val video: String, val audio: String)

private fun fetchTikTok(link: String): TikTok {
    val api = URL("https://www.tikwm.com/api/?url=" + URLEncoder.encode(link, "UTF-8"))
    val conn = api.openConnection() as HttpURLConnection
    conn.connectTimeout = 20000
    conn.readTimeout = 30000
    try {
        val json = JSONObject(conn.inputStream.bufferedReader().readText())
        if (json.optInt("code", -1) != 0) error(json.optString("msg", "Link tidak valid"))
        val data = json.getJSONObject("data")
        fun full(url: String) = if (url.startsWith("/")) "https://www.tikwm.com$url" else url
        return TikTok(data.optString("title"), full(data.optString("play")), full(data.optString("music")))
    } finally {
        conn.disconnect()
    }
}

private fun download(context: Context, url: String, name: String) {
    runCatching {
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        } else {
            request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, name)
        }
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
    }.onSuccess {
        Toast.makeText(context, "Mengunduh $name", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "Gagal mengunduh", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun TikTokTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<TikTok?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Field(link, "Tempel link TikTok") { link = it }
    Button(
        enabled = !busy && link.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            error = null
            result = null
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { fetchTikTok(link.trim()) } }
                    .onSuccess { result = it }
                    .onFailure { error = it.message ?: "Gagal mengambil data" }
                busy = false
            }
        },
    ) { Text(if (busy) "Memproses..." else "Ambil") }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    result?.let { video ->
        Text(video.title, color = MaterialTheme.colorScheme.onBackground)
        val stamp = System.currentTimeMillis()
        if (video.video.isNotBlank()) {
            FilledTonalButton({ download(context, video.video, "zyegram_$stamp.mp4") }, Modifier.fillMaxWidth()) { Text("Unduh Video") }
        }
        if (video.audio.isNotBlank()) {
            FilledTonalButton({ download(context, video.audio, "zyegram_$stamp.mp3") }, Modifier.fillMaxWidth()) { Text("Unduh Audio") }
        }
    }
}

@Composable
private fun WinRateTool() {
    var matches by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    Field(matches, "Total match") { matches = it }
    Field(rate, "Win rate sekarang (%)") { rate = it }
    Field(target, "Target win rate (%)") { target = it }

    val m = matches.toIntOrNull()
    val w = rate.replace(',', '.').toDoubleOrNull()
    val t = target.replace(',', '.').toDoubleOrNull()
    if (m != null && w != null && t != null) {
        val text = when {
            m <= 0 || w !in 0.0..100.0 || t !in 0.0..100.0 -> "Angka tidak valid"
            w >= t -> "Target sudah tercapai"
            t >= 100.0 -> "WR 100% tidak bisa dicapai kalau sudah pernah kalah"
            else -> "Butuh ${ceil((t * m - w * m) / (100 - t)).toLong()} kemenangan beruntun tanpa kalah"
        }
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

private const val SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ"

private fun shift(text: String, upper: Int, lower: Int) = text.map {
    when (it) {
        in 'A'..'Z' -> (upper + (it - 'A')).toChar()
        in 'a'..'z' -> (lower + (it - 'a')).toChar()
        else -> it
    }
}.joinToString("")

private fun styles(name: String): List<String> {
    val small = name.map { if (it.lowercaseChar() in 'a'..'z') SMALL_CAPS[it.lowercaseChar() - 'a'] else it }.joinToString("")
    val wide = shift(name, 0xFF21, 0xFF41)
    val circle = shift(name, 0x24B6, 0x24D0)
    return listOf(small, wide, circle, "꧁$name꧂", "『$small』", "★彡 $small 彡★", "乂${wide}乂", "×͜× $small", "亗 $name 亗")
}

@Composable
private fun NickTool() {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    Field(name, "Ketik nickname") { name = it.take(20) }
    if (name.isNotBlank()) {
        styles(name).forEach { styled ->
            OutlinedButton({ copy(context, styled) }, Modifier.fillMaxWidth()) { Text(styled) }
        }
    }
}

private fun password(length: Int): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#%&*?"
    val random = SecureRandom()
    return String(CharArray(length) { chars[random.nextInt(chars.length)] })
}

@Composable
private fun PasswordTool() {
    val context = LocalContext.current
    var length by remember { mutableFloatStateOf(16f) }
    var value by remember { mutableStateOf(password(16)) }
    Text("Panjang: ${length.toInt()}", color = MaterialTheme.colorScheme.onBackground)
    Slider(length, { length = it; value = password(it.toInt()) }, valueRange = 8f..32f)
    Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
    Button({ value = password(length.toInt()) }, Modifier.fillMaxWidth()) { Text("Buat lagi") }
    FilledTonalButton({ copy(context, value) }, Modifier.fillMaxWidth()) { Text("Salin") }
}
