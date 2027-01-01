package com.example.ui.screens

import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.remote.RobloxSignupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Roblox — buat akun Roblox, versi hybrid.
 *
 * Form-nya ASLI di APK (tanggal lahir, username, password, gender),
 * jadi enak diisi. Aplikasi yang mengirim pendaftaran ke API resmi
 * Roblox (auth.roblox.com/v2/signup). Kalau Roblox meminta captcha
 * (Arkose FunCaptcha), puzzle-nya ditampilkan di WebView kecil di
 * bawah dan user yang menyelesaikannya sendiri — tokennya lalu
 * dikirim ke /challenge/v1/continue dan pendaftaran diulang.
 *
 * Kalau challenge-nya bukan FunCaptcha (mis. captchav2 "Press &
 * Hold"), atau token captcha ditolak Roblox, UI menawarkan cadangan:
 * daftar lewat form web Roblox biasa (RobloxSignupWebView) — itu
 * selalu bisa karena jalur resmi.
 *
 * Yang TIDAK dilakukan: isi form otomatis, daftar lewat API tanpa
 * sepengetahuan user, dan jasa solver captcha berbayar. User mengisi
 * dan menyelesaikan captcha-nya sendiri; akun yang dibuat bot akan
 * diblokir Roblox.
 */
private enum class RobloxMode { FORM, CAPTCHA, WEB, DONE }

@Composable
fun RobloxTool() {
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(RobloxMode.FORM) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var day by remember { mutableStateOf("") }
    var month by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf(3) } // 1 = Perempuan, 2 = Laki-laki, 3 = Tidak disebutkan
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var challenge by remember { mutableStateOf<RobloxSignupRepository.Challenge?>(null) }
    var createdUsername by remember { mutableStateOf("") }
    var webReloadKey by remember { mutableStateOf(0) }

    fun resetForm() {
        mode = RobloxMode.FORM
        status = ""
        challenge = null
        busy = false
    }

    fun submitSignup() {
        val u = username.trim()
        val p = password
        val d = day.trim().toIntOrNull()
        val m = month.trim().toIntOrNull()
        val y = year.trim().toIntOrNull()
        if (!u.matches(Regex("[A-Za-z0-9_]{3,20}")) || u.startsWith("_") || u.endsWith("_")) {
            status = "Username harus 3-20 karakter, huruf/angka/underscore saja, tidak boleh diawali/diakhiri underscore."
            return
        }
        if (p.length < 8) {
            status = "Password minimal 8 karakter."
            return
        }
        if (d == null || m == null || y == null || d !in 1..31 || m !in 1..12 || y !in 1900..2022) {
            status = "Tanggal lahir tidak valid. Roblox minimal umur 5 tahun."
            return
        }
        // Validasi tanggal beneran (mis. 31 Feb tidak ada).
        // Jangan pakai java.time.LocalDate: minSdk 24, LocalDate baru
        // ada di API 26+ tanpa desugaring.
        val leap = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0
        val maxDay = when (m) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (leap) 29 else 28
            else -> 0
        }
        val validDate = d <= maxDay
        if (!validDate) {
            status = "Tanggal lahir tidak valid."
            return
        }
        val birthdayIso = "%04d-%02d-%02dT00:00:00.000Z".format(y, m, d)
        busy = true
        status = "Mendaftarkan akun..."
        val req = RobloxSignupRepository.SignupRequest(u, p, birthdayIso, gender)
        scope.launch {
            val result = withContext(Dispatchers.IO) { RobloxSignupRepository.signup(req) }
            busy = false
            when (result) {
                is RobloxSignupRepository.SignupResult.Success -> {
                    createdUsername = result.username
                    mode = RobloxMode.DONE
                    status = ""
                }
                is RobloxSignupRepository.SignupResult.NeedsCaptcha -> {
                    val ch = result.challenge
                    if (ch.type.equals("captcha", ignoreCase = true) && !ch.dataExchangeBlob.isNullOrBlank()) {
                        challenge = ch
                        mode = RobloxMode.CAPTCHA
                        status = "Roblox meminta verifikasi captcha. Selesaikan puzzle di bawah ini."
                    } else {
                        status = "Roblox meminta verifikasi \"${ch.type}\" yang tidak bisa ditampilkan di sini. " +
                            "Lanjutkan lewat form web Roblox."
                        mode = RobloxMode.WEB
                    }
                }
                is RobloxSignupRepository.SignupResult.Failed -> {
                    status = "Gagal: ${result.message}"
                }
            }
        }
    }

    fun submitCaptchaToken(token: String) {
        busy = true
        status = "Memverifikasi captcha, lalu menyelesaikan pendaftaran..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                RobloxSignupRepository.continueWithCaptcha(token)
            }
            busy = false
            when (result) {
                is RobloxSignupRepository.SignupResult.Success -> {
                    createdUsername = result.username
                    mode = RobloxMode.DONE
                    status = ""
                }
                is RobloxSignupRepository.SignupResult.NeedsCaptcha -> {
                    val ch = result.challenge
                    if (ch.type.equals("captcha", ignoreCase = true) && !ch.dataExchangeBlob.isNullOrBlank()) {
                        challenge = ch
                        status = "Captcha diminta lagi. Selesaikan puzzle di bawah ini."
                    } else {
                        status = "Roblox meminta verifikasi lain. Lanjutkan lewat form web Roblox."
                        mode = RobloxMode.WEB
                    }
                }
                is RobloxSignupRepository.SignupResult.Failed -> {
                    // Token sudah terpakai dan widget captcha-nya sudah
                    // selesai — kembali ke form supaya user bisa coba
                    // lagi dengan challenge baru.
                    status = "Gagal: ${result.message}"
                    mode = RobloxMode.FORM
                }
            }
        }
    }

    when (mode) {
        RobloxMode.DONE -> {
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Akun Roblox berhasil dibuat!", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Username: $createdUsername\nAkunnya langsung bisa dipakai main. " +
                            "Sebaiknya segera tambahkan email dan aktifkan verifikasi 2 langkah di Pengaturan > Keamanan Roblox.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        {
                            username = ""
                            password = ""
                            resetForm()
                        },
                        Modifier.fillMaxWidth(),
                    ) { Text("Buat Akun Lain") }
                    OutlinedButton({ ToolsNav.open = null }, Modifier.fillMaxWidth()) { Text("Kembali") }
                }
            }
        }

        RobloxMode.CAPTCHA -> {
            OutlinedButton({ resetForm() }, Modifier.fillMaxWidth()) { Text("← Batalkan & Kembali") }
            Text("Verifikasi Captcha", style = MaterialTheme.typography.titleMedium)
            Text(
                "Selesaikan puzzle di bawah ini (FunCaptcha dari Roblox). " +
                    "Setelah selesai, pendaftaran dilanjutkan otomatis.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
            val ch = challenge
            if (ch?.dataExchangeBlob != null) {
                CaptchaWebView(
                    blob = ch.dataExchangeBlob,
                    onToken = { token -> submitCaptchaToken(token) },
                    onError = { err ->
                        status = "Captcha gagal dimuat ($err). Coba daftar lewat form web."
                        mode = RobloxMode.WEB
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                { mode = RobloxMode.WEB },
                Modifier.fillMaxWidth(),
                enabled = !busy,
            ) { Text("Lanjut lewat form web Roblox saja") }
        }

        RobloxMode.WEB -> {
            OutlinedButton({ resetForm() }, Modifier.fillMaxWidth()) { Text("← Kembali ke Form") }
            Text("Daftar lewat Form Web Roblox", style = MaterialTheme.typography.titleMedium)
            Text(
                "Isi form resmi Roblox di bawah ini. Kalau muncul captcha, selesaikan di sini. " +
                    "Kalau berhasil, kamu langsung masuk ke beranda Roblox.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
            RobloxSignupWebView(
                reloadKey = webReloadKey,
                onSuccess = {
                    createdUsername = username.trim().ifBlank { "akun barumu" }
                    mode = RobloxMode.DONE
                },
                onUrl = {},
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                { webReloadKey++ },
                Modifier.fillMaxWidth(),
            ) { Text("Muat Ulang Form") }
        }

        RobloxMode.FORM -> {
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Buat Akun Roblox", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Isi data di bawah ini. Kalau Roblox meminta captcha, puzzle-nya muncul di sini " +
                            "dan kamu yang menyelesaikannya sendiri.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username (3-20 karakter)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (minimal 8 karakter)") },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            OutlinedButton({ passwordVisible = !passwordVisible }) {
                                Text(if (passwordVisible) "Sembunyi" else "Lihat")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Tanggal Lahir", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = day,
                            onValueChange = { day = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Tgl") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = month,
                            onValueChange = { month = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Bln") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = year,
                            onValueChange = { year = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Tahun") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text("Gender", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = gender == 1,
                            onClick = { gender = 1 },
                            label = { Text("Perempuan") },
                        )
                        FilterChip(
                            selected = gender == 2,
                            onClick = { gender = 2 },
                            label = { Text("Laki-laki") },
                        )
                        FilterChip(
                            selected = gender == 3,
                            onClick = { gender = 3 },
                            label = { Text("Tidak disebutkan") },
                        )
                    }
                    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = { submitSignup() },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (busy) "Mendaftarkan..." else "Daftar Akun Roblox") }
                    OutlinedButton(
                        { mode = RobloxMode.WEB },
                        Modifier.fillMaxWidth(),
                    ) { Text("Atau daftar lewat form web Roblox") }
                    OutlinedButton({ ToolsNav.open = null }, Modifier.fillMaxWidth()) { Text("Kembali") }
                    Text(
                        "Pakai tanggal lahir asli dan password yang kuat. Satu orang sebaiknya membuat akun untuk dirinya sendiri.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

private const val ROBLOX_SIGNUP_URL = "https://www.roblox.com/createaccount"

/** WebView form pendaftaran resmi Roblox (cadangan).
 *
 * User-Agent DESKTOP disengaja: dengan UA mobile, Roblox menampilkan
 * layar perantara "Jelajahi Roblox di aplikasi seluler kami" dengan
 * tombol "Lanjutkan di Aplikasi" (lihat screenshot 2027-01-02 04:20)
 * dan form-nya tidak langsung terlihat — user harus tap "Lanjutkan
 * di browser" dulu. Dengan UA desktop, form signup desktop langsung
 * tampil dan captcha (termasuk captchav2 "Press & Hold") bisa
 * diselesaikan di tempat.
 */
@Composable
private fun RobloxSignupWebView(
    reloadKey: Int,
    onSuccess: () -> Unit,
    onUrl: (String) -> Unit,
) {
    key(reloadKey) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    // UA desktop: hindari layar "Lanjutkan di Aplikasi".
                    settings.userAgentString =
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                            "AppleWebKit/537.36 (KHTML, like Gecko) " +
                            "Chrome/126.0.0.0 Safari/537.36"
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) {
                            super.onPageFinished(view, url)
                            val u = url.orEmpty()
                            onUrl(u)
                            if (u.contains("roblox.com/home", ignoreCase = true)) {
                                onSuccess()
                            }
                        }
                    }
                    webChromeClient = WebChromeClient()
                    loadUrl(ROBLOX_SIGNUP_URL)
                }
            },
            modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f),
        )
    }
}

