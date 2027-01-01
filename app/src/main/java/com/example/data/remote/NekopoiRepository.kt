package com.example.data.remote

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Port Kotlin dari nekopoi_scraper.js (Node, tanpa dependency).
 *
 * Hanya mengambil metadata publik dari halaman listing:
 * judul, URL, tanggal, seri, genre, deskripsi, thumbnail.
 * Mode detail juga mengekstrak server streaming (iframe embed)
 * dan daftar link unduh per kualitas.
 *
 * Catatan penting:
 * - Sebagian besar link unduh dibungkus shortener (ouo.io dkk),
 *   jadi di APK link itu dibuka manual di browser, TIDAK di-bypass
 *   otomatis di sini.
 * - Streaming di APK: ambil embed streampoi -> cari file .m3u8
 *   di halaman embed -> putar HLS itu langsung di ExoPlayer.
 *   Kalau embed bukan streampoi, tampilkan embed-nya lewat tombol
 *   "Buka di Browser" saja.
 * - Fitur ini 18+. UI (NekopoiScreen.kt) menampilkan gate 18+
 *   sebelum daftar dimuat.
 */
object NekopoiRepository {
    const val BASE = "https://nekopoi.care"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0 Safari/537.36"

    data class Item(
        val title: String,
        val url: String,
        val urlSlug: String?,
        val date: String?,
        val series: String?,
        val seriesUrl: String?,
        val genres: List<String>,
        val description: String?,
        val thumbnail: String?,
    )

    data class Stream(
        val server: String,
        val embedUrl: String,
        val host: String?,
    )

    data class DownloadLink(
        val host: String?,
        val url: String,
        val direct: Boolean,
    )

    data class DownloadGroup(
        val quality: String,
        val links: List<DownloadLink>,
    )

    data class Detail(
        val url: String,
        val title: String?,
        val genres: List<String>,
        val streams: List<Stream>,
        val downloads: List<DownloadGroup>,
    )

    // ---------- helpers (port decodeHtml / clean dari Node) ----------

    private val namedEntities = mapOf(
        "&amp;" to "&", "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"",
        "&#39;" to "'", "&apos;" to "'", "&nbsp;" to " ", "&hellip;" to "…",
        "&mdash;" to "—", "&ndash;" to "–", "&rsquo;" to "’", "&lsquo;" to "‘",
    )

