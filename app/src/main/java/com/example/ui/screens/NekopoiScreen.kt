package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.remote.NekopoiRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Nekopoi — kategori baru di Tools.
 *
 * Alur (sama seperti nekopoi_scraper.js):
 *  1. List homepage / ?s=<query> / /category/<cat>/ + paginasi
 *  2. Klik item -> detail: server stream (iframe streampoi) + link unduh
 *  3. Putar: embed streampoi -> ekstrak .m3u8 -> ExoPlayer (HLS) langsung di APK.
 *     Kalau embed bukan streampoi / m3u8 tidak ketemu, tawarkan "Buka Embed di Browser".
 *  4. Unduh: link di situs ini kebanyakan dibungkus shortener, jadi dibuka
 *     manual di browser — TIDAK di-bypass otomatis di APK.
 *
 * 18+ only: gate ditampilkan dulu, state disimpan per-sesi (rememberSaveable).
 * Thumbnail dimuat via Coil (sudah dipakai proyek ini).
 */
@Composable
fun NekopoiTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var adultConfirmed by rememberSaveable { mutableStateOf(false) }
    if (!adultConfirmed) {
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Konten 18+ — Nekopoi", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Kategori ini berisi konten dewasa (hentai). Hanya untuk pengguna berusia 18 tahun ke atas. " +
                        "Pastikan kamu mematuhi hukum yang berlaku di wilayahmu.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button({ adultConfirmed = true }, Modifier.fillMaxWidth()) { Text("Saya 18+ — Lanjutkan") }
                OutlinedButton({ ToolsNav.open = null }, Modifier.fillMaxWidth()) { Text("Kembali") }
            }
        }
        return
    }

    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(1) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ketuk \"Muat Daftar\" untuk melihat rilisan terbaru.") }
    val items = remember { mutableStateListOf<NekopoiRepository.Item>() }
    var selected by remember { mutableStateOf<NekopoiRepository.Item?>(null) }
    var detail by remember { mutableStateOf<NekopoiRepository.Detail?>(null) }
    var m3u8Url by remember { mutableStateOf<String?>(null) }
    var playingServer by remember { mutableStateOf<String?>(null) }

    fun loadList(resetPage: Boolean = false) {
        if (resetPage) page = 1
        busy = true
        status = "Memuat..."
        items.clear()
        selected = null
        detail = null
        m3u8Url = null
        playingServer = null
        val q = query.trim().ifBlank { null }
        val c = category.trim().ifBlank { null }
        val p = page
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { NekopoiRepository.list(q, c, p) }
            }.onSuccess { list ->
                items.addAll(list)
                status = if (list.isEmpty()) "Tidak ada hasil. Coba kata kunci / kategori lain."
                else "${list.size} item — halaman $p"
            }.onFailure {
                status = "Gagal: ${it.message}. Kalau pakai Indosat/IOH, situs ini diblokir provider — APK sudah coba DoH, koneksi langsung, dan proxy, kalau tetap gagal aktifkan VPN / DNS pribadi (1.1.1.1) lalu tap Muat Daftar lagi."
            }
            busy = false
        }
    }

    fun openDetail(item: NekopoiRepository.Item) {
        selected = item
        detail = null
        m3u8Url = null
        playingServer = null
        status = "Memuat detail..."
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { NekopoiRepository.detail(item.url) }
            }.onSuccess {
                detail = it
                status = if (it.streams.isEmpty()) "Tidak ada server stream di post ini."
                else "${it.streams.size} server stream tersedia."
            }.onFailure {
                status = "Gagal memuat detail: ${it.message}"
            }
        }
    }

    fun playStream(stream: NekopoiRepository.Stream) {
        playingServer = stream.server
        m3u8Url = null
        status = "Mengambil link video dari ${stream.host ?: stream.server}..."
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { NekopoiRepository.resolveM3u8(stream.embedUrl) }
            }.onSuccess { url ->
                if (url.isNullOrBlank()) {
                    status = "Server ini (${stream.host}) tidak bisa diputar langsung di APK. " +
                        "Coba server lain, atau buka embed di browser."
                    playingServer = null
                } else {
                    m3u8Url = url
                    status = "Memutar via ${stream.server} (HLS)."
                }
            }.onFailure {
                status = "Gagal mengambil video: ${it.message}"
                playingServer = null
            }
        }
    }

    fun openInBrowser(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, "Tidak bisa membuka link", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- tampilan detail ----------
    val sel = selected
    if (sel != null) {
        OutlinedButton({ selected = null; detail = null; m3u8Url = null; playingServer = null }, Modifier.fillMaxWidth()) {
            Text("← Kembali ke Daftar")
        }
        Text(sel.title, style = MaterialTheme.typography.titleMedium)
        if (!sel.thumbnail.isNullOrBlank()) {
            AsyncImage(
                model = sel.thumbnail,
                contentDescription = sel.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
        }
        detail?.let { d ->
            if (d.genres.isNotEmpty()) Text("Genre: ${d.genres.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))

        // Player HLS langsung di APK
        val videoUrl = m3u8Url
        if (videoUrl != null) {
            Text("Memutar: ${playingServer ?: ""}", style = MaterialTheme.typography.bodySmall)
            NekopoiPlayer(videoUrl)
        }

        Text("Server Streaming:", style = MaterialTheme.typography.titleSmall)
        val streams = detail?.streams.orEmpty()
        if (streams.isEmpty()) {
            Text("Belum ada server. ${if (detail == null) "Memuat..." else ""}", style = MaterialTheme.typography.bodySmall)
        } else {
            streams.forEach { stream ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { playStream(stream) },
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                    ) { Text("Putar ${stream.server}") }
                    OutlinedButton(onClick = { openInBrowser(stream.embedUrl) }) { Text("Browser") }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("Unduh (per kualitas):", style = MaterialTheme.typography.titleSmall)
        Text(
            "Link unduh di situs ini kebanyakan dibungkus shortener — dibuka manual di browser.",
            style = MaterialTheme.typography.bodySmall,
        )
        detail?.downloads?.forEach { group ->
            Text(group.quality, style = MaterialTheme.typography.bodyMedium)
            group.links.forEach { link ->
                OutlinedButton(
                    onClick = { openInBrowser(link.url) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("${link.host ?: "Link"}${if (link.direct) "" else " (shortener)"}") }
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
        return
    }

    // ---------- tampilan daftar ----------
    Input(query, "Cari judul (kosongkan = beranda)") { query = it }
    Input(category, "Kategori, mis. hentai (opsional)") { category = it }
    Button(
        onClick = { loadList(resetPage = true) },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (busy) "Memuat..." else "Muat Daftar") }

    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { if (page > 1) { page--; loadList() } },
            enabled = !busy && page > 1,
            modifier = Modifier.weight(1f),
        ) { Text("← Sebelumnya") }
        OutlinedButton(
            onClick = { page++; loadList() },
            enabled = !busy && items.isNotEmpty(),
            modifier = Modifier.weight(1f),
        ) { Text("Berikutnya →") }
    }
    Text("Halaman $page", style = MaterialTheme.typography.bodySmall)

    items.forEach { item ->
        Card(
            modifier = Modifier.fillMaxWidth().clickable { openDetail(item) },
            shape = MaterialTheme.shapes.large,
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!item.thumbnail.isNullOrBlank()) {
                    AsyncImage(
                        model = item.thumbnail,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    )
                }
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                val meta = listOfNotNull(
                    item.date,
                    item.series?.let { "Seri: $it" },
                    item.genres.takeIf { it.isNotEmpty() }?.joinToString(", "),
                ).joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                item.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                }
                FilledTonalButton({ openDetail(item) }, Modifier.fillMaxWidth()) { Text("Lihat & Putar") }
            }
        }
    }
}

/** Player HLS (ExoPlayer / Media3) — dipakai untuk .m3u8 dari streampoi. */
@Composable
private fun NekopoiPlayer(m3u8Url: String) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(m3u8Url))
            prepare()
            playWhenReady = true
        }
    }
    // Ganti sumber kalau URL berubah (server lain dipilih)
    androidx.compose.runtime.LaunchedEffect(m3u8Url) {
        if (player.currentMediaItem?.localConfiguration?.uri.toString() != m3u8Url) {
            player.setMediaItem(MediaItem.fromUri(m3u8Url))
            player.prepare()
            player.play()
        }
    }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                useController = true
            }
        },
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
    )
}
