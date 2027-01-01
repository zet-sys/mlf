package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import android.content.pm.ServiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Tombol VPN Anti-Blokir untuk Nekopoi.
 *
 * Jujur dulu: ini BUKAN VPN full kayak 1.1.1.1 WARP — VPN full butuh
 * server sendiri buat meneruskan semua trafik, dan kita tidak punya
 * server itu. Ini "VPN DNS": sebuah VpnService yang HANYA mengalihkan
 * query DNS sistem ke AdGuard DNS lewat DNS-over-HTTPS (jalur aman).
 *
 * Kenapa AdGuard DNS (dns.adguard-dns.com, 94.140.14.14): dua alasan
 * sekaligus. Pertama, blokir Indosat/IOH terhadap nekopoi.care adalah
 * blokir DNS — DNS ISP mengembalikan IP halaman blokir (103.173.75.28 /
 * sertifikat *.ioh.co.id). Kalau DNS-nya dijawab AdGuard, alamat yang
 * didapat adalah IP Cloudflare asli situs itu, sertifikatnya benar,
 * dan situs langsung kebuka — tanpa perlu VPN beneran, tanpa server,
 * tanpa akun, dan trafik video tetap langsung (tidak lewat perantara).
 * Kedua, AdGuard DNS punya blokir iklan/tracker SERVER-SIDE (daftar
 * blokir mereka jauh lebih besar dari daftar lokal ~50 domain di
 * AdBlockList) — jadi iklan berkurang jauh lebih banyak daripada
 * waktu DNS-nya masih 1.1.1.1 + daftar lokal saja. Daftar lokal tetap
 * dipertahankan sebagai lapis kedua.
 *
 * Cara kerja:
 *  - VpnService hanya menambahkan route /32 untuk 94.140.14.14 dan
 *    94.140.15.15 (server DNS AdGuard), BUKAN 0.0.0.0/0 — jadi HANYA
 *    paket DNS yang masuk ke tunnel; trafik lain (termasuk video)
 *    tetap langsung.
 *  - Sistem mengirim query DNS (UDP port 53) ke AdGuard lewat tunnel.
 *    Service membaca paket itu, meneruskan isi DNS-nya lewat DoH
 *    (HTTPS POST ke dns.adguard-dns.com, IP-nya di-hardcode
 *    94.140.14.14/94.140.15.15 supaya tidak ada lookup yang muter
 *    balik ke tunnel; kalau AdGuard gagal, cadangan dns.google),
 *    lalu menulis jawaban DNS-nya kembali ke tunnel.
 *  - Kalau ISP juga mencegat port 53, DoH tetap lolos karena jalurnya
 *    HTTPS biasa ke 94.140.14.14:443.
 *
 * Batasan: kalau provider memblokir juga lewat SNI (DPI yang membaca
 * nama situs di TLS ClientHello), DNS saja tidak cukup dan tetap perlu
 * VPN beneran / 1.1.1.1 WARP. Sejauh bukti yang ada (sertifikat
 * *.ioh.co.id = halaman blokir DNS), blokirnya masih DNS saja.
 * Dan blokir DNS — AdGuard sekalipun — tidak bisa menghentikan iklan
 * yang domainnya SAMA dengan host videonya, atau iklan yang disisipkan
 * langsung ke dalam stream video. Itu batas cara DNS, bukan bug.
 */
object DnsVpnController {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning

    // Ad Blocker (DNS): NYALA OTOMATIS saat VPN dinyalakan — itu yang
    // diminta user. Bisa dimatikan manual dari kartu VPN di Nekopoi
    // tanpa mematikan VPN-nya. Tidak ada gunanya kalau VPN mati, karena
    // pemblokiran DNS-nya berjalan di dalam service VPN ini.
    private val _isAdBlockOn = MutableStateFlow(false)
    val isAdBlockOn: StateFlow<Boolean> = _isAdBlockOn

    internal fun setRunning(v: Boolean) {
        _isRunning.value = v
    }

    fun setAdBlock(on: Boolean) {
        _isAdBlockOn.value = on
    }

