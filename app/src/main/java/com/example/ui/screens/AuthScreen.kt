package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import com.example.R
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import com.example.ui.AuthState
import com.example.ui.AuthViewModel

fun openOwnerContact(context: Context) {
    openUrl(context, OWNER_CONTACT_URL)
}

/** Buka tautan apa pun (WhatsApp / Telegram owner) di aplikasi luar. */
fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private val Accent = Color(0xFF2E90FF)
// Perbaikan kontras (dulu Muted 0xFF9DB0CC terlalu redup di atas glow biru,
// label & teks sekunder jadi seperti hilang):
// - teks utama: putih penuh
// - teks sekunder: #D3DE F2-ish yang terang, bukan abu-abu kebiruan gelap
// - border field: #4A618F (dulu #26395C, hampir tidak kelihatan)
private val TextPrimary = Color.White
private val TextSecondary = Color(0xFFD3DEF2)
private val TextMutedBright = Color(0xFFC2D0E8)
private val FieldBorder = Color(0xFF4A618F)
private val FieldBackground = Color(0xFF0E1930)
private val CardBackground = Color(0xFF0E1930)
private val ErrorText = Color(0xFFFFB3BA)
private val ErrorBackground = Color(0xFF3A0E14)

private val authColors = darkColorScheme(
    primary = Accent, onPrimary = Color.White, background = Color(0xFF02060F), surface = Color(0xFF0B1426),
    onSurface = Color.White, onSurfaceVariant = TextSecondary, outline = FieldBorder,
)

/** Latar gelap dengan cahaya biru, logo, dan kartu kaca di tengah. */
@Composable
private fun AuthLayout(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    MaterialTheme(colorScheme = authColors) {
        Box(
            Modifier.fillMaxSize().background(authColors.background).drawBehind {
                fun glow(color: Color, x: Float, y: Float) {
                    val center = Offset(size.width * x, size.height * y)
                    drawCircle(
                        Brush.radialGradient(listOf(color, Color.Transparent), center, size.width * 0.9f),
                        size.width * 0.9f,
                        center,
                    )
                }
                glow(Color(0x552E90FF), 1f, 0.05f)
                glow(Color(0x337D6EFF), 0f, 0.95f)
            },
        ) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(32.dp))
                Image(
                    painterResource(R.drawable.ic_launcher_art),
                    contentDescription = null,
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(26.dp))
                        .border(1.dp, Accent.copy(alpha = 0.6f), RoundedCornerShape(26.dp)),
                )
                Spacer(Modifier.height(18.dp))
                // Judul putih + shadow gelap supaya tetap kebaca di atas glow biru terang.
                Text(
                    title,
                    color = TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    style = TextStyle(shadow = Shadow(color = Color.Black.copy(alpha = 0.65f), offset = Offset(0f, 2f), blurRadius = 8f)),
                )
                Text(
                    subtitle,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                    style = TextStyle(shadow = Shadow(color = Color.Black.copy(alpha = 0.6f), offset = Offset(0f, 1f), blurRadius = 6f)),
                )
                Spacer(Modifier.height(24.dp))
                val card = RoundedCornerShape(30.dp)
                Column(
                    Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(card)
                        // Dulu: White 6% (transparan, glow di belakang tembus -> teks
                        // di dalam kartu ikut pudar). Sekarang: permukaan solid
                        // gelap, jadi teks putih di atasnya selalu kontras.
                        .background(CardBackground)
                        .border(1.dp, Color.White.copy(alpha = 0.22f), card)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun GradientButton(text: String, enabled: Boolean, loading: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(54.dp).alpha(if (enabled || loading) 1f else 0.45f)
            .clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(Accent, Color(0xFF6C63FF))))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun AuthField(value: String, label: String, icon: ImageVector, secret: Boolean, onChange: (String) -> Unit) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth(),
        // Warna eksplisit — jangan andalkan default tema. Inilah penyebab
        // utama "teks kadang nggak kelihatan": default M3 memakai
        // onSurfaceVariant yang redup + border yang hampir tak terlihat
        // di latar gelap, dan container transparan.
        textStyle = TextStyle(color = TextPrimary, fontSize = 16.sp),
        label = { Text(label, color = TextMutedBright) },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            disabledTextColor = TextPrimary,
            focusedLabelColor = Color(0xFFBFD6FF),
            unfocusedLabelColor = TextMutedBright,
            focusedLeadingIconColor = TextPrimary,
            unfocusedLeadingIconColor = TextMutedBright,
            focusedTrailingIconColor = TextPrimary,
            unfocusedTrailingIconColor = TextMutedBright,
            cursorColor = Accent,
            focusedBorderColor = Accent,
            unfocusedBorderColor = FieldBorder,
            focusedContainerColor = FieldBackground,
            unfocusedContainerColor = FieldBackground,
            disabledContainerColor = FieldBackground,
            errorBorderColor = ErrorText,
        ),
        leadingIcon = { Icon(icon, null) },
        visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (secret) {
            {
                IconButton({ visible = !visible }) {
                    Icon(
                        if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (visible) "Sembunyikan" else "Tampilkan",
                    )
                }
            }
        } else {
            null
        },
    )
}