/**
 * WebView kecil yang hanya menampilkan widget Arkose FunCaptcha untuk
 * satu challenge signup (public key WEB_SIGNUP + dataExchangeBlob
 * dari header 403 Roblox). Token hasil puzzle dikirim balik lewat
 * JavascriptInterface ke aplikasi.
 */
@Composable
private fun CaptchaWebView(
    blob: String,
    onToken: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val bridge = remember {
        object {
            @JavascriptInterface
            fun onCaptchaToken(token: String) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    if (token.isNotBlank()) onToken(token)
                }
            }

            @JavascriptInterface
            fun onCaptchaError(err: String) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    onError(err)
                }
            }
        }
    }
    val pkey = RobloxSignupRepository.signupPublicKey()
    val html = remember(blob) {
        val safeBlob = blob.replace("\\", "\\\\").replace("'", "\\'")
        """
        <!DOCTYPE html><html><head>
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <script src="https://roblox-api.arkoselabs.com/fc/api/?onload=onArkoseLoad" async defer></script>
        <style>body{margin:0;padding:8px;background:#111;color:#fff;font-family:sans-serif}
        #cap{min-height:320px} #msg{color:#bbb;font-size:14px}</style>
        </head><body>
        <div id="cap"></div><p id="msg">Memuat captcha...</p>
        <script>
        var tokenSent = false;
        function onArkoseLoad() {
          try {
            new ArkoseEnforcement({
              public_key: '$pkey',
              target: 'cap',
              dataExchangeBlob: '$safeBlob',
              data: { blob: '$safeBlob' },
              callback: function(res) {
                if (res && res.token && !tokenSent) {
                  tokenSent = true;
                  Android.onCaptchaToken(res.token);
                }
              },
              onShown: function() {
                document.getElementById('msg').textContent = '';
              },
              onError: function(e) { Android.onCaptchaError('' + e); }
            });
          } catch (e) { Android.onCaptchaError('' + e); }
        }
        setTimeout(function() {
          if (!window.ArkoseEnforcement) Android.onCaptchaError('widget tidak termuat');
        }, 20000);
        </script></body></html>
        """.trimIndent()
    }
    // key(blob): challenge baru (blob baru) harus membuat WebView baru,
    // kalau tidak widget lama yang sudah selesai akan tetap tampil.
    key(blob) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    addJavascriptInterface(bridge, "Android")
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    loadDataWithBaseURL("https://www.roblox.com/", html, "text/html", "UTF-8", null)
                }
            },
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f),
        )
    }
}
