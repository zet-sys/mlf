package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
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

    // Nama owner yang sedang masuk (dari sesi login).
    val context = LocalContext.current
    val ownerName = remember {
        context.getSharedPreferences("auth", Context.MODE_PRIVATE)
            .getString("username", "").orEmpty().ifBlank { "Zyexe" }
    }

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
        // Header: avatar owner + judul + tutup.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    ownerName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Panel Owner",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    "Masuk sebagai $ownerName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton({ authViewModel.clearOwnerMessage(); onClose() }) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup")
            }
        }

        // Kartu ringkasan: menunggu / perpanjang / aktif.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatCard(
                icon = Icons.Rounded.HourglassEmpty,
                count = pending.size,
                label = "Menunggu",
                modifier = Modifier.weight(1f),
            )
            StatCard(
                icon = Icons.Rounded.Autorenew,
                count = requests.size,
                label = "Perpanjang",
                modifier = Modifier.weight(1f),
            )
            StatCard(
                icon = Icons.Rounded.Group,
                count = active.size,
                label = "Akun Aktif",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp + LocalNavSpace.current,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (message != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            message!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            // --- Menunggu aktivasi ---
            item {
                SectionHeader(
                    icon = Icons.Rounded.HourglassEmpty,
                    title = "Menunggu Aktivasi",
                    count = pending.size,
                    onRefresh = { authViewModel.loadAccounts() },
                )
            }
            if (pending.isEmpty()) {
                item { SectionEmpty("Tidak ada akun yang menunggu aktivasi.") }
            }
            items(pending, key = { it.username }) { acc ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountRow(
                            name = acc.username,
                            subtitle = "Daftar ${formatExpiry(acc.createdAt)}",
                            statusLabel = "Menunggu",
                            statusContainer = MaterialTheme.colorScheme.tertiaryContainer,
                            statusText = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            "Aktifkan dengan durasi:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("hari" to "Harian", "bulan" to "Bulanan", "tahun" to "Tahunan").forEach { (unit, label) ->
                                FilledTonalButton(
                                    { authViewModel.activateAccount(acc.username, unit, 1) },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                ) { Text(label) }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                DurationPicker(
                                    actionLabel = "Aktifkan (durasi sendiri)",
                                    enabled = !busy,
                                ) { unit, count -> authViewModel.activateAccount(acc.username, unit, count) }
                            }
                        }
                        TextButton(
                            { confirmDelete = acc.username },
                            enabled = !busy,
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tolak / Hapus")
                        }
                    }
                }
            }

            // --- Permintaan perpanjang ---
            item {
                SectionHeader(
                    icon = Icons.Rounded.Autorenew,
                    title = "Permintaan Perpanjang",
                    count = requests.size,
                    onRefresh = { authViewModel.loadExtendRequests() },
                )
            }
            if (requests.isEmpty()) {
                item { SectionEmpty("Tidak ada permintaan perpanjang yang menunggu.") }
            }
            items(requests, key = { it.id }) { req ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountRow(
                            name = req.username,
                            subtitle = "Minta perpanjang ${durationLabel(req.unit, req.count)} · diajukan ${formatExpiry(req.createdAtMillis)}",
                            statusLabel = "Perpanjang",
                            statusContainer = MaterialTheme.colorScheme.secondaryContainer,
                            statusText = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                { authViewModel.approveExtendRequest(req) },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Setujui") }
                            FilledTonalButton(
                                { authViewModel.rejectExtendRequest(req) },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Tolak") }
                        }
                    }
                }
            }

            // --- Akun aktif ---
            item {
                SectionHeader(
                    icon = Icons.Rounded.Group,
                    title = "Akun Aktif",
                    count = active.size,
                )
            }
            if (active.isEmpty()) {
                item { SectionEmpty("Belum ada akun aktif.") }
            }
            items(active, key = { it.username }) { acc ->
                val expired = acc.expiresAt <= System.currentTimeMillis()
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountRow(
                            name = acc.username,
                            subtitle = "${planLabel(acc.plan)} · sampai ${formatExpiry(acc.expiresAt)}",
                            statusLabel = if (expired) "Habis" else "Aktif",
                            statusContainer = if (expired) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            statusText = if (expired) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                DurationPicker(
                                    actionLabel = "Perpanjang",
                                    enabled = !busy,
                                ) { unit, count -> authViewModel.extendAccount(acc.username, unit, count) }
                            }
                        }
                        TextButton(
                            { confirmDelete = acc.username },
                            enabled = !busy,
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hapus")
                        }
                    }
                }
            }
        }
    }
}

/** Kartu angka ringkasan di atas panel owner. */
@Composable
private fun StatCard(
    icon: ImageVector,
    count: Int,
    label: String,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier,
    ) {
        Column(
            Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Judul seksi dengan ikon, hitungan, dan tombol muat ulang. */
@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    count: Int,
    onRefresh: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(8.dp))
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        if (onRefresh != null) {
            IconButton(onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang")
            }
        }
    }
}

/** Baris akun: avatar huruf awal + nama + subjudul + chip status. */
@Composable
private fun AccountRow(
    name: String,
    subtitle: String,
    statusLabel: String,
    statusContainer: androidx.compose.ui.graphics.Color,
    statusText: androidx.compose.ui.graphics.Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            color = statusContainer,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                statusLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = statusText,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/** Teks kosong untuk seksi yang tidak ada isinya. */
@Composable
private fun SectionEmpty(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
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
            modifier = Modifier.fillMaxWidth(),
        ) { Text(actionLabel) }
    }
}
