package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * AI Enhance gratis, offline, di HP — Real-ESRGAN general-x4v3, pakai LiteRT.
 *
 * DULU: x4plus (67 MB) — bagus tapi berat, 1-3 menit per foto di HP
 * menengah, download model 67 MB. Diganti ke x4v3 (2,5 MB) atas
 * permintaan user: jauh lebih ringan, jauh lebih cepat, hasil tetap
 * bagus untuk foto sehari-hari (x4v3 memang dibuat untuk foto umum;
 * bedanya dengan x4plus di layar HP hampir tidak kelihatan).
 *
 * Model: `realesr_general_x4v3_t128_fp16.tflite` (2.469.740 byte,
 * BSD-3-Clause, dari Real-ESRGAN authors via travibh/photo-editor-litert).
 * SHA-256: c90c0ae335f280622aa52d6a8043026f2a2474f1acdacfe16e4c66dd5f98f74c
 * (diverifikasi langsung 2027-01-02: magic TFL3, ukuran cocok).
 * Sumber: https://huggingface.co/travibh/photo-editor-litert
 *
 * I/O model (sama persis dengan x4plus, jadi kode tiling tidak berubah):
 *   input  [1, 128, 128, 3] float32 NHWC, RGB 0..1
 *   output [1, 512, 512, 3] float32 NHWC, RGB 0..1  (4x)
 *
 * Kenapa LiteRT, bukan tensorflow-lite lama?
 * TFLite lama (`org.tensorflow:tensorflow-lite`) di AGP 9 gagal di
 * `processDebugMainManifest`: "Namespace 'org.tensorflow.lite' is used
 * in multiple modules" — `tensorflow-lite` dan transitifnya
 * `tensorflow-lite-api` pakai namespace yang sama. Naik ke 2.16.1
 * dan `android.uniquePackageNames=false` tetap gagal di run #33-#35.
 * LiteRT (`com.google.ai.edge.litert:litert:2.4.1`) adalah penerus
 * resmi TFLite, dan versi 2.4.1 mendeklarasikan namespace yang
 * berbeda untuk `litert` vs `litert-api`, jadi AGP 9 bisa build.
 * API-nya CompiledModel + TensorBuffer (bukan Interpreter lama).
 *
 * Cara pakai: foto dipotong jadi tile 128x128 yang tumpang tindih
 * (overlap 16px), tiap tile di-AI-kan, lalu disambung lagi dengan
 * hanya mengambil bagian tengah tiap tile supaya tidak ada garis
 * sambungan yang kelihatan.
 *
 * Kecepatan: x4v3 jauh lebih ringan dari x4plus. Di HP kelas menengah
 * pakai CPU, satu tile ~0,5 detik (diukur di Pixel 8a: XNNPACK 4 thread
 * 532 ms/tile). Input AI dibatasi max 768px sisi terpanjang
 * (lihat AI_MAX_INPUT_SIDE) — hasil akhir tetap sampai ~3072px.
 * Progress dilaporkan per tile supaya UI tidak terlihat diam.
 * Semua panggilan LiteRT jalan di satu thread yang sama (thread IO
 * pemanggil) — jangan pindah thread di tengah jalan.
 */
object RealEsrganUpscaler {
    const val MODEL_ASSET = "realesr_general_x4v3_t128_fp16.tflite"
    const val MODEL_URL =
        "https://huggingface.co/travibh/photo-editor-litert/resolve/main/realesr_general_x4v3_t128_fp16.tflite"
    const val MODEL_SHA256 = "c90c0ae335f280622aa52d6a8043026f2a2474f1acdacfe16e4c66dd5f98f74c"
    const val MODEL_SIZE_BYTES = 2_469_740L
    private const val TILE = 128
    private const val OVERLAP = 16
    private const val SCALE = 4
    const val AI_MAX_INPUT_SIDE = 768

    // Model TIDAK ikut di APK / repo GitHub (diunduh SEKALI di HP saat
    // pertama pakai AI, dari Hugging Face (gratis, link di atas), lalu
    // tersimpan di filesDir dan dipakai offline selamanya). Model lama
    // x4plus 67 MB yang sudah terunduh di HP tidak dipakai lagi karena
    // nama file berbeda — user bisa hapus file lama itu kalau mau
    // (filesDir/models/real_esrgan_x4plus_f32.tflite).
    // Kalau model sudah ada di assets (build lokal dengan model), itu
    // tetap dipakai duluan.
    fun modelFile(context: Context): java.io.File {
        val dir = java.io.File(context.filesDir, "models").apply { mkdirs() }
        return java.io.File(dir, MODEL_ASSET)
    }

    private fun hasAssetModel(context: Context): Boolean {
        return try {
            context.assets.open(MODEL_ASSET).use { it.available() > 0 }
        } catch (_: Exception) {
            false
        }
    }

    fun isAvailable(context: Context): Boolean {
        if (hasAssetModel(context)) return true
        val f = modelFile(context)
        return f.exists() && f.length() == MODEL_SIZE_BYTES
    }

