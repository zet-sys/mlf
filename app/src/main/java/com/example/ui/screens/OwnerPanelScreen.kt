package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AuthViewModel
import com.example.ui.components.LocalNavSpace

/** Panel owner: aktifkan akun yang pending (pilih durasi), perpanjang,
 *  dan hapus akun. */
@Composable
fun OwnerPanelScreen(authViewModel: AuthViewModel, onClose: () -> Unit) {
    val accounts by authViewModel.accounts.collectAsStateWithLifecycle()
    val requests by authViewModel.extendRequests.collectAsStateWithLifecycle()
    val busy by authViewModel.busy.collectAsStateWithLifecycle()
    val message by authViewModel.ownerMessage.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val pending = accounts.filter { it.isPending }
    val active = accounts.filter { !it.isPending }

    LaunchedEffect(Unit) {
        authViewModel.loadAccounts()
        authViewModel.loadExtendRequests()
    }

    if (confirmDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hapus akun?") },
            text = { Text("Akun $confirmDelete akan dihapus dan tidak bisa masuk lagi.") },
            confirmButton = {
                TextButton({
                    authViewModel.deleteAccount(confirmDelete!!)
                    confirmDelete = null
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Batal") } },
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Panel Owner",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp),
            )
            IconButton({ authViewModel.clearOwnerMessage(); onClose() }) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup")
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp + LocalNavSpace.current,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Masuk sebagai Zyexe (Owner). Aktifkan akun yang pending dengan memilih durasinya.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (message != null) {
                item { Text(message!!, style = MaterialTheme.typography.bodyMedium) }
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Menunggu Aktivasi (${pending.size})", style = MaterialTheme.typography.titleMedium)
                    IconButton({ authViewModel.loadAccounts() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang")
                    }
                }
            }
            // Permintaan perpanjang dari user (Kelola Akun > Perpanjang).
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Permintaan Perpanjang (${requests.size})", style = MaterialTheme.typography.titleMedium)
                    IconButton({ authViewModel.loadExtendRequests() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang permintaan")
                    }
                }
                if (requests.isEmpty()) {
                    Text(
                        "Tidak ada permintaan perpanjang yang menunggu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(requests, key = { it.id }) { req ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(req.username, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Minta perpanjang ${durationLabel(req.unit, req.count)} · diajukan ${formatExpiry(req.createdAtMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                { authViewModel.approveExtendRequest(req) },
                                enabled = !busy,
                            ) { Text("Setujui") }
                            FilledTonalButton(
                                { authViewModel.rejectExtendRequest(req) },
                                enabled = !busy,
                            ) { Text("Tolak") }
                        }
                    }
                }
            }
            items(pending, key = { it.username }) { acc ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(acc.username, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Daftar ${formatExpiry(acc.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text("Aktifkan dengan durasi:", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("hari" to "Harian", "bulan" to "Bulanan", "tahun" to "Tahunan").forEach { (unit, label) ->
                                Button(
                                    { authViewModel.activateAccount(acc.username, unit, 1) },
                                    enabled = !busy,
                                ) { Text(label) }
                            }
                        }
                        DurationPicker(
                            actionLabel = "Aktifkan (durasi sendiri)",
                            enabled = !busy,
                        ) { unit, count -> authViewModel.activateAccount(acc.username, unit, count) }
                        TextButton(
                            { confirmDelete = acc.username },
                            enabled = !busy,
                        ) { Text("Tolak / Hapus") }
                    }
                }
            }
            item {
                Text("Akun Aktif (${active.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(active, key = { it.username }) { acc ->
                val expired = acc.expiresAt <= System.currentTimeMillis()
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(acc.username, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${planLabel(acc.plan)} · sampai ${formatExpiry(acc.expiresAt)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            if (expired) "Habis" else "Aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (expired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                        DurationPicker(
                            actionLabel = "Perpanjang",
                            enabled = !busy,
                        ) { unit, count -> authViewModel.extendAccount(acc.username, unit, count) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                { confirmDelete = acc.username },
                                enabled = !busy,
                            ) { Text("Hapus") }
                        }
                    }
                }
            }
        }
    }
}

/** Input durasi sendiri: jumlah + satuan (Hari/Bulan/Tahun). */
@Composable
private fun DurationPicker(
    actionLabel: String,
    enabled: Boolean,
    onConfirm: (unit: String, count: Int) -> Unit,
) {
    var amount by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("bulan") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { c -> c.isDigit() }.take(4) },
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
        Button(
            {
                val n = amount.toIntOrNull() ?: 0
                if (n > 0) onConfirm(unit, n)
            },
            enabled = enabled,
        ) { Text(actionLabel) }
    }
}
