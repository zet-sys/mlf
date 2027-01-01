package com.example.ui.screens

import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Roblox — buat akun Roblox langsung di APK.
 *
 * Alur pendaftaran resmi Roblox (dicek 2027-01-02):
 *  1. Buka halaman resmi: https://www.roblox.com/createaccount
 *  2. Isi tanggal lahir (asli), username (unik), password (kuat),
 *     dan gender, lalu tap Sign Up.
 *  3. Kalau Roblox menampilkan CAPTCHA (Arkose FunCaptcha — puzzle
 *     putar gambar / pilih gambar), CAPTCHA itu muncul DI DALAM
 *     WebView ini, dan user yang menyelesaikannya sendiri.
 *  4. Selesai -> Roblox mengarahkan ke halaman home (/home) dan
 *     akun langsung bisa dipakai.
 *
 * Yang tool ini TIDAK lakukan (dengan sengaja): mengisi form otomatis
 * / daftar lewat API / memakai jasa solver captcha. Akun yang dibuat
 * bot akan diblokir Roblox — jadi pendaftarannya tetap manual oleh
 * user, hanya saja semuanya terjadi di dalam APK (tidak perlu buka
 * browser luar). Satu orang sebaiknya membuat akun untuk dirinya
 * sendiri; Roblox mengizinkan beberapa akun, tapi bukan untuk
 * mengakali ban.
 *
 * Teknis: WebView dengan JavaScript + cookie pihak ketiga diaktifkan
 * (FunCaptcha dimuat dari arkoselabs.com / funcaptcha.com, jadi
 * cookie pihak ketiga harus diizinkan supaya captcha muncul).
 */
@Composable
fun RobloxTool() {
    var showForm by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var reloadKey by remember { mutableStateOf(0) }

    if (!showForm) {
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Buat Akun Roblox", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Daftar akun Roblox langsung di APK lewat halaman resmi Roblox.\n\n" +
                        "1. Isi tanggal lahir, username, password, dan gender.\n" +
                        "2. Kalau muncul CAPTCHA (puzzle FunCaptcha), selesaikan di sini — captcha-nya tampil di dalam APK.\n" +
                        "3. Tap Sign Up. Kalau berhasil, kamu langsung masuk ke beranda Roblox.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Tips: pakai tanggal lahir asli dan password yang kuat. Kalau captcha tidak muncul, " +
                        "tap Muat Ulang di dalam form. Roblox kadang juga meminta verifikasi email setelah daftar.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Button({ showForm = true }, Modifier.fillMaxWidth()) { Text("Buka Form Pendaftaran") }
                OutlinedButton({ ToolsNav.open = null }, Modifier.fillMaxWidth()) { Text("Kembali") }
            }
        }
        return
    }

    OutlinedButton(
        { showForm = false; success = false; status = "" },
        Modifier.fillMaxWidth(),
    ) { Text("← Kembali") }

    if (success) {
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Akun Roblox berhasil dibuat!", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Kamu sudah masuk ke beranda Roblox. Akunnya langsung bisa dipakai main. " +
                        "Sebaiknya segera tambahkan email dan aktifkan verifikasi 2 langkah di Pengaturan > Keamanan.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    {
                        success = false
                        status = ""
                        reloadKey++
                    },
                    Modifier.fillMaxWidth(),
                ) { Text("Buat Akun Lain") }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)

    RobloxSignupWebView(
        reloadKey = reloadKey,
        onSuccess = {
            success = true
            status = ""
        },
        onUrl = { url ->
            // Selama masih di halaman pendaftaran / captcha, tidak ada
            // status khusus — user tinggal mengikuti form-nya.
            if (url.contains("createaccount", ignoreCase = true)) {
                status = ""
            }
        },
    )

    Spacer(Modifier.height(8.dp))
    OutlinedButton(
        { reloadKey++ },
        Modifier.fillMaxWidth(),
    ) { Text("Muat Ulang Form") }
    Text(
        "Kalau captcha tidak muncul atau form macet, tap Muat Ulang. " +
            "Pastikan juga koneksi stabil — captcha dimuat dari arkoselabs.com / funcaptcha.com.",
        style = MaterialTheme.typography.bodySmall,
    )
}

private const val ROBLOX_SIGNUP_URL = "https://www.roblox.com/createaccount"

/** WebView form pendaftaran resmi Roblox. */
@Composable
private fun RobloxSignupWebView(
    reloadKey: Int,
    onSuccess: () -> Unit,
    onUrl: (String) -> Unit,
) {
    // key(reloadKey): tiap "Muat Ulang" membuat WebView baru yang
    // memuat ulang form — tanpa ini, update() akan memuat ulang di
    // setiap recomposition dan form yang sedang diisi ikut hilang.
    key(reloadKey) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                // FunCaptcha butuh cookie pihak ketiga (arkoselabs.com /
                // funcaptcha.com) — tanpa ini captcha tidak muncul.
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        super.onPageFinished(view, url)
                        val u = url.orEmpty()
                        onUrl(u)
                        // Setelah daftar berhasil, Roblox mengarahkan ke /home.
                        if (u.contains("roblox.com/home", ignoreCase = true)) {
                            onSuccess()
                        }
                    }
                }
                // WebChromeClient standar: menampilkan dialog JS bawaan
                // (alert/confirm) dan membiarkan captcha bekerja normal.
                webChromeClient = WebChromeClient()
                loadUrl(ROBLOX_SIGNUP_URL)
            }
        },
        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f),
    )
    }
}
