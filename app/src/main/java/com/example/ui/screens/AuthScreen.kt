package com.example.ui.screens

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
    if (OWNER_CONTACT_URL.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OWNER_CONTACT_URL)))
    }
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
    var isRegister by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    if (authState is AuthState.Pending) {
        val pending = authState as AuthState.Pending
        // Deteksi otomatis: Realtime Supabase memberi tahu saat akun
        // diaktifkan; pengecekan tiap 15 detik tetap jalan sebagai cadangan.
        LaunchedEffect(pending.username) {
            authViewModel.checkPendingStatus(pending.username)
            while (true) {
                delay(15000)
                authViewModel.checkPendingStatus(pending.username)
            }
        }
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(48.dp))
            Text("Menunggu Aktivasi", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Akun ${pending.username} masih menunggu aktivasi.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Chat owner untuk meminta aktivasi dan durasi akses (Harian, Bulanan, atau Tahunan).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (OWNER_CONTACT_URL.isNotBlank()) {
                Button({ openOwnerContact(context) }, Modifier.fillMaxWidth()) { Text("Chat Owner") }
            }
            OutlinedButton(
                { authViewModel.checkPendingStatus(pending.username) },
                Modifier.fillMaxWidth(),
            ) { Text("Periksa Status") }
            OutlinedButton(
                { authViewModel.backToLogin() },
                Modifier.fillMaxWidth(),
            ) { Text("Kembali") }
        }
        return
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(48.dp))
        Text("ZyeGram Tools", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (isRegister) "Buat akun baru. Setelah daftar, akunmu masih pending sampai owner mengaktifkannya."
            else "Masuk untuk melanjutkan.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isRegister) {
                FilledTonalButton({ isRegister = false }) { Text("Masuk") }
                Button({ /* sudah daftar */ }, enabled = false) { Text("Daftar") }
            } else {
                Button({ /* sudah masuk */ }, enabled = false) { Text("Masuk") }
                FilledTonalButton({ isRegister = true }) { Text("Daftar") }
            }
        }
        OutlinedTextField(
            username,
            { username = it; authViewModel.clearLoginError(); authViewModel.clearRegisterError() },
            Modifier.fillMaxWidth(),
            label = { Text("Username") },
            singleLine = true,
        )
        OutlinedTextField(
            password,
            { password = it; authViewModel.clearLoginError(); authViewModel.clearRegisterError() },
            Modifier.fillMaxWidth(),
            label = { Text("Kata sandi") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton({ showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showPassword) "Sembunyikan" else "Tampilkan",
                    )
                }
            },
        )
        if (isRegister) {
            OutlinedTextField(
                confirmPassword,
                { confirmPassword = it; authViewModel.clearRegisterError() },
                Modifier.fillMaxWidth(),
                label = { Text("Ulangi kata sandi") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
        }
        val error = if (isRegister) registerError else loginError
        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Button(
            {
                if (isRegister) authViewModel.register(username.trim(), password)
                else authViewModel.login(username.trim(), password)
            },
            Modifier.fillMaxWidth(),
            enabled = !busy && username.isNotBlank() && password.isNotBlank() &&
                (!isRegister || (password == confirmPassword && password.length >= 4)),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text(if (isRegister) "Daftar" else "Masuk")
            }
        }
        if (isRegister && password.isNotBlank() && password != confirmPassword) {
            Text(
                "Kata sandi tidak sama.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (!isRegister) {
            Text(
                "Belum punya akun? Pilih Daftar di atas, lalu chat owner untuk aktivasi.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
