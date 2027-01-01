package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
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
import com.example.vpn.DnsVpnController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Nekopoi — kategori baru di Tools.
 *
 * Alur:
 *  1. List homepage / ?s=<query> / /category/<cat>/ + paginasi
 *  2. Klik item -> detail dimuat, lalu video OTOMATIS diputar tanpa
 *     milih server dulu:
 *     a. Coba semua server secara paralel, ekstrak .m3u8 dari halaman
 *        embed-nya (host apa pun: streampoi, stmpoi, playmogo, dll).
 *        Ketemu -> putar langsung di ExoPlayer (HLS).
 *     b. Kalau tidak ada satu pun .m3u8 yang bisa diekstrak (mis.
 *        playmogo.com menolak fetch karena Cloudflare challenge, atau
 *        host-nya sudah mati seperti stmpoi.com yang NXDOMAIN), video
 *        tetap diputar DI DALAM APK lewat WebView yang menampilkan
 *        embed server pertama — pengguna tinggal tap play di pemutar
 *        embed-nya, tanpa keluar ke browser.
 *     c. Chip Server 1/2/3 di bawah pemutar untuk ganti server kalau
 *        yang aktif macet / tidak bisa diputar.
 *  3. Unduh: link di situs ini kebanyakan dibungkus shortener, jadi
 *     dibuka manual di browser — TIDAK di-bypass otomatis di APK.
 *  4. Tombol VPN Anti-Blokir (on/off) di atas daftar: sebuah VpnService
 *     yang hanya mengalihkan DNS sistem ke AdGuard DNS lewat DoH —
 *     cukup untuk melewati blokir DNS Indosat, tanpa server VPN
 *     beneran (lihat DnsVpnService.kt). Nyalakan kalau daftar gagal
 *     dimuat. AdGuard DNS punya blokir iklan/tracker server-side
 *     (jauh lebih besar dari daftar lokal), jadi iklan berkurang
 *     jauh lebih banyak daripada waktu DNS-nya masih 1.1.1.1.
 *     Saat VPN dinyalakan, Ad Blocker (DNS) lokal ikut nyala otomatis:
 *     query DNS ke domain iklan/tracker dijawab NXDOMAIN, jadi banner
 *     dan popup iklan tidak sempat dimuat. Bisa dimatikan sendiri dari
 *     kartu VPN tanpa mematikan VPN-nya.
 *  5. Pemutar WebView anti-redirect: kalau halaman embed mencoba
 *     pindah ke situs lain (iklan/popup yang mengubah halaman utama),
 *     navigasi itu diblokir dan WebView otomatis balik ke halaman
 *     video-nya. Jendela popup (window.open) juga dimatikan.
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
    var webEmbedUrl by remember { mutableStateOf<String?>(null) }
    var webServer by remember { mutableStateOf<String?>(null) }

    // ---------- tombol VPN Anti-Blokir ----------
    val vpnOn by DnsVpnController.isRunning.collectAsState()
    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            DnsVpnController.start(context)
        }
    }
    fun setVpn(on: Boolean) {
        if (on) {
            // Minta izin sistem sekali (dialog "izinkan VPN?") kalau belum.
            val prepare = VpnService.prepare(context)
            if (prepare == null) {
                DnsVpnController.start(context)
            } else {
                vpnLauncher.launch(prepare)
            }
        } else {
            DnsVpnController.stop(context)
        }
    }

    fun loadList(resetPage: Boolean = false) {
        if (resetPage) page = 1
        busy = true
        status = "Memuat..."
        items.clear()
        selected = null
        detail = null
        m3u8Url = null
        playingServer = null
        webEmbedUrl = null
        webServer = null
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
                status = "Gagal: ${it.message}. Kalau pakai Indosat/IOH, situs ini diblokir provider — APK sudah coba DoH, koneksi langsung, dan proxy, kalau tetap gagal aktifkan VPN / DNS pribadi (AdGuard) lalu tap Muat Daftar lagi."
            }
            busy = false
        }
    }

    // Putar otomatis: coba semua server paralel, .m3u8 pertama yang
    // ketemu langsung diputar di ExoPlayer. Kalau tidak ada yang ketemu,
    // tampilkan embed server pertama di WebView dalam aplikasi.
    fun autoPlay(d: NekopoiRepository.Detail) {
        val streams = d.streams
        if (streams.isEmpty()) {
            status = "Tidak ada server stream di post ini."
            return
        }
        m3u8Url = null
        webEmbedUrl = null
        playingServer = null
        webServer = null
        status = "Mencari server yang bisa diputar langsung..."
        scope.launch {
            val jobs = streams.map { stream ->
                async(Dispatchers.IO) {
                    stream to NekopoiRepository.resolveM3u8(stream.embedUrl)
                }
            }
            var found: Pair<NekopoiRepository.Stream, String>? = null
            for (job in jobs) {
                val (stream, url) = runCatching { job.await() }.getOrNull() ?: continue
                if (!url.isNullOrBlank()) {
                    found = stream to url
                    jobs.forEach { it.cancel() }
                    break
                }
            }
            if (found != null) {
                playingServer = found.first.server
                m3u8Url = found.second
                status = "Memutar otomatis via ${found.first.server} (HLS)."
            } else {
                val first = streams.first()
                webServer = first.server
                webEmbedUrl = first.embedUrl
                status = "Memutar di pemutar dalam aplikasi (${first.server}) — tap play di videonya. " +
                    "Kalau macet, ganti server di bawah."
            }
        }
    }

    fun openDetail(item: NekopoiRepository.Item) {
        selected = item
        detail = null
        m3u8Url = null
        playingServer = null
        webEmbedUrl = null
        webServer = null
        status = "Memuat detail..."
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { NekopoiRepository.detail(item.url) }
            }.onSuccess {
                detail = it
                if (it.streams.isEmpty()) {
                    status = "Tidak ada server stream di post ini."
                } else {
                    autoPlay(it)
                }
            }.onFailure {
                status = "Gagal memuat detail: ${it.message}"
            }
        }
    }

    // Ganti server dari chip: coba .m3u8 dulu, kalau gagal tampilkan
    // embed-nya di WebView dalam aplikasi.
    fun switchServer(stream: NekopoiRepository.Stream) {
        m3u8Url = null
        webEmbedUrl = null
        playingServer = null
        webServer = null
        status = "Mencoba ${stream.server} (${stream.host ?: ""})..."
        scope.launch {
            val url = withContext(Dispatchers.IO) { NekopoiRepository.resolveM3u8(stream.embedUrl) }
            if (!url.isNullOrBlank()) {
                playingServer = stream.server
                m3u8Url = url
                status = "Memutar via ${stream.server} (HLS)."
            } else {
                webServer = stream.server
                webEmbedUrl = stream.embedUrl
                status = "Memutar di pemutar dalam aplikasi (${stream.server}) — tap play di videonya."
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

    fun closeDetail() {
        selected = null
        detail = null
        m3u8Url = null
        playingServer = null
        webEmbedUrl = null
        webServer = null
    }

    // ---------- tampilan detail ----------
    val sel = selected
    if (sel != null) {
        OutlinedButton({ closeDetail() }, Modifier.fillMaxWidth()) {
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

        // Pemutar: ExoPlayer kalau .m3u8 ketemu, kalau tidak WebView
        // yang menampilkan embed server-nya — tetap di dalam APK.
        val videoUrl = m3u8Url
        val embedUrl = webEmbedUrl
        if (videoUrl != null) {
            Text("Memutar: ${playingServer ?: ""}", style = MaterialTheme.typography.bodySmall)
            NekopoiPlayer(videoUrl)
        } else if (embedUrl != null) {
            Text("Memutar: ${webServer ?: ""} (pemutar dalam aplikasi)", style = MaterialTheme.typography.bodySmall)
            NekopoiWebPlayer(embedUrl)
        } else if (detail != null) {
            Text("Mencari server yang bisa diputar...", style = MaterialTheme.typography.bodySmall)
        }

        // Ganti server — chip kecil, bukan tombol "Putar" lagi, karena
        // video sudah diputar otomatis.
        val streams = detail?.streams.orEmpty()
        if (streams.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Ganti server (kalau yang aktif macet):", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                streams.forEach { stream ->
                    val active = stream.server == playingServer || stream.server == webServer
                    FilterChip(
                        selected = active,
                        onClick = { switchServer(stream) },
                        label = { Text(stream.server) },
                    )
                }
            }
            OutlinedButton(
                onClick = { (webEmbedUrl ?: streams.firstOrNull()?.embedUrl)?.let { openInBrowser(it) } },
            ) { Text("Buka di Browser (cadangan)") }
        } else if (detail != null) {
            Text("Belum ada server di post ini.", style = MaterialTheme.typography.bodySmall)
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
    // Tombol on/off VPN Anti-Blokir — nyalakan kalau daftar gagal
    // dimuat karena diblokir provider. Ad Blocker ikut nyala otomatis
    // saat VPN dinyalakan (bisa dimatikan sendiri di bawah).
    val adBlockOn by DnsVpnController.isAdBlockOn.collectAsState()
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("VPN Anti-Blokir", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (vpnOn) "Aktif — DNS AdGuard, Nekopoi harusnya kebuka + iklan diblokir. Matikan lagi kalau sudah selesai."
                        else "Nyalakan kalau Nekopoi diblokir Indosat. DNS dialihkan ke AdGuard DNS (bukan VPN full, tanpa server) — sekalian blokir iklan.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = vpnOn, onCheckedChange = { setVpn(it) })
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Blokir Iklan (DNS)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (!vpnOn) "Otomatis aktif saat VPN dinyalakan (ditambah blokir server-side AdGuard)."
                        else if (adBlockOn) "Aktif — domain iklan/tracker dijawab NXDOMAIN + diblokir server-side AdGuard."
                        else "Mati — iklan dari domain iklan/tracker bisa tampil lagi (blokir server-side AdGuard tetap jalan).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = adBlockOn,
                    onCheckedChange = { DnsVpnController.setAdBlock(it) },
                    enabled = vpnOn,
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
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

/** Player HLS (ExoPlayer / Media3) — dipakai untuk .m3u8 dari embed. */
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

/**
 * Pemutar embed di dalam aplikasi (WebView) — dipakai kalau .m3u8 tidak
 * bisa diekstrak dari halaman embed (mis. playmogo.com yang menolak
 * fetch karena Cloudflare, atau host yang sudah mati).
 * WebView adalah browser sungguhan, jadi pemutar embed-nya jalan normal
 * di sini, lengkap dengan tombol fullscreen.
 *
 * Anti-redirect: embed video sering disisipi iklan yang mencoba
 * memindahkan halaman utama ke situs lain (atau membuka popup).
 * - Navigasi frame utama ke host selain host embed diblokir dan
 *   WebView otomatis balik ke halaman video-nya.
 * - Popup (window.open) dimatikan (setSupportMultipleWindows(false)).
 * Redirect server (3xx) dan resource video (CDN, .m3u8, segmen) TIDAK
 * kena aturan ini — yang dicegat hanya navigasi halaman utama yang
 * dipicu klik/JS iklan.
 */
@Composable
private fun NekopoiWebPlayer(embedUrl: String) {
    val context = LocalContext.current
    val allowedHost = remember(embedUrl) { Uri.parse(embedUrl).host }
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.setSupportMultipleWindows(false)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        // Hanya cegat navigasi frame utama. Sub-frame /
                        // resource (video, CDN) tidak lewat sini.
                        if (!request.isForMainFrame) return false
                        val host = request.url.host ?: return false
                        if (host == allowedHost) return false
                        // Iklan / redirect nakal: blokir, balik ke video.
                        Toast.makeText(
                            context,
                            "Iklan diblokir — kembali ke video",
                            Toast.LENGTH_SHORT,
                        ).show()
                        view.loadUrl(embedUrl)
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    private var customView: View? = null
                    private var customViewCallback: CustomViewCallback? = null
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        if (customView != null) {
                            callback.onCustomViewHidden()
                            return
                        }
                        customView = view
                        customViewCallback = callback
                        val activity = context as? android.app.Activity ?: return
                        val decor = activity.window.decorView as FrameLayout
                        decor.addView(
                            view,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT,
                            ),
                        )
                    }
                    override fun onHideCustomView() {
                        val activity = context as? android.app.Activity ?: return
                        customView?.let { (activity.window.decorView as FrameLayout).removeView(it) }
                        customView = null
                        customViewCallback?.onCustomViewHidden()
                        customViewCallback = null
                    }
                }
                loadUrl(embedUrl)
            }
        },
        update = { webView ->
            if (webView.url != embedUrl) webView.loadUrl(embedUrl)
        },
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
    )
}
