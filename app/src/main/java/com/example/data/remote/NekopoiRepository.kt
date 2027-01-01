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

    // ---------- network ----------

    fun fetchHtml(url: String): String {
        var current = url
        repeat(4) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.connectTimeout = 30000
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

    /** Ambil URL .m3u8 dari halaman embed streampoi. Null kalau tidak ketemu / bukan streampoi. */
    fun resolveM3u8(embedUrl: String): String? {
        if (!embedUrl.contains("streampoi.com", ignoreCase = true)) return null
        val html = fetchHtml(embedUrl)
        val m = Regex("""file:\s*"(https:[^"]+\.m3u8[^"]*)"""").find(html)
            ?: return null
        return decodeHtml(m.groupValues[1])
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
