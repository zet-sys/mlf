package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Chat Global — ngobrol bareng semua user aplikasi.
 *
 * Pesan tersimpan di Supabase (tabel global_chat_messages) dan
 * diambil ulang tiap 4 detik (polling). Bisa:
 *  - kirim pesan (max 500 karakter, 1 pesan / 3 detik),
 *  - balas pesan (tap lama > Balas),
 *  - hapus pesan sendiri (tap lama > Hapus); owner boleh hapus
 *    pesan siapa pun.
 *
 * Jaga sopan santun: tidak ada filter kata otomatis — pesan yang
 * melanggar dihapus owner secara manual.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlobalChatScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    // Username + status owner dari sesi login (disimpan AuthViewModel
    // di SharedPreferences "auth").
    val prefs = remember {
        context.getSharedPreferences("auth", Context.MODE_PRIVATE)
    }
    val username = prefs.getString("username", "").orEmpty()
    val isOwner = prefs.getBoolean("isOwner", false)

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var actionTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var confirmDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var lastSentAt by remember { mutableStateOf(0L) }
    val listState = rememberLazyListState()

    fun friendlyError(e: Throwable): String {
        val msg = e.message.orEmpty()
        return if (msg.contains("PGRST205") || msg.contains("Could not find the table")) {
            "Tabel chat belum dibuat di Supabase. Owner harus menjalankan " +
                "supabase_chat_account.sql di Supabase SQL Editor dulu, lalu buka lagi."
        } else {
            "Gagal memuat chat: $msg"
        }
    }

    fun load() {
        scope.launch {
            runCatching { fetchChatMessages() }
                .onSuccess { messages = it }
                .onFailure { status = friendlyError(it) }
        }
    }

    // Polling tiap 4 detik selama layar ini terbuka.
    LaunchedEffect(Unit) {
        load()
        while (true) {
            delay(4000)
            runCatching { fetchChatMessages() }.onSuccess { messages = it }
        }
    }

    // Otomatis gulir ke pesan terbaru.
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.size - 1)
        }
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty()) return
        if (text.length > 500) {
            status = "Pesan maksimal 500 karakter."
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastSentAt < 3000) {
            status = "Tunggu sebentar sebelum kirim lagi."
            return
        }
        if (username.isBlank()) {
            status = "Kamu belum masuk. Masuk dulu untuk chat."
            return
        }
        lastSentAt = now
        busy = true
        val target = replyTarget
        scope.launch {
            runCatching {
                sendChatMessage(username, text, isOwner, target)
            }.onSuccess { sent ->
                messages = messages + sent
                input = ""
                replyTarget = null
                status = ""
            }.onFailure {
                status = "Gagal mengirim: ${it.message}"
            }
            busy = false
        }
    }

    fun deleteMessage(msg: ChatMessage) {
        scope.launch {
            runCatching { deleteChatMessage(msg.id, username) }
                .onSuccess {
                    messages = messages.filter { it.id != msg.id }
                    status = "Pesan dihapus."
                }
                .onFailure { status = "Gagal menghapus: ${it.message}" }
        }
    }

    val action = actionTarget
    if (action != null) {
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text("Pesan dari ${action.username}") },
            text = { Text(action.message) },
            confirmButton = {
                Column {
                    TextButton({
                        replyTarget = action
                        actionTarget = null
                    }) { Text("Balas") }
                    TextButton({
                        clipboard.setText(AnnotatedString(action.message))
                        Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
                        actionTarget = null
                    }) { Text("Salin") }
                    if (action.username == username || isOwner) {
                        TextButton({
                            confirmDelete = action
                            actionTarget = null
                        }) { Text("Hapus") }
                    }
                }
            },
            dismissButton = {
                TextButton({ actionTarget = null }) { Text("Batal") }
            },
        )
    }

    val toDelete = confirmDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hapus pesan?") },
            text = { Text("Pesan ini akan hilang untuk semua orang.") },
            confirmButton = {
                TextButton({
                    deleteMessage(toDelete)
                    confirmDelete = null
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton({ confirmDelete = null }) { Text("Batal") }
            },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Text("Chat Global", style = MaterialTheme.typography.titleMedium)
        Text(
            "Ngobrol bareng semua user. Tahan pesan untuk membalas, menyalin, atau menghapus. " +
                "Jaga sopan santun — owner bisa menghapus pesan yang melanggar. " +
                "Riwayat chat dihapus otomatis tiap jam 00.00.",
            style = MaterialTheme.typography.bodySmall,
        )
        if (username.isBlank()) {
            Text(
                "Kamu belum masuk — pesan hanya bisa dibaca, tidak bisa dikirim.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                val mine = msg.username == username
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (mine) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { actionTarget = msg },
                            ),
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    msg.username,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (msg.isOwner) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                if (msg.isOwner) {
                                    Text(
                                        "OWNER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    formatChatTime(msg.createdAtMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (msg.replyUsername != null && msg.replyText != null) {
                                Text(
                                    "↩ ${msg.replyUsername}: ${msg.replyText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Text(msg.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (status.isNotBlank()) {
            Text(status, style = MaterialTheme.typography.bodySmall)
        }

        val target = replyTarget
        if (target != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Membalas ${target.username}: ${target.message.take(60)}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                IconButton({ replyTarget = null }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Batalkan balasan")
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 500) input = it },
                label = { Text("Tulis pesan...") },
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { send() },
                enabled = !busy && input.isNotBlank(),
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Kirim")
            }
        }
        Text(
            "${input.length}/500",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