    fun start(context: Context) {
        _isAdBlockOn.value = true // VPN nyala -> Ad Blocker ikut nyala
        val intent = Intent(context, DnsVpnService::class.java)
            .setAction(DnsVpnService.ACTION_START)
        androidx.core.content.ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
        val intent = Intent(context, DnsVpnService::class.java)
            .setAction(DnsVpnService.ACTION_STOP)
        context.startService(intent)
    }
}

class DnsVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.example.vpn.START"
        const val ACTION_STOP = "com.example.vpn.STOP"
        private const val NOTIF_ID = 1001
        private const val CHANNEL_ID = "zyegram_vpn"
        // Server DNS AdGuard (Default = blokir iklan/tracker/malware).
        private const val DNS_IP_1 = "94.140.14.14"
        private const val DNS_IP_2 = "94.140.15.15"
    }

    @Volatile
    private var running = false
    private var tun: ParcelFileDescriptor? = null

    // Client DoH — IP server DNS di-hardcode supaya request DoH ini
    // TIDAK perlu lookup sistem (yang justru masuk ke tunnel dan
    // muter balik). AdGuard dulu (blokir iklan server-side), Google
    // sebagai cadangan kalau AdGuard tidak bisa dijangkau.
    //
    // PENTING — jebakan yang sempat bikin VPN tidak bekerja (2027-01-02):
    // route /32 untuk 94.140.14.14 menangkap SEMUA trafik ke IP itu,
    // termasuk koneksi TCP DoH service ini sendiri. Kalau socket DoH
    // tidak dilindungi, request ke dns.adguard-dns.com masuk ke tunnel
    // dan dibuang loop ini (hanya UDP/53 yang dijawab) — DoH tidak
    // pernah kembali, query DNS tidak pernah terjawab, dan sistem
    // gagal resolve host ("Unable to resolve host") meski VPN tampak
    // nyala. Makanya client ini memakai SocketFactory yang memanggil
    // VpnService.protect() pada setiap socket SEBELUM connect, supaya
    // koneksi DoH-nya langsung lewat jaringan biasa, bukan lewat tunnel.
    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .socketFactory(protectingSocketFactory())
            // Dns di OkHttp 4.10 BUKAN fun interface, jadi tidak bisa
            // dipakai sebagai lambda — harus object : Dns.
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    return when (hostname) {
                        "dns.adguard-dns.com" -> listOf(
                            InetAddress.getByAddress(
                                "dns.adguard-dns.com",
                                byteArrayOf(94, 140.toByte(), 14, 14),
                            ),
                            InetAddress.getByAddress(
                                "dns.adguard-dns.com",
                                byteArrayOf(94, 140.toByte(), 15, 15),
                            ),
                        )
                        "dns.google" -> listOf(
                            InetAddress.getByAddress("dns.google", byteArrayOf(8, 8, 8, 8)),
                            InetAddress.getByAddress("dns.google", byteArrayOf(8, 8, 4, 4)),
                        )
                        else -> Dns.SYSTEM.lookup(hostname)
                    }
                }
            })
            .build()
    }

    // SocketFactory yang melindungi setiap socket dari route VPN
    // service ini sendiri (VpnService.protect) SEBELUM connect.
    // Tanpa ini, koneksi DoH ke 94.140.14.14 akan masuk ke tunnel
    // dan dibuang — lihat catatan di dohClient.
    private fun protectingSocketFactory(): javax.net.SocketFactory =
        object : javax.net.SocketFactory() {
            private fun protectedSocket(): java.net.Socket {
                val s = java.net.Socket()
                protect(s)
                return s
            }

            override fun createSocket(): java.net.Socket = protectedSocket()

            override fun createSocket(host: String, port: Int): java.net.Socket =
                protectedSocket().apply {
                    connect(java.net.InetSocketAddress(host, port))
                }

            override fun createSocket(
                host: String,
                port: Int,
                localHost: InetAddress,
                localPort: Int,
            ): java.net.Socket = protectedSocket().apply {
                bind(java.net.InetSocketAddress(localHost, localPort))
                connect(java.net.InetSocketAddress(host, port))
            }

            override fun createSocket(host: InetAddress, port: Int): java.net.Socket =
                protectedSocket().apply {
                    connect(java.net.InetSocketAddress(host, port))
                }

            override fun createSocket(
                address: InetAddress,
                port: Int,
                localAddress: InetAddress,
                localPort: Int,
            ): java.net.Socket = protectedSocket().apply {
                bind(java.net.InetSocketAddress(localAddress, localPort))
                connect(java.net.InetSocketAddress(address, port))
            }
        }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpn()
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_STICKY
        startForegroundWithNotification()
        running = true
        DnsVpnController.setRunning(true)
        thread(name = "dns-vpn", isDaemon = true) { runLoop() }
        return START_STICKY
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VPN Anti-Blokir",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "DNS dialihkan ke AdGuard DNS supaya situs yang diblokir provider bisa dibuka dan iklan diblokir." }
            manager.createNotificationChannel(channel)
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("VPN Anti-Blokir aktif")
            .setContentText(
                if (DnsVpnController.isAdBlockOn.value)
                    "DNS via AdGuard (dns.adguard-dns.com) + Ad Blocker — Nekopoi bisa dibuka tanpa VPN beneran."
                else
                    "DNS via AdGuard (dns.adguard-dns.com) — Nekopoi bisa dibuka tanpa VPN beneran."
            )
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
    }

    private fun runLoop() {
        val fd = try {
            Builder()
                .setSession("ZyeGram Anti-Blokir")
                .addAddress("10.8.0.2", 24)
                .addDnsServer(DNS_IP_1)
                .addDnsServer(DNS_IP_2)
                .addRoute(DNS_IP_1, 32)
                .addRoute(DNS_IP_2, 32)
                .setMtu(1500)
                .establish()
        } catch (_: Exception) {
            null
        }
        if (fd == null) {
            running = false
            DnsVpnController.setRunning(false)
            stopSelf()
            return
        }
        tun = fd
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buf = ByteArray(2048)
        try {
            while (running) {
                val len = try {
                    input.read(buf)
                } catch (_: Exception) {
                    break
                }
                if (len <= 0) continue
                val response = handlePacket(buf.copyOf(len)) ?: continue
                try {
                    output.write(response)
                } catch (_: Exception) {
                    break
                }
            }
        } finally {
            runCatching { input.close() }
            runCatching { output.close() }
            runCatching { fd.close() }
            tun = null
            running = false
            DnsVpnController.setRunning(false)
        }
    }

    // Terima satu paket IPv4 dari tunnel. Kalau itu query DNS (UDP/53),
    // teruskan lewat DoH dan kembalikan paket jawaban. Selain itu null.
    private fun handlePacket(packet: ByteArray): ByteArray? {
        if (packet.size < 28) return null
        if ((packet[0].toInt() shr 4) != 4) return null // bukan IPv4
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (packet.size < ihl + 8) return null
        if (packet[9].toInt() != 17) return null // bukan UDP
        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)
        val udpOff = ihl
        val srcPort = ((packet[udpOff].toInt() and 0xFF) shl 8) or (packet[udpOff + 1].toInt() and 0xFF)
        val dstPort = ((packet[udpOff + 2].toInt() and 0xFF) shl 8) or (packet[udpOff + 3].toInt() and 0xFF)
        if (dstPort != 53) return null
        val udpLen = ((packet[udpOff + 4].toInt() and 0xFF) shl 8) or (packet[udpOff + 5].toInt() and 0xFF)
        if (udpLen < 8 || packet.size < udpOff + udpLen) return null
        val dnsQuery = packet.copyOfRange(udpOff + 8, udpOff + udpLen)
        // Ad Blocker (DNS): kalau nama domain yang ditanya adalah domain
        // iklan/tracker, jawab NXDOMAIN — iklannya tidak pernah dimuat,
        // jadi tidak ada banner/popup dari domain itu yang sempat tampil.
        if (DnsVpnController.isAdBlockOn.value) {
            val name = parseQname(dnsQuery)
            if (name != null && AdBlockList.isBlocked(name)) {
                val nx = buildNxdomainPayload(dnsQuery) ?: return null
                return buildResponse(srcIp, dstIp, srcPort, nx)
            }
        }
        val dnsAnswer = forwardViaDoh(dnsQuery) ?: return null
        return buildResponse(srcIp, dstIp, srcPort, dnsAnswer)
    }

    private fun forwardViaDoh(query: ByteArray): ByteArray? {
        // AdGuard dulu (punya blokir iklan server-side), Google sebagai
        // cadangan kalau AdGuard tidak bisa dijangkau.
        for (url in listOf(
            "https://dns.adguard-dns.com/dns-query",
            "https://dns.google/dns-query",
        )) {
            val request = Request.Builder()
                .url(url)
                .post(query.toRequestBody("application/dns-message".toMediaType()))
                .header("Accept", "application/dns-message")
                .build()
            try {
                dohClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bytes = resp.body?.bytes()?.takeIf { it.isNotEmpty() }
                        if (bytes != null) return bytes
                    }
                }
            } catch (_: Exception) {
                // Coba endpoint berikutnya.
            }
        }
        return null
    }

    // Bangun paket IPv4 + UDP jawaban: IP src/dst dibalik, UDP dari
    // port 53 ke port asal, checksum dihitung ulang.
    private fun buildResponse(
        origSrcIp: ByteArray,
        origDstIp: ByteArray,
        origSrcPort: Int,
        dnsPayload: ByteArray,
    ): ByteArray {
        val udpLen = 8 + dnsPayload.size
        val totalLen = 20 + udpLen
        val out = ByteArray(totalLen)
        out[0] = 0x45
        out[1] = 0
        out[2] = (totalLen shr 8).toByte()
        out[3] = totalLen.toByte()
        out[4] = 0
        out[5] = 0
        out[6] = 0x40 // DF
        out[7] = 0
        out[8] = 64 // TTL
        out[9] = 17 // UDP
        // checksum IP dihitung di bawah (offset 10-11)
        origDstIp.copyInto(out, 12) // src = server DNS (AdGuard)
        origSrcIp.copyInto(out, 16) // dst = HP
        val ipChecksum = checksum(out, 0, 20)
        out[10] = (ipChecksum shr 8).toByte()
        out[11] = ipChecksum.toByte()
        // UDP header
        out[20] = 0
        out[21] = 53
        out[22] = (origSrcPort shr 8).toByte()
        out[23] = origSrcPort.toByte()
        out[24] = (udpLen shr 8).toByte()
        out[25] = udpLen.toByte()
        // checksum UDP dihitung di bawah (offset 26-27)
        dnsPayload.copyInto(out, 28)
        val udpChecksum = udpChecksum(origDstIp, origSrcIp, out, 20, udpLen)
        out[26] = (udpChecksum shr 8).toByte()
        out[27] = udpChecksum.toByte()
        return out
    }

    // Checksum 16-bit one's complement atas byte range (dihitung
    // dengan field checksum-nya sendiri = 0).
    private fun checksum(buf: ByteArray, off: Int, len: Int): Int {
        var sum = 0L
        var i = off
        while (i + 1 < off + len) {
            sum += ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < off + len) sum += (buf[i].toInt() and 0xFF) shl 8
        while (sum ushr 16 > 0) sum = (sum and 0xFFFF) + (sum ushr 16)
        return sum.toInt().inv() and 0xFFFF
    }

    private fun udpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        udpPacket: ByteArray,
        udpOff: Int,
        udpLen: Int,
    ): Int {
        var sum = 0L
        fun add16(bytes: ByteArray, off: Int, len: Int) {
            var i = off
            while (i + 1 < off + len) {
                sum += ((bytes[i].toInt() and 0xFF) shl 8) or (bytes[i + 1].toInt() and 0xFF)
                i += 2
            }
            if (i < off + len) sum += (bytes[i].toInt() and 0xFF) shl 8
        }
        add16(srcIp, 0, 4)
        add16(dstIp, 0, 4)
        sum += 17 // protocol UDP
        sum += udpLen
        add16(udpPacket, udpOff, udpLen)
        while (sum ushr 16 > 0) sum = (sum and 0xFFFF) + (sum ushr 16)
        val result = sum.toInt().inv() and 0xFFFF
        return if (result == 0) 0xFFFF else result
    }

    // Baca nama domain (QNAME) dari pesan query DNS. Null kalau tidak
    // bisa diparse.
    private fun parseQname(query: ByteArray): String? {
        if (query.size < 13) return null
        val labels = mutableListOf<String>()
        var i = 12
        while (i < query.size) {
            val len = query[i].toInt() and 0xFF
            if (len == 0) {
                return labels.joinToString(".").lowercase().trimEnd('.')
            }
            if (len and 0xC0 != 0) return null // pointer kompresi — bukan query biasa
            if (i + 1 + len > query.size) return null
            labels += String(query, i + 1, len, Charsets.UTF_8)
            i += 1 + len
        }
        return null
    }

    // Jawaban NXDOMAIN untuk query yang diblokir: salin ID + pertanyaan
    // dari query, flag 0x8183 (response + NXDOMAIN), tanpa jawaban.
    private fun buildNxdomainPayload(query: ByteArray): ByteArray? {
        if (query.size < 12) return null
        var i = 12
        while (i < query.size) {
            val len = query[i].toInt() and 0xFF
            if (len == 0) {
                val qEnd = i + 1 + 4 // terminator + QTYPE(2) + QCLASS(2)
                if (qEnd > query.size) return null
                val out = ByteArray(12 + (qEnd - 12))
                query.copyInto(out, 0, 0, 2) // ID
                out[2] = 0x81.toByte()
                out[3] = 0x83.toByte()
                query.copyInto(out, 4, 4, 6) // QDCOUNT
                out[6] = 0; out[7] = 0 // ANCOUNT
                out[8] = 0; out[9] = 0 // NSCOUNT
                out[10] = 0; out[11] = 0 // ARCOUNT
                query.copyInto(out, 12, 12, qEnd) // pertanyaan
                return out
            }
            if (len and 0xC0 != 0) return null
            i += 1 + len
        }
        return null
    }

    /**
     * Daftar domain iklan / tracker / popup yang diblokir di level DNS
     * saat Ad Blocker aktif. Cocokkan akhiran (suffix):
     * "a.doubleclick.net" ikut terblokir karena berakhiran
     * ".doubleclick.net". Sengaja TIDAK berisi shortener (ouo.io dkk.)
     * karena link unduh Nekopoi melewati shortener itu, dan bukan
     * domain video host (playmogo.com, streampoi, dll.).
     */
    private object AdBlockList {
        private val SUFFIXES = setOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "google-analytics.com", "googletagmanager.com", "adservice.google.com",
            "adsense.google.com", "adsafeprotected.com", "adnxs.com",
            "amazon-adsystem.com", "criteo.com", "criteo.net", "outbrain.com",
            "taboola.com", "popads.net", "popcash.net", "adcash.com",
            "propellerads.com", "exoclick.com", "juicyads.com", "adsterra.com",
            "hilltopads.com", "clickadu.com", "mgid.com", "revcontent.com",
            "scorecardresearch.com", "quantserve.com", "moatads.com",
            "adsrvr.org", "pubmatic.com", "rubiconproject.com",
            "smartadserver.com", "casalemedia.com", "advertising.com",
            "rlcdn.com", "demdex.net", "bluekai.com", "agkn.com",
            "mathtag.com", "addthis.com", "sharethis.com",
            "connect.facebook.net", "hotjar.com", "lijit.com", "openx.net",
            "serving-sys.com", "zedo.com", "adform.net", "trafficjunky.net",
            "trafficstars.com", "plugrush.com",
        )

        fun isBlocked(host: String): Boolean {
            val h = host.lowercase().trimEnd('.')
            return SUFFIXES.any { h == it || h.endsWith(".$it") }
        }
    }

    private fun stopVpn() {
        running = false
        DnsVpnController.setAdBlock(false)
        runCatching { tun?.close() }
        tun = null
        DnsVpnController.setRunning(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }
}
