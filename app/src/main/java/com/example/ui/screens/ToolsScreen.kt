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

private val categories = listOf("Mobile Legends", "Downloader", "Alight Motion", "Lainnya")

private val tools = listOf(
    Tool("search", "Mobile Legends", "Cek Pemain & Skin", "Cari nickname dan lihat koleksi skin MLBB", Icons.Rounded.Search),
    Tool("winrate", "Mobile Legends", "Kalkulator Win Rate", "Hitung win streak untuk mencapai target WR", Icons.Rounded.Calculate),
    Tool("nick", "Mobile Legends", "Nama Keren", "Ubah nickname jadi gaya unik", Icons.Rounded.TextFields),
    Tool("tiktok", "Downloader", "TikTok Downloader", "Unduh video tanpa watermark atau audionya", Icons.Rounded.Download),
    Tool("am", "Alight Motion", "Edit Preset", "Impor link / XML preset, ganti foto, teks, lagu, lalu export", Icons.Rounded.Movie),
    Tool("pass", "Lainnya", "Generator Password", "Buat password acak yang kuat", Icons.Rounded.Password),
)

private fun openPresetEditor(context: Context) {
    if (Build.VERSION.SDK_INT < 26 || "arm64-v8a" !in Build.SUPPORTED_ABIS) {
        Toast.makeText(context, "Butuh HP 64-bit dengan Android 8 ke atas", Toast.LENGTH_LONG).show()
        return
    }
    context.startActivity(Intent(context, com.amstudio.app.MainActivity::class.java))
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
            "tiktok" -> TikTokTool()
            "winrate" -> WinRateTool()
            "nick" -> NickTool()
            "pass" -> PasswordTool()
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
