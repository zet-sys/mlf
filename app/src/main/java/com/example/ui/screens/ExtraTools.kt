package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Jalankan pekerjaan berat di latar dan tampilkan hasilnya sebagai teks. */
@Composable
private fun PickAndRun(button: String, mime: String, work: (Context, List<Uri>) -> String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            status = "Memproses..."
            scope.launch {
                status = runCatching { withContext(Dispatchers.IO) { work(context, uris) } }
                    .getOrElse { "Gagal: ${it.message}" }
            }
        }
    }
    Action(button) { picker.launch(mime) }
    if (status.isNotBlank()) Info(status)
}

private fun readPhoto(context: Context, uri: Uri): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: error("Foto tidak terbaca")
}

private fun makePdf(context: Context, uris: List<Uri>): String {
    val document = PdfDocument()
    val name = "zyegram_${System.currentTimeMillis()}.pdf"
    try {
        uris.forEachIndexed { index, uri ->
            val bitmap = readPhoto(context, uri)
            val page = document.startPage(PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create())
            page.canvas.drawBitmap(bitmap, 0f, 0f, null)
            document.finishPage(page)
        }
        if (Build.VERSION.SDK_INT < 29) {
            val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), name)
            file.outputStream().use { document.writeTo(it) }
            return "Tersimpan di ${file.absolutePath}"
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
        }
        val target = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Gagal membuat file")
        context.contentResolver.openOutputStream(target)?.use { document.writeTo(it) } ?: error("Gagal menulis file")
        return "Tersimpan di Download/$name"
    } finally {
        document.close()
    }
}

@Composable
fun PdfTool() {
    Info("Pilih satu atau beberapa foto, tiap foto jadi satu halaman.")
    PickAndRun("Pilih Foto", "image/*", ::makePdf)
}

@Composable
fun FrameTool() {
    var second by remember { mutableStateOf("1") }
    Input(second, "Ambil gambar pada detik ke") { second = it }
    PickAndRun("Pilih Video", "video/*") { context, uris ->
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uris.first())
            val micros = ((second.toDoubleOrNull() ?: 0.0) * 1_000_000).toLong()
            val frame = retriever.getFrameAtTime(micros, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: error("Frame tidak ditemukan")
            val temp = File(context.cacheDir, "frame.jpg")
            temp.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            "Tersimpan di " + saveFile(context, temp, "zyegram_frame_${System.currentTimeMillis()}.jpg", "image/jpeg", false)
        } finally {
            retriever.release()
        }
    }
}

@Composable
fun UnitTool() {
    var value by remember { mutableStateOf("") }
    Input(value, "Angka") { value = it }
    val n = value.replace(',', '.').toDoubleOrNull() ?: return
    fun f(x: Double) = String.format(Locale.US, "%.3f", x)
    Info("$n km = ${f(n * 0.621371)} mil")
    Info("$n m = ${f(n * 3.28084)} kaki")
    Info("$n cm = ${f(n / 2.54)} inci")
    Info("$n kg = ${f(n * 2.20462)} pon")
    Info("$n °C = ${f(n * 9 / 5 + 32)} °F = ${f(n + 273.15)} K")
    Info("$n GB = ${f(n * 1024)} MB")
}

@Composable
fun HashTool() {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    Input(text, "Teks", 3) { text = it }
    if (text.isEmpty()) return
    listOf("MD5", "SHA-1", "SHA-256").forEach { algorithm ->
        val hash = MessageDigest.getInstance(algorithm).digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        Info("$algorithm: $hash")
        TextButton({ copyText(context, hash) }) { Text("Salin $algorithm") }
    }
}

private val morse = mapOf(
    'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.", 'G' to "--.", 'H' to "....",
    'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.",
    'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-", 'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-",
    'Y' to "-.--", 'Z' to "--..", '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
    '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----.",
)

@Composable
fun MorseTool() {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    Input(text, "Teks atau kode morse (pisah kata dengan /)", 3) { text = it }
    Action("Teks ke Morse") {
        result = text.uppercase().split(" ").joinToString(" / ") { word ->
            word.mapNotNull { morse[it] }.joinToString(" ")
        }
    }
    Action("Morse ke Teks") {
        val reverse = morse.entries.associate { it.value to it.key }
        result = text.trim().split("/").joinToString(" ") { word ->
            word.trim().split(" ").mapNotNull { reverse[it] }.joinToString("")
        }
    }
    if (result.isNotBlank()) {
        Info(result)
        TextButton({ copyText(context, result) }) { Text("Salin") }
    }
}

@Composable
fun ColorTool() {
    val context = LocalContext.current
    var r by remember { mutableFloatStateOf(46f) }
    var g by remember { mutableFloatStateOf(144f) }
    var b by remember { mutableFloatStateOf(255f) }
    val hex = "#%02X%02X%02X".format(r.toInt(), g.toInt(), b.toInt())
    Box(Modifier.fillMaxWidth().height(120.dp).background(Color(r.toInt(), g.toInt(), b.toInt())))
    Info("$hex · rgb(${r.toInt()}, ${g.toInt()}, ${b.toInt()})")
    Slider(r, { r = it }, valueRange = 0f..255f)
    Slider(g, { g = it }, valueRange = 0f..255f)
    Slider(b, { b = it }, valueRange = 0f..255f)
    Action("Salin HEX") { copyText(context, hex) }
}

@Composable
fun SplitTool() {
    var total by remember { mutableStateOf("") }
    var people by remember { mutableStateOf("") }
    Input(total, "Total tagihan (angka saja)") { total = it }
    Input(people, "Jumlah orang") { people = it }
    val t = total.toDoubleOrNull()
    val p = people.toIntOrNull()
    if (t != null && p != null && p > 0) Info(String.format(Locale("id"), "Per orang: Rp%,.0f", kotlin.math.ceil(t / p)))
}

@Composable
fun AgeTool() {
    var date by remember { mutableStateOf("") }
    Input(date, "Tanggal lahir (dd-mm-yyyy)") { date = it }
    if (date.length != 10) return
    val birth = runCatching {
        val format = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply { isLenient = false }
        Calendar.getInstance().apply { time = format.parse(date)!! }
    }.getOrNull()
    val now = Calendar.getInstance()
    if (birth == null || birth.after(now)) {
        Info("Tanggal tidak valid")
        return
    }
    var years = now.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
    if (now.get(Calendar.DAY_OF_YEAR) < birth.get(Calendar.DAY_OF_YEAR)) years--
    val days = (now.timeInMillis - birth.timeInMillis) / 86_400_000
    Info("Umur: $years tahun ($days hari)")
}

@Composable
fun CompassTool() {
    val context = LocalContext.current
    var degree by remember { mutableStateOf<Int?>(null) }
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val matrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                val angles = SensorManager.getOrientation(matrix, FloatArray(3))
                degree = ((Math.toDegrees(angles[0].toDouble()) + 360) % 360).toInt()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }
    if (sensor == null) {
        Info("HP ini tidak punya sensor kompas")
        return
    }
    val value = degree ?: return
    val direction = listOf("Utara", "Timur Laut", "Timur", "Tenggara", "Selatan", "Barat Daya", "Barat", "Barat Laut")[((value + 22) / 45) % 8]
    Text("$value° $direction", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
}