/** Gerbang masuk aplikasi: masuk, atau daftar sendiri (akun pending dulu,
 *  lalu chat owner untuk minta aktivasi + durasi). */
@Composable
fun AuthScreen(authViewModel: AuthViewModel) {
    val context = LocalContext.current
    val authState by authViewModel.state.collectAsStateWithLifecycle()
    val busy by authViewModel.busy.collectAsStateWithLifecycle()
    val loginError by authViewModel.loginError.collectAsStateWithLifecycle()
    val registerError by authViewModel.registerError.collectAsStateWithLifecycle()
    // Username terakhir tersimpan (lihat AuthViewModel.savedUsername) dipakai
    // sebagai isi awal, supaya setelah pending diaktifkan user tidak perlu
    // mengetik ulang dari nol.
    val savedUsername by authViewModel.savedUsername.collectAsState()
    var isRegister by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(savedUsername) {
        if (username.isBlank() && savedUsername.isNotBlank()) username = savedUsername
    }

    val pending = authState as? AuthState.Pending
    if (pending != null) {
        // Deteksi otomatis lewat Realtime, dicek ulang tiap 15 detik sebagai cadangan.
        LaunchedEffect(pending.username) {
            authViewModel.checkPendingStatus(pending.username)
            while (true) {
                delay(15000)
                authViewModel.checkPendingStatus(pending.username)
            }
        }
        AuthLayout("Menunggu Aktivasi", "Akun ${pending.username} masih menunggu aktivasi.") {
            Text("Chat owner untuk meminta aktivasi dan durasi akses (Harian, Bulanan, atau Tahunan).", color = TextSecondary)
            // Kontak owner: WhatsApp (pesan sudah terisi username) + Telegram.
            val waUrl = OWNER_WHATSAPP_URL +
                "?text=" + Uri.encode("Halo owner, saya ${pending.username}, minta aktivasi akun ZyeGram Tools.")
            GradientButton("Chat via WhatsApp", true) { openUrl(context, waUrl) }
            OutlinedButton({ openUrl(context, OWNER_TELEGRAM_URL) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Send, contentDescription = null, tint = TextPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Chat via Telegram (@Zyexe)", color = TextPrimary)
            }
            OutlinedButton({ authViewModel.checkPendingStatus(pending.username) }, Modifier.fillMaxWidth()) {
                Text("Periksa Status", color = TextPrimary)
            }
            TextButton({ authViewModel.backToLogin() }, Modifier.fillMaxWidth()) { Text("Kembali", color = TextSecondary) }
        }
        return
    }

    fun clearErrors() {
        authViewModel.clearLoginError()
        authViewModel.clearRegisterError()
    }

    AuthLayout(
        "ZyeGram Tools",
        if (isRegister) "Buat akun baru, lalu tunggu owner mengaktifkannya." else "Selamat datang kembali. Masuk untuk melanjutkan.",
    ) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).padding(4.dp)) {
            listOf(false to "Masuk", true to "Daftar").forEach { (register, label) ->
                val active = isRegister == register
                Box(
                    Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(50))
                        .background(if (active) Accent else Color.Transparent)
                        .clickable { isRegister = register; clearErrors() },
                    contentAlignment = Alignment.Center,
                ) {
                    // Dulu teks non-aktif pakai Muted yang redup; sekarang terang.
                    Text(label, color = if (active) Color.White else TextSecondary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        AuthField(username, "Username", Icons.Rounded.Person, false) { username = it; clearErrors() }
        AuthField(password, "Kata sandi", Icons.Rounded.Lock, true) { password = it; clearErrors() }
        if (isRegister) {
            AuthField(confirmPassword, "Ulangi kata sandi", Icons.Rounded.Lock, true) { confirmPassword = it; clearErrors() }
        }
        val error = (if (isRegister) registerError else loginError)
            ?: "Kata sandi tidak sama.".takeIf { isRegister && confirmPassword.isNotBlank() && password != confirmPassword }
        if (error != null) {
            // Error di dalam chip gelap-merah supaya teksnya kebaca, bukan
            // teks merah tipis langsung di atas kartu gelap.
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ErrorBackground)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(error, color = ErrorText, fontSize = 14.sp)
            }
        }
        GradientButton(
            if (isRegister) "Daftar" else "Masuk",
            enabled = !busy && username.isNotBlank() && password.isNotBlank() &&
                (!isRegister || (password == confirmPassword && password.length >= 4)),
            loading = busy,
        ) {
            if (isRegister) authViewModel.register(username.trim(), password)
            else authViewModel.login(username.trim(), password)
        }
    }
}
