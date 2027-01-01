package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.AuthState
import kotlinx.coroutines.launch

/**
 * Kelola Akun — ubah kata sandi + perpanjang masa aktif.
 *
 * Ubah kata sandi: langsung tersimpan di server (RPC
 * change_password, verifikasi kata sandi lama). Kata sandi baru
 * dipakai saat masuk berikutnya.
 *
 * Perpanjang: user memilih durasi (hari/bulan/tahun, 7 hari sampai
 * 1 tahun atau jumlah sendiri), lalu mengajukan permintaan ke
 * owner. Permintaan muncul di Panel Owner; owner menyetujui di
 * sana (extend_account yang sudah ada) dan masa aktif langsung
 * bertambah. Pembayaran diurus di luar aplikasi (chat owner) —
 * layar ini hanya mengajukan permintaannya, bukan membayar.
 * Kalau masa aktif sudah habis, hitungan dimulai dari hari ini.
 */
@Composable
fun AccountManageScreen(authState: AuthState, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loggedIn = authState as? AuthState.LoggedIn

    var oldPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var passStatus by remember { mutableStateOf("") }
    var passBusy by remember { mutableStateOf(false) }

    var unit by remember { mutableStateOf("bulan") }
    var count by remember { mutableStateOf(1) }
    var customCount by remember { mutableStateOf("1") }
    var extStatus by remember { mutableStateOf("") }
    var extBusy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<ExtendRequest?>(null) }

    val username = loggedIn?.username.orEmpty()

    LaunchedEffect(username) {
        if (username.isNotBlank()) {
            runCatching { myExtendRequest(username) }.onSuccess { pending = it }
        }
    }

    fun durationMillis(u: String, n: Int): Long {
        val day = 24L * 60 * 60 * 1000
        return when (u) {
            "hari" -> n * day
            "bulan" -> n * 30 * day
            "tahun" -> n * 365 * day
            else -> 0L
        }
    }

    val baseExpiry = loggedIn?.expiresAt ?: 0L
    val newExpiry = run {
        val base = maxOf(baseExpiry, System.currentTimeMillis())
        base + durationMillis(unit, count)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton({ onClose() }, Modifier.fillMaxWidth()) { Text("← Kembali") }
        Text("Kelola Akun", style = MaterialTheme.typography.titleLarge)

        if (loggedIn == null) {
            Text(
                "Kamu belum masuk. Masuk dulu untuk mengelola akun.",
                style = MaterialTheme.typography.bodyMedium,
            )
            return
        }

        // ---- Info akun ----
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(loggedIn.username, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${planLabel(loggedIn.plan)} · sampai ${formatExpiry(loggedIn.expiresAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // ---- Ubah kata sandi ----
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ubah Kata Sandi", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = oldPass,
                    onValueChange = { oldPass = it },
                    label = { Text("Kata sandi lama") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it },
                    label = { Text("Kata sandi baru (minimal 6 karakter)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPass,
                    onValueChange = { confirmPass = it },
                    label = { Text("Ulangi kata sandi baru") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (passStatus.isNotBlank()) Text(passStatus, style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = {
                        if (newPass.length < 6) {
                            passStatus = "Kata sandi baru minimal 6 karakter."
                            return@Button
                        }
                        if (newPass != confirmPass) {
                            passStatus = "Kata sandi baru tidak sama dengan ulangannya."
                            return@Button
                        }
                        passBusy = true
                        passStatus = "Menyimpan..."
                        scope.launch {
                            runCatching {
                                changePassword(username, oldPass, newPass)
                            }.onSuccess {
                                passStatus = "Kata sandi berhasil diubah. Pakai kata sandi baru saat masuk berikutnya."
                                oldPass = ""
                                newPass = ""
                                confirmPass = ""
                            }.onFailure {
                                passStatus = "Gagal: ${it.message}"
                            }
                            passBusy = false
                        }
                    },
                    enabled = !passBusy && oldPass.isNotBlank() && newPass.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (passBusy) "Menyimpan..." else "Ubah Kata Sandi") }
            }
        }

        // ---- Perpanjang masa aktif ----
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Perpanjang Masa Aktif", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pilih durasi, lalu ajukan ke owner. Owner menyetujui dari Panel Owner dan masa aktifmu langsung bertambah. Pembayaran diurus lewat chat owner.",
                    style = MaterialTheme.typography.bodyMedium,
                )

                Text("Durasi cepat:", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("7 Hari" to ("hari" to 7), "30 Hari" to ("hari" to 30)).forEach { (label, uc) ->
                        FilterChip(
                            selected = unit == uc.first && count == uc.second,
                            onClick = { unit = uc.first; count = uc.second; customCount = uc.second.toString() },
                            label = { Text(label) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("3 Bulan" to ("bulan" to 3), "6 Bulan" to ("bulan" to 6), "1 Tahun" to ("tahun" to 1)).forEach { (label, uc) ->
                        FilterChip(
                            selected = unit == uc.first && count == uc.second,
                            onClick = { unit = uc.first; count = uc.second; customCount = uc.second.toString() },
                            label = { Text(label) },
                        )
                    }
                }

                Text("Atau durasi sendiri:", style = MaterialTheme.typography.titleSmall)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = customCount,
                        onValueChange = {
                            customCount = it.filter { c -> c.isDigit() }.take(2)
                            customCount.toIntOrNull()?.let { n -> if (n > 0) count = n }
                        },
                        label = { Text("Jumlah") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(96.dp),
                    )
                    listOf("hari" to "Hari", "bulan" to "Bulan", "tahun" to "Tahun").forEach { (value, label) ->
                        FilterChip(
                            selected = unit == value,
                            onClick = { unit = value },
                            label = { Text(label) },
                        )
                    }
                }

                Text(
                    "Masa aktif baru sampai: ${formatExpiry(newExpiry)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (pending != null) {
                    val p = pending!!
                    Text(
                        "Permintaanmu (${durationLabel(p.unit, p.count)}) masih menunggu persetujuan owner. " +
                            "Tunggu owner menyetujui, atau hubungi owner untuk pembayaran.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (extStatus.isNotBlank()) Text(extStatus, style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = {
                        extBusy = true
                        extStatus = "Mengajukan..."
                        scope.launch {
                            runCatching {
                                requestExtension(username, unit, count)
                            }.onSuccess {
                                extStatus = "Permintaan perpanjang (${durationLabel(unit, count)}) terkirim ke owner."
                                runCatching { myExtendRequest(username) }.onSuccess { pending = it }
                            }.onFailure {
                                extStatus = "Gagal: ${it.message}"
                            }
                            extBusy = false
                        }
                    },
                    enabled = !extBusy && pending == null && count > 0,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (extBusy) "Mengajukan..." else "Ajukan Perpanjang (${durationLabel(unit, count)})") }

                if (OWNER_CONTACT_URL.isNotBlank()) {
                    OutlinedButton(
                        { openOwnerContact(context) },
                        Modifier.fillMaxWidth(),
                    ) { Text("Hubungi Owner (Pembayaran)") }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
