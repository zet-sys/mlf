package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val FALLBACK_TASK =
    "r68zl88mq72xq94j2d5p66bn2z9lrbx20njsbw2qsAvgmzr11lvfhAx9kl87pp6yqgx7c8vg7sfbqnrr42qb16v0gj8jl5s0kq1kgp26mdyjjspd8c5A2wk8b4Adbm6vf5tpwbqlqdr8A9tfn7vbqvy28ylphlxdl379psxpd8r70nzs3sk1"

private val SERVERS = listOf(1, 2, 3, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 24, 25)

private fun HttpURLConnection.bytes(): ByteArray = try {
    if (responseCode !in 200..299) error("Server membalas $responseCode")
    inputStream.readBytes()
} finally {
    disconnect()
}

private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 30000
    readTimeout = 180000
    setRequestProperty("User-Agent", "Mozilla/5.0")
}

private fun post(url: String, headers: Map<String, String>, fields: Map<String, String>, file: ByteArray?): ByteArray {
    val boundary = "----zyegram${System.currentTimeMillis()}"
    val body = ByteArrayOutputStream()
    fun write(text: String) = body.write(text.toByteArray())
    fields.forEach { (name, value) ->
        write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n")
    }
    if (file != null) {
        write("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"image.jpg\"\r\n")
        write("Content-Type: image/jpeg\r\n\r\n")
        body.write(file)
        write("\r\n")
    }
    write("--$boundary--\r\n")
    val conn = open(url)
    conn.requestMethod = "POST"
    conn.doOutput = true
    headers.forEach { (key, value) -> conn.setRequestProperty(key, value) }
    conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
    conn.outputStream.use { body.writeTo(it) }
    return conn.bytes()
}

/** Upscale lewat iLoveIMG (memakai token dari halaman web mereka). */
private fun upscale(image: ByteArray, scale: Int): ByteArray {
    val html = String(open("https://www.iloveimg.com/upscale-image").bytes())
    fun find(pattern: String) = Regex(pattern).find(html)?.groupValues?.get(1)
    val token = find("\"token\"\\s*:\\s*\"([^\"]+)\"") ?: error("Token tidak ditemukan")
    val csrf = find("name=\"csrf-token\"\\s+content=\"([^\"]+)\"") ?: error("CSRF tidak ditemukan")
    val task = find("ilovepdfConfig\\.taskId\\s*=\\s*['\"]([^'\"]+)") ?: FALLBACK_TASK
    val base = "https://api${SERVERS.random()}g.iloveimg.com/v1"
    val headers = mapOf(
        "Authorization" to "Bearer $token",
        "Origin" to "https://www.iloveimg.com/",
        "Cookie" to "_csrf=$csrf",
    )
    val upload = post(
        "$base/upload",
        headers,
        mapOf("name" to "image.jpg", "chunk" to "0", "chunks" to "1", "task" to task, "preview" to "1"),
        image,
    )
    val name = JSONObject(String(upload)).getString("server_filename")
    return post("$base/upscale", headers, mapOf("task" to task, "server_filename" to name, "scale" to "$scale"), null)
}

/** Baca foto dengan sisi terpanjang dibatasi supaya memori HP cukup. */
private fun loadPhoto(context: Context, uri: Uri, max: Int): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > max) {
                decoder.setTargetSize(info.size.width * max / longest, info.size.height * max / longest)
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Foto tidak terbaca")
    return decode(bytes, max)
}

private fun decode(bytes: ByteArray, max: Int): Bitmap {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    var sample = 1
    while (maxOf(options.outWidth, options.outHeight) / sample > max) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: error("Gambar tidak valid")
}

private fun savePhoto(context: Context, bytes: ByteArray): String {
    val name = "zyegram_hd_${System.currentTimeMillis()}.jpg"
    if (Build.VERSION.SDK_INT < 29) {
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), name)
        file.writeBytes(bytes)
        return file.absolutePath
    }
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ZyeGram")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Gagal membuat file")
    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Gagal menulis file")
    return "Galeri > ZyeGram"
}

@Composable
private fun BeforeAfter(before: Bitmap, after: Bitmap) {
    var split by remember(after) { mutableFloatStateOf(0.5f) }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(before.width.toFloat() / before.height)
            .clip(RoundedCornerShape(20.dp))
            .pointerInput(Unit) { detectTapGestures { split = (it.x / size.width).coerceIn(0f, 1f) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    split = (change.position.x / size.width).coerceIn(0f, 1f)
                    change.consume()
                }
            },
    ) {
        Image(after.asImageBitmap(), "Sesudah", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Image(
            before.asImageBitmap(),
            "Sebelum",
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    val x = size.width * split
                    clipRect(right = x) { this@drawWithContent.drawContent() }
                    drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 3.dp.toPx())
                    drawCircle(Color.White, 14.dp.toPx(), Offset(x, size.height / 2))
                },
            contentScale = ContentScale.FillBounds,
        )
        Text("Before", Modifier.align(Alignment.TopStart).padding(12.dp), color = Color.White)
        Text("After", Modifier.align(Alignment.TopEnd).padding(12.dp), color = Color.White)
    }
}

@Composable
fun EnhanceTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var result by remember { mutableStateOf<ByteArray?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableIntStateOf(2) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { loadPhoto(context, uri, 1500) } }
                    .onSuccess {
                        photo = it
                        result = null
                        preview = null
                        status = ""
                    }
                    .onFailure { status = "Foto tidak bisa dibuka" }
            }
        }
    }

    OutlinedButton(
        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Pilih Foto") }

    val source = photo ?: return
    val after = preview
    if (after != null) {
        BeforeAfter(source, after)
    } else {
        Image(source.asImageBitmap(), null, Modifier.fillMaxWidth().aspectRatio(source.width.toFloat() / source.height))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(2, 4).forEach { value ->
            FilterChip(selected = scale == value, onClick = { scale = value }, label = { Text("${value}x") })
        }
    }
    Button(
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            status = "Memproses, tunggu sebentar..."
            scope.launch {
                try {
                    val (bytes, image) = withContext(Dispatchers.IO) {
                        val input = ByteArrayOutputStream()
                        source.compress(Bitmap.CompressFormat.JPEG, 95, input)
                        val output = upscale(input.toByteArray(), scale)
                        output to decode(output, 2048)
                    }
                    result = bytes
                    preview = image
                    status = "Selesai. Geser gambar untuk membandingkan."
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status = "Gagal: ${e.message}"
                }
                busy = false
            }
        },
    ) { Text(if (busy) "Memproses..." else "Enhance") }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.onBackground)
    result?.let { bytes ->
        FilledTonalButton(
            onClick = {
                scope.launch {
                    val message = runCatching { withContext(Dispatchers.IO) { savePhoto(context, bytes) } }
                        .fold({ "Tersimpan: $it" }, { "Gagal menyimpan" })
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Download Hasil") }
    }
}