    fun decodeHtml(s: String?): String {
        var out = s ?: ""
        // &#x..; dan &#..;
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) {
            it.groupValues[1].toIntOrNull(16)?.let { cp -> String(Character.toChars(cp)) } ?: it.value
        }
        out = Regex("&#(\\d+);").replace(out) {
            it.groupValues[1].toIntOrNull()?.let { cp -> String(Character.toChars(cp)) } ?: it.value
        }
        namedEntities.forEach { (k, v) -> out = out.replace(k, v) }
        return out
    }

    fun clean(s: String?): String =
        decodeHtml((s ?: "").replace(Regex("<[^>]+>"), ""))
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun slugOf(url: String): String? =
        url.trimEnd('/').split("/").lastOrNull()?.takeIf { it.isNotBlank() }

    // Thumbnail dibiarkan apa adanya: proxy publik yang dicoba untuk HTML
    // (AllOrigins/codetabs) ternyata diblokir Cloudflare situs ini
    // (522/521), jadi mem-proxy gambar malah bikin thumbnail selalu gagal.
    // Daftar & video tetap jalan tanpa thumbnail kalau provider memblokir;
    // dengan VPN thumbnail langsung muncul normal.

    // ---------- network ----------

    // Provider Indonesia (terlihat di screenshot: sertifikat CN=*.ioh.co.id
    // = Indosat/IOH) memblokir nekopoi.care lewat DNS: DNS ISP mengembalikan
    // IP halaman blokir, lalu TLS-nya gagal verifikasi hostname ("Hostname
    // nekopoi.care not verified ... DN: CN=*.ioh.co.id"). Itu BUKAN situs
    // down dan BUKAN bug UI — itu Internet Positif / Trust+.
    // Tanpa VPN, jalan yang paling bisa diandalkan adalah jangan pakai DNS
    // ISP: resolve IP asli lewat DNS-over-HTTPS (dns.google, tidak
    // diblokir), lalu sambung langsung ke IP Cloudflare itu dengan SNI
    // nekopoi.care — sertifikat yang diterima jadi sertifikat asli situs,
    // bukan sertifikat *.ioh.co.id. Proxy publik sudah dicoba dan tidak
    // bisa diandalkan: AllOrigins 522, codetabs 521, corsproxy.io sekarang
    // minta API key. Situs sendiri masih hidup (cek langsung: HTTP 200,
    // DoH mengembalikan 172.67.157.174 / 104.21.14.33).
    // Urutan: langsung dulu (paling cepat kalau pakai VPN / DNS pribadi),
    // kalau gagal karena sertifikat/DNS diblokir, otomatis coba DoH,
    // terakhir coba AllOrigins sebagai cadangan.
    private fun isBlockedError(e: Throwable): Boolean {
        val msg = (e.message ?: "") + " " + (e.cause?.message ?: "")
        // PENTING: di HP user, blokir Indosat sekarang BUKAN lagi sertifikat
        // *.ioh.co.id, melainkan IP blokir 103.173.75.28 yang di-blackhole:
        // koneksi ke sana timeout 30 detik ("failed to connect ...
        // after 30000ms"). Error itu HARUS dianggap blokir supaya fallback
        // DoH jalan — versi sebelumnya hanya mengenali error sertifikat,
        // jadi timeout ini langsung dilempar dan DoH tidak pernah dicoba.
        // Itulah kenapa Nekopoi "masih gitu" di screenshot 02:37 WIB.
        return msg.contains("not verified", ignoreCase = true) ||
            msg.contains("ioh.co.id", ignoreCase = true) ||
            msg.contains("certificate", ignoreCase = true) ||
            msg.contains("UnknownHost", ignoreCase = true) ||
            msg.contains("No address associated", ignoreCase = true) ||
            msg.contains("SSLHandshake", ignoreCase = true) ||
            msg.contains("Connection reset", ignoreCase = true) ||
            msg.contains("failed to connect", ignoreCase = true) ||
            msg.contains("timed out", ignoreCase = true) ||
            msg.contains("timeout", ignoreCase = true) ||
            msg.contains("SocketTimeout", ignoreCase = true) ||
            msg.contains("ConnectException", ignoreCase = true) ||
            msg.contains("No route to host", ignoreCase = true) ||
            msg.contains("Network is unreachable", ignoreCase = true) ||
            msg.contains("Unable to resolve host", ignoreCase = true)
    }

    // SSLSocketFactory yang memaksa SNI = hostname asli saat konek ke IP.
    // Tanpa ini, server Cloudflare tidak tahu vhost mana yang diminta dan
    // mengembalikan sertifikat default yang gagal verifikasi.
    private class SniSocketFactory(
        private val delegate: javax.net.ssl.SSLSocketFactory,
        private val sniHost: String,
    ) : javax.net.ssl.SSLSocketFactory() {
        private fun wrap(s: java.net.Socket): java.net.Socket {
            if (s is javax.net.ssl.SSLSocket) {
                val params = s.sslParameters
                params.serverNames = listOf(javax.net.ssl.SNIHostName(sniHost))
                s.sslParameters = params
            }
            return s
        }
        override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites
        override fun createSocket(): java.net.Socket = wrap(delegate.createSocket())
        override fun createSocket(host: String?, port: Int): java.net.Socket = wrap(delegate.createSocket(host, port))
        override fun createSocket(host: String?, port: Int, localHost: java.net.InetAddress?, localPort: Int): java.net.Socket =
            wrap(delegate.createSocket(host, port, localHost, localPort))
        override fun createSocket(host: java.net.InetAddress?, port: Int): java.net.Socket = wrap(delegate.createSocket(host, port))
        override fun createSocket(address: java.net.InetAddress?, port: Int, localAddress: java.net.InetAddress?, localPort: Int): java.net.Socket =
            wrap(delegate.createSocket(address, port, localAddress, localPort))
        override fun createSocket(s: java.net.Socket, host: String?, port: Int, autoClose: Boolean): java.net.Socket =
            wrap(delegate.createSocket(s, host, port, autoClose))
    }

    // Ambil IP asli host lewat DoH, lalu fetch URL itu lewat IP tersebut.
    private fun fetchViaDoh(url: String): String {
        val orig = URL(url)
        val host = orig.host
        val dohJson = fetchOnce("https://dns.google/resolve?name=$host&type=A")
        val ips = Regex(""""data"\s*:\s*"([0-9]+\.[0-9]+\.[0-9]+\.[0-9]+)"""")
            .findAll(dohJson).map { it.groupValues[1] }.distinct().toList()
        if (ips.isEmpty()) error("DoH tidak mengembalikan IP untuk $host")
        var last: Throwable? = null
        for (ip in ips) {
            try {
                val ipUrl = URL("https", ip, if (orig.port == -1) 443 else orig.port, orig.file)
                val conn = ipUrl.openConnection() as javax.net.ssl.HttpsURLConnection
                conn.connectTimeout = 30000
                conn.readTimeout = 30000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("User-Agent", UA)
                conn.setRequestProperty("Accept", "text/html,application/xhtml+xml")
                conn.setRequestProperty("Accept-Language", "id,en;q=0.8")
                conn.setRequestProperty("Host", host)
                conn.sslSocketFactory = SniSocketFactory(
                    javax.net.ssl.HttpsURLConnection.getDefaultSSLSocketFactory(), host
                )
                // Verifikasi sertifikat terhadap hostname ASLI, bukan IP.
                conn.hostnameVerifier = javax.net.ssl.HostnameVerifier { _, session ->
                    javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier().verify(host, session)
                }
                try {
                    val code = conn.responseCode
                    if (code in 300..399) {
                        val loc = conn.getHeaderField("Location") ?: error("Redirect tanpa Location")
                        // Redirect relatif -> kembalikan ke URL asli (bukan IP).
                        val next = URL(orig, loc).toString()
                        return fetchHtml(next)
                    }
                    if (code != 200) error("HTTP $code (via DoH IP $ip)")
                    return conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
                } finally {
                    conn.disconnect()
                }
            } catch (e: Throwable) {
                last = e
            }
        }
        throw last ?: IllegalStateException("DoH gagal untuk $host")
    }

    private fun fetchOnce(url: String, connectTimeoutMs: Int = 30000): String {
        var current = url
        repeat(4) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = 30000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept", "text/html,application/xhtml+xml")
            conn.setRequestProperty("Accept-Language", "id,en;q=0.8")
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: error("Redirect tanpa Location")
                    current = URL(URL(current), loc).toString()
                    return@repeat
                }
                if (code != 200) error("HTTP $code untuk $current")
                return conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            } finally {
                conn.disconnect()
            }
        }
        error("Terlalu banyak redirect untuk $url")
    }

    // Cadangan terakhir — pakai endpoint /get AllOrigins (bukan /raw).
    // /raw mengembalikan 522 untuk situs Cloudflare ini, tapi /get
    // mengembalikan HTTP 200 dengan JSON {"contents": "<html>..."}.
    // Ini penting kalau ISP juga memblokir lewat SNI (DPI): koneksi ke
    // allorigins.win tidak diblokir karena SNI-nya bukan nekopoi.care,
    // dan AllOrigins yang mengambil halaman itu dari servernya.
    private fun fetchViaProxy(url: String): String {
        val enc = URLEncoder.encode(url, "UTF-8")
        val json = fetchOnce("https://api.allorigins.win/get?url=$enc")
        val html = try {
            org.json.JSONObject(json).optString("contents", "")
        } catch (_: Exception) {
            ""
        }
        if (html.contains("nk-post-card", ignoreCase = true) ||
            html.contains("nk-search-item", ignoreCase = true) ||
            html.contains("nekopoi", ignoreCase = true)
        ) return html
        error("Proxy mengembalikan halaman yang bukan Nekopoi")
    }

    fun fetchHtml(url: String): String {
        // Urutan BARU: DoH DULUAN, baru langsung, terakhir proxy.
        // Alasan: kalau DNS ISP memblokir, koneksi langsung ke IP blokir
        // (103.173.75.28) akan timeout 30 detik dulu sebelum DoH dicoba —
        // user menunggu lama dan akhirnya gagal. DoH hanya menambah satu
        // request cepat ke dns.google, dan tetap jalan baik pakai VPN
        // maupun tidak (IP Cloudflare yang dikembalikan itu IP asli).
        // Kalau dns.google gagal, langsung dicoba sebagai cadangan.
        var lastError: Throwable? = null
        try {
            return fetchViaDoh(url)
        } catch (e: Throwable) {
            lastError = e
        }
        try {
            return fetchOnce(url, connectTimeoutMs = 15000)
        } catch (e: Throwable) {
            if (!isBlockedError(e) && lastError == null) throw e
            lastError = e
        }
        try {
            return fetchViaProxy(url)
        } catch (_: Throwable) {
            // lanjut ke error akhir di bawah
        }
        throw IllegalStateException(
            "nekopoi.care diblokir provider (Indosat/IOH). " +
                "APK sudah coba DNS-over-HTTPS, koneksi langsung, dan proxy, tetap gagal. " +
                "Aktifkan VPN / DNS pribadi (1.1.1.1), lalu coba lagi. " +
                "Error asli: ${lastError?.message}"
        )
    }

    fun buildUrl(query: String?, category: String?): String = when {
        !query.isNullOrBlank() -> "$BASE/?s=${URLEncoder.encode(query, "UTF-8")}"
        !category.isNullOrBlank() -> "$BASE/category/${URLEncoder.encode(category, "UTF-8")}/"
        else -> "$BASE/"
    }

    fun pageUrl(url: String, page: Int): String {
        if (page <= 1) return url
        return if (url.contains("?")) "$url&paged=$page"
        else "${url.trimEnd('/')}/page/$page/"
    }

    fun list(query: String?, category: String?, page: Int = 1): List<Item> {
        val html = fetchHtml(pageUrl(buildUrl(query, category), page))
        return parsePage(html)
    }

    fun detail(postUrl: String): Detail {
        val html = fetchHtml(postUrl)
        return parseDetail(html).copy(url = postUrl)
    }

    // Fetch halaman embed (host video) — lebih ringan dari fetchHtml:
    // langsung 10 detik, lalu DoH kalau diblokir, TANPA proxy (proxy
    // publik gagal untuk host video ini: AllOrigins 500/522, Cloudflare).
    private fun fetchEmbedHtml(url: String): String {
        return try {
            fetchOnce(url, connectTimeoutMs = 10000)
        } catch (e: Throwable) {
            if (!isBlockedError(e)) throw e
            fetchViaDoh(url)
        }
    }

    // Pola .m3u8 di halaman embed, dari yang paling spesifik ke umum.
    // Host yang dipakai Nekopoi berubah-ubah (dulu streampoi.com, sekarang
    // stmpoi.com — sudah NXDOMAIN / mati — dan playmogo.com), jadi TIDAK
    // boleh ada filter nama host di sini: coba semua embed apa adanya.
    private val m3u8Patterns = listOf(
        Regex("""file:\s*"(https:[^"]+\.m3u8[^"]*)""""),
        Regex("""file:\s*'(https:[^']+\.m3u8[^']*)'"""),
        Regex("""sources\s*:\s*\[\s*\{\s*file\s*:\s*"(https:[^"]+)"""),
        Regex("""<source[^>]+src="(https:[^"]+\.m3u8[^"]*)""""),
        Regex("""(https://[^\s"'\\]+\.m3u8[^\s"'\\]*)"""),
    )

    /** Ambil URL .m3u8 dari halaman embed server mana pun.
     *  Null kalau tidak ketemu (mis. host mati, atau Cloudflare challenge
     *  seperti playmogo.com yang menolak fetch tanpa browser) — dalam
     *  kasus itu layar memakai WebView dalam aplikasi sebagai gantinya. */
    fun resolveM3u8(embedUrl: String): String? {
        return try {
            val html = fetchEmbedHtml(embedUrl)
            for (re in m3u8Patterns) {
                val m = re.find(html) ?: continue
                val url = decodeHtml(m.groupValues[1])
                if (url.contains(".m3u8")) return url
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    // ---------- parser: kartu homepage ----------

    private val thumbInlineRe = Regex("""url\('?([^)']+)'?\)""")
    private val linkRe = Regex("""<h2>\s*<a href="([^"]+)">([\s\S]*?)</a>\s*</h2>""")
    private val seriesRe = Regex("""<span>\s*<a href="([^"]+)">([\s\S]*?)</a>\s*</span>""")
    private val dateRe =
        Regex("""dashicons-calendar-alt[\s\S]{0,120}?</span>\s*([^<]+?)\s*</span>""")

    fun parseCards(html: String): List<Item> {
        val cards = mutableListOf<Item>()
        val mark = """<div class="nk-post-card""""
        var pos = 0
        while (true) {
            pos = html.indexOf(mark, pos)
            if (pos == -1) break
            // cari div penutup yang matching (hitung kedalaman)
            var depth = 0
            var end = html.length
            val divRe = Regex("""<div\b|</div>""")
            var foundEnd = false
            for (m in divRe.findAll(html, pos)) {
                if (m.value == "<div") depth++ else if (--depth == 0) {
                    end = m.range.last + 1
                    foundEnd = true
                    break
                }
            }
            if (!foundEnd) break
            val block = html.substring(pos, end)
            pos = end

            val link = linkRe.find(block) ?: continue
            val thumb = thumbInlineRe.find(block)
            val series = seriesRe.find(block)
            val date = dateRe.find(block)
            cards.add(
                Item(
                    title = clean(link.groupValues[2]),
                    url = link.groupValues[1],
                    urlSlug = slugOf(link.groupValues[1]),
                    date = date?.let { clean(it.groupValues[1]) },
                    series = series?.let { clean(it.groupValues[2]) },
                    seriesUrl = series?.groupValues?.get(1),
                    genres = emptyList(),
                    description = null,
                    thumbnail = thumb?.let { decodeHtml(it.groupValues[1]) },
                )
            )
        }
        return cards
    }

    // ---------- parser: pencarian / kategori ----------

    private val searchRe = Regex(
        """<a href="([^"]+)"[^>]*class="nk-search-item"[\s\S]*?background-image:\s*url\('?([^)']+)'?\)[\s\S]*?<h2>([\s\S]*?)</h2>([\s\S]*?)<p class="nk-search-desc">([\s\S]*?)</p>"""
    )
    private val genresRe = Regex("""<span class="nk-search-genres">([\s\S]*?)</span>""")

    fun parseSearch(html: String): List<Item> {
        val items = mutableListOf<Item>()
        for (m in searchRe.findAll(html)) {
            val (url, thumb, title, mid, desc) = m.destructured
            val gm = genresRe.find(mid)
            val genresRaw = gm?.let { clean(it.groupValues[1]) } ?: ""
            items.add(
                Item(
                    title = clean(title),
                    url = url,
                    urlSlug = slugOf(url),
                    date = null,
                    series = null,
                    seriesUrl = null,
                    genres = genresRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    description = clean(desc),
                    thumbnail = decodeHtml(thumb),
                )
            )
        }
        return items
    }

    fun parsePage(html: String): List<Item> {
        val cards = parseCards(html)
        return if (cards.isNotEmpty()) cards else parseSearch(html)
    }

    // ---------- parser: halaman detail ----------

    private val shortenerHintRe =
        Regex("""ouo\.io|adf\.ly|shorte\.st|exe\.io|linkvertise|bit\.ly|safelink|adduin|cpm|shortner|shortener""", RegexOption.IGNORE_CASE)

    private fun isShortened(url: String): Boolean {
        return try {
            val host = URL(url).host
            shortenerHintRe.containsMatchIn(host) || shortenerHintRe.containsMatchIn(url)
        } catch (_: Exception) {
            shortenerHintRe.containsMatchIn(url)
        }
    }

    private val streamFrameRe =
        Regex("""<div id="nk-stream-\d+"[^>]*>\s*<iframe[^>]+src="([^"]+)"""")
    private val streamTabRe = Regex("""<a href="#(nk-stream-\d+)">([^<]+)</a>""")
    private val dlRowRe =
        Regex("""nk-download-name">([\s\S]*?)</div><div class="nk-download-links">([\s\S]*?)</p>""")
    private val anchorRe = Regex("""<a href="([^"]+)"[^>]*>([\s\S]*?)</a>""")
    private val genreLinkRe = Regex("""<a href="[^"]*/genres/[^"]*"[^>]*>([\s\S]*?)</a>""")
    private val genreTextRe = Regex("""Genre\s*:</strong>([^<]+)<""")

    fun parseDetail(html: String): Detail {
        val titleM = Regex("""<h1>([\s\S]*?)</h1>""").find(html)

        val frames = streamFrameRe.findAll(html).map { decodeHtml(it.groupValues[1]) }.toList()
        val tabs = streamTabRe.findAll(html).map { clean(it.groupValues[2]) }.toList()
        val streams = frames.mapIndexed { i, src ->
            Stream(
                server = tabs.getOrNull(i) ?: "Server ${i + 1}",
                embedUrl = src,
                host = runCatching { URL(src).host }.getOrNull(),
            )
        }

        val downloads = mutableListOf<DownloadGroup>()
        for (dm in dlRowRe.findAll(html)) {
            val links = anchorRe.findAll(dm.groupValues[2]).map {
                val url = decodeHtml(it.groupValues[1])
                DownloadLink(
                    host = clean(it.groupValues[2]).ifBlank { null },
                    url = url,
                    direct = !isShortened(url),
                )
            }.toList()
            if (links.isNotEmpty()) downloads.add(DownloadGroup(clean(dm.groupValues[1]), links))
        }

        val genres = mutableListOf<String>()
        for (gm in genreLinkRe.findAll(html)) {
            val g = clean(gm.groupValues[1])
            if (g.isNotEmpty() && g !in genres) genres.add(g)
        }
        genreTextRe.find(html)?.groupValues?.get(1)?.split(",")?.forEach { raw ->
            val name = clean(raw)
            if (name.isNotEmpty() && name !in genres) genres.add(name)
        }

        return Detail(
            url = "",
            title = titleM?.let { clean(it.groupValues[1]) },
            genres = genres,
            streams = streams,
            downloads = downloads,
        )
    }
}