    /** Unduh model 2,5 MB sekali, verifikasi SHA-256. [onProgress] 0f..1f. */
    fun downloadModel(context: Context, onProgress: (Float) -> Unit = {}) {
        val out = modelFile(context)
        val tmp = java.io.File(out.parentFile, MODEL_ASSET + ".tmp")
        val conn = java.net.URL(MODEL_URL).openConnection() as java.net.HttpURLConnection
        conn.connectTimeout = 30000
        conn.readTimeout = 300000
        conn.setRequestProperty("User-Agent", "Mozilla/5.0")
        try {
            if (conn.responseCode != 200) error("Unduh model gagal: HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: MODEL_SIZE_BYTES
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            var done = 0L
            conn.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        digest.update(buf, 0, n)
                        output.write(buf, 0, n)
                        done += n
                        onProgress((done.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            if (sha != MODEL_SHA256) error("SHA-256 model tidak cocok, unduhan mungkin rusak. Coba lagi.")
            if (!tmp.renameTo(out)) error("Gagal menyimpan model")
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Upscale AI 4x. [onProgress] dipanggil dengan 0f..1f.
     * Input yang lebih besar dari AI_MAX_INPUT_SIDE di-downscale dulu
     * (bilinear) supaya waktu proses masuk akal.
     */
    fun upscale4x(
        context: Context,
        source: Bitmap,
        onProgress: (Float) -> Unit = {},
    ): Bitmap {
        val longest = max(source.width, source.height)
        val input = if (longest > AI_MAX_INPUT_SIDE) {
            val s = AI_MAX_INPUT_SIDE.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                source,
                (source.width * s).roundToInt().coerceAtLeast(1),
                (source.height * s).roundToInt().coerceAtLeast(1),
                true,
            )
        } else source

        val w = input.width
        val h = input.height
        val outW = w * SCALE
        val outH = h * SCALE
        val outPixels = IntArray(outW * outH)
        val inPixels = IntArray(w * h)
        input.getPixels(inPixels, 0, w, 0, 0, w, h)

        val stride = TILE - OVERLAP * 2
        val tilesX = max(1, ((w - TILE + stride - 1) / stride) + 1)
        val tilesY = max(1, ((h - TILE + stride - 1) / stride) + 1)
        val total = tilesX * tilesY
        var done = 0

        val environment = Environment.create()
        try {
            val options = CompiledModel.Options(Accelerator.CPU)
            val model = if (hasAssetModel(context)) {
                CompiledModel.create(context.assets, MODEL_ASSET, options, environment)
            } else {
                val f = modelFile(context)
                if (!f.exists()) error("Model AI belum diunduh. Tap 'Download Model AI (2,5 MB)' dulu.")
                CompiledModel.create(f.absolutePath, options, environment)
            }
            try {
                val inputBuffers = model.createInputBuffers()
                val outputBuffers = model.createOutputBuffers()
                try {
                    val inFloats = FloatArray(TILE * TILE * 3)
                    for (ty in 0 until tilesY) {
                        for (tx in 0 until tilesX) {
                            val x0 = min(tx * stride, max(0, w - TILE))
                            val y0 = min(ty * stride, max(0, h - TILE))
                            // Isi tile (padding tepi dengan piksel terdekat kalau di ujung)
                            var idx = 0
                            for (y in 0 until TILE) {
                                val sy = (y0 + y).coerceIn(0, h - 1)
                                for (x in 0 until TILE) {
                                    val sx = (x0 + x).coerceIn(0, w - 1)
                                    val px = inPixels[sy * w + sx]
                                    inFloats[idx++] = ((px ushr 16) and 0xFF) / 255f
                                    inFloats[idx++] = ((px ushr 8) and 0xFF) / 255f
                                    inFloats[idx++] = (px and 0xFF) / 255f
                                }
                            }
                            inputBuffers[0].writeFloat(inFloats)
                            model.run(inputBuffers, outputBuffers)
                            val outFloats = outputBuffers[0].readFloat()

                            // Tulis hanya bagian tengah tile ke output (buang overlap,
                            // kecuali di tepi foto) supaya sambungan tidak kelihatan.
                            val cropLeft = if (tx == 0) 0 else OVERLAP
                            val cropTop = if (ty == 0) 0 else OVERLAP
                            val cropRight = if (tx == tilesX - 1) TILE else TILE - OVERLAP
                            val cropBottom = if (ty == tilesY - 1) TILE else TILE - OVERLAP
                            // Tiap piksel input (ox,oy) di tile -> blok 4x4 di output,
                            // mulai dari (ox*4, oy*4) di tile output 512x512, dan
                            // posisi globalnya ((x0+ox)*4, (y0+oy)*4).
                            for (oy in cropTop until cropBottom) {
                                for (ox in cropLeft until cropRight) {
                                    val baseOutX = (x0 + ox) * SCALE
                                    val baseOutY = (y0 + oy) * SCALE
                                    val oBaseX = ox * SCALE
                                    val oBaseY = oy * SCALE
                                    for (dy in 0 until SCALE) {
                                        for (dx in 0 until SCALE) {
                                            val pxOutX = baseOutX + dx
                                            val pxOutY = baseOutY + dy
                                            if (pxOutX >= outW || pxOutY >= outH) continue
                                            val fIdx = ((oBaseY + dy) * (TILE * SCALE) + (oBaseX + dx)) * 3
                                            val r = (outFloats[fIdx].coerceIn(0f, 1f) * 255f).roundToInt()
                                            val g = (outFloats[fIdx + 1].coerceIn(0f, 1f) * 255f).roundToInt()
                                            val b = (outFloats[fIdx + 2].coerceIn(0f, 1f) * 255f).roundToInt()
                                            outPixels[pxOutY * outW + pxOutX] =
                                                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                                        }
                                    }
                                }
                            }
                            done++
                            onProgress(done.toFloat() / total.toFloat())
                        }
                    }
                } finally {
                    inputBuffers.forEach { runCatching { it.close() } }
                    outputBuffers.forEach { runCatching { it.close() } }
                }
            } finally {
                runCatching { model.close() }
            }
        } finally {
            runCatching { environment.close() }
        }
        return Bitmap.createBitmap(outPixels, outW, outH, Bitmap.Config.ARGB_8888)
    }
}
