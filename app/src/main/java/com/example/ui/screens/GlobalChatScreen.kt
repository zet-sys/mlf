package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalNavSpace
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

    val isError = status.startsWith("Gagal")

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            // Ruang di bawah agar kolom tulis tidak tertutup navbar
            // mengambang (LocalNavSpace = tinggi navbar).
            .padding(bottom = LocalNavSpace.current + 12.dp)
            .imePadding(),
    ) {
        // Header: ikon + judul + tombol muat ulang.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Chat Global",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Ngobrol bareng semua user · dihapus tiap 00.00",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton({ load() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang chat")
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Tahan pesan untuk membalas, menyalin, atau menghapus. " +
                "Jaga sopan santun — owner bisa menghapus pesan yang melanggar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        if (username.isBlank()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Kamu belum masuk — pesan hanya bisa dibaca, tidak bisa dikirim.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (status.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isError) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        status,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (messages.isEmpty() && status.isBlank()) {
            // Keadaan kosong: jangan biarkan layar hitam polos.
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Box(
                        Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                    Text(
                        "Belum ada pesan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Jadilah yang pertama menyapa semua user!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp),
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
                            shape = if (mine) {
                                RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
                            } else {
                                RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
                            },
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = { actionTarget = msg },
                                ),
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        msg.username,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (mine) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else if (msg.isOwner) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    if (msg.isOwner) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(4.dp),
                                        ) {
                                            Text(
                                                "OWNER",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        formatChatTime(msg.createdAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mine) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                if (msg.replyUsername != null && msg.replyText != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            "↩ ${msg.replyUsername}: ${msg.replyText}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                                Text(
                                    msg.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (mine) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        val target = replyTarget
        if (target != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Membalas ${target.username}: ${target.message.take(60)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    IconButton({ replyTarget = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Batalkan balasan")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 500) input = it },
                placeholder = { Text("Tulis pesan...") },
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { send() },
                enabled = !busy && input.isNotBlank(),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Kirim")
            }
        }
        Text(
            "${input.length}/500",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}
