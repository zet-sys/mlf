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
import java.io.File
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Enhance sekarang 100% offline — lihat OfflineEnhancer.kt.
// Mode AI Real-ESRGAN dicopot SEMENTARA (2027-01-02): library AI-nya
// (tensorflow-lite, lalu LiteRT) bikin build GitHub Actions gagal
// 5x berturut-turut di processDebugMainManifest (AGP 9). Tanpa library
// AI, build kembali ke kondisi yang terbukti sukses (run #29-#31).
// Kode AI disimpan di git history (commit 1d47c9b) dan bisa
// dikembalikan nanti dengan runtime yang sudah terbukti build-nya.
// Dulu: upscale lewat iLoveIMG (scrape token + CSRF dari halaman web
// mereka, lalu POST ke api*.iloveimg.com). Itu yang bikin sering gagal:
// web mereka berubah sedikit saja, token / taskId / server-nya berubah,
// langsung "Token tidak ditemukan" / HTTP 403 / timeout — dan kita tidak
// bisa mengontrolnya. Sekarang tidak ada lagi request ke web orang lain:
// upscale + unsharp mask + kontras dikerjakan di HP sendiri, jadi selalu
// jalan, bahkan tanpa internet. Trade-off jujur: ini mempertajam detail
// yang sudah ada, bukan AI yang menciptakan detail baru seperti Remini.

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
    var sharpness by remember { mutableFloatStateOf(1.0f) }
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
    Text(
        "Enhance offline di HP — tanpa server, tanpa internet, selalu jalan.",
        style = MaterialTheme.typography.bodySmall,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(2, 4).forEach { value ->
            FilterChip(selected = scale == value, onClick = { scale = value }, label = { Text("${value}x") })
        }
    }
    Text("Ketajaman: ${"%.1f".format(sharpness)}", style = MaterialTheme.typography.bodySmall)
    Slider(
        value = sharpness,
        onValueChange = { sharpness = it },
        valueRange = 0.5f..1.5f,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            status = "Memproses offline di HP, tunggu sebentar..."
            scope.launch {
                try {
                    val (bytes, image) = withContext(Dispatchers.IO) {
                        val enhanced = OfflineEnhancer.enhance(source, scale, sharpness)
                        val output = OfflineEnhancer.toJpeg(enhanced, 95)
                        output to decode(output, 4096)
                    }
                    result = bytes
                    preview = image
                    status = "Selesai (offline). Geser gambar untuk membandingkan."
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
