package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun Info(text: String) = Text(text, color = MaterialTheme.colorScheme.onBackground)

@Composable
internal fun Input(value: String, label: String, lines: Int = 1, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, minLines = lines)
}

@Composable
internal fun Action(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth(), enabled = enabled) { Text(text) }
}

internal fun copyText(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("ZyeGram", text))
    Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
}

/** Simpan ke folder umum ZyeGram (Android 10+), atau folder aplikasi di bawahnya. */
internal fun saveFile(context: Context, source: File, name: String, mime: String, audio: Boolean): String {
    val folder = if (audio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_PICTURES
    if (Build.VERSION.SDK_INT < 29) {
        val target = File(context.getExternalFilesDir(folder), name)
        source.copyTo(target, overwrite = true)
        return target.absolutePath
    }
    val collection = if (audio) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/ZyeGram")
    }
    val uri = context.contentResolver.insert(collection, values) ?: error("Gagal membuat file")
    context.contentResolver.openOutputStream(uri)?.use { out -> source.inputStream().use { it.copyTo(out) } }
        ?: error("Gagal menulis file")
    return "$folder/ZyeGram/$name"
}

private fun compress(context: Context, uri: Uri, quality: Int): String {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 4096) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: error("Foto tidak terbaca")
    val bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
    val temp = File(context.cacheDir, "compress.jpg").apply { writeBytes(bytes) }
    val path = saveFile(context, temp, "zyegram_kecil_${System.currentTimeMillis()}.jpg", "image/jpeg", false)
    return "${bytes.size / 1024} KB, tersimpan di $path"
}

@Composable
fun CompressTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var quality by remember { mutableFloatStateOf(70f) }
    var status by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            status = "Memproses..."
            scope.launch {
                status = runCatching { withContext(Dispatchers.IO) { compress(context, uri, quality.toInt()) } }
                    .getOrElse { "Gagal: ${it.message}" }
            }
        }
    }
    Info("Kualitas: ${quality.toInt()}%")
    Slider(quality, { quality = it }, valueRange = 10f..95f)
    Action("Pilih Foto & Kompres") { picker.launch("image/*") }
    if (status.isNotBlank()) Info(status)
}

private fun extractAudio(context: Context, uri: Uri): String {
    val temp = File(context.cacheDir, "audio.m4a")
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    try {
        extractor.setDataSource(context, uri, null)
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: error("Video ini tidak punya suara")
        val format = extractor.getTrackFormat(track)
        if (format.getString(MediaFormat.KEY_MIME) != MediaFormat.MIMETYPE_AUDIO_AAC) error("Format audio belum didukung")
        extractor.selectTrack(track)
        val output = MediaMuxer(temp.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = output
        val index = output.addTrack(format)
        output.start()
        val buffer = ByteBuffer.allocate(1 shl 20)
        val info = MediaCodec.BufferInfo()
        while (true) {
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            info.set(0, size, extractor.sampleTime, MediaCodec.BUFFER_FLAG_KEY_FRAME)
            output.writeSampleData(index, buffer, info)
            extractor.advance()
        }
        output.stop()
    } finally {
        runCatching { muxer?.release() }
        extractor.release()
    }
    return "Tersimpan di " + saveFile(context, temp, "zyegram_${System.currentTimeMillis()}.m4a", "audio/mp4", true)
}

@Composable
fun AudioTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            status = "Memproses..."
            scope.launch {
                status = runCatching { withContext(Dispatchers.IO) { extractAudio(context, uri) } }
                    .getOrElse { "Gagal: ${it.message}" }
            }
        }
    }
    Action("Pilih Video") { picker.launch("video/*") }
    if (status.isNotBlank()) Info(status)
}

@Composable
fun Base64Tool() {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    Input(text, "Teks", 3) { text = it }
    Action("Encode") { result = Base64.encodeToString(text.toByteArray(), Base64.NO_WRAP) }
    Action("Decode") {
        result = runCatching { String(Base64.decode(text.trim(), Base64.DEFAULT)) }.getOrDefault("Bukan Base64 yang valid")
    }
    if (result.isNotBlank()) {
        Info(result)
        Action("Salin hasil") { copyText(context, result) }
    }
}

@Composable
fun CounterTool() {
    var text by remember { mutableStateOf("") }
    Input(text, "Tempel teks", 5) { text = it }
    val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
    Info("$words kata · ${text.length} karakter · ${if (text.isEmpty()) 0 else text.lines().size} baris")
}

@Composable
fun DiscountTool() {
    var price by remember { mutableStateOf("") }
    var discount by remember { mutableStateOf("") }
    Input(price, "Harga awal (angka saja)") { price = it }
    Input(discount, "Diskon (%)") { discount = it }
    val p = price.toDoubleOrNull()
    val d = discount.toDoubleOrNull()
    if (p != null && d != null && d in 0.0..100.0) {
        val saved = p * d / 100
        Info(String.format(Locale("id"), "Bayar Rp%,.0f (hemat Rp%,.0f)", p - saved, saved))
    }
}

@Composable
fun PickerTool() {
    var text by remember { mutableStateOf("") }
    var winner by remember { mutableStateOf("") }
    Input(text, "Satu pilihan per baris", 5) { text = it }
    val choices = text.lines().filter { it.isNotBlank() }
    Action("Acak", choices.size > 1) { winner = choices.random() }
    if (winner.isNotBlank()) Text(winner, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
fun StopwatchTool() {
    var running by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(running) {
        val start = android.os.SystemClock.elapsedRealtime() - elapsed
        while (running) {
            elapsed = android.os.SystemClock.elapsedRealtime() - start
            delay(30)
        }
    }
    Text(
        String.format(Locale.US, "%02d:%02d.%02d", elapsed / 60000, elapsed / 1000 % 60, elapsed / 10 % 100),
        style = MaterialTheme.typography.displayMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Action(if (running) "Berhenti" else "Mulai") { running = !running }
    Action("Reset", !running) { elapsed = 0L }
}

@Composable
fun TorchTool() {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    val id = remember {
        runCatching {
            manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
    var on by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { if (id != null) runCatching { manager.setTorchMode(id, false) } }
    }
    if (id == null) {
        Info("HP ini tidak punya flash")
        return
    }
    Action(if (on) "Matikan Senter" else "Nyalakan Senter") {
        if (runCatching { manager.setTorchMode(id, !on) }.isSuccess) on = !on
    }
}

@Composable
fun DeviceTool() {
    val storage = remember { StatFs(Environment.getDataDirectory().path) }
    val gb = 1024.0 * 1024 * 1024
    Info("Merek: ${Build.MANUFACTURER}")
    Info("Model: ${Build.MODEL}")
    Info("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    Info("Arsitektur: ${Build.SUPPORTED_ABIS.joinToString()}")
    Info(String.format(Locale.US, "Penyimpanan kosong: %.1f / %.1f GB", storage.availableBytes / gb, storage.totalBytes / gb))
}
