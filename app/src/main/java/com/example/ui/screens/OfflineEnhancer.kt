package com.example.ui.screens

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Enhance foto 100% offline, di HP sendiri — tanpa iLoveIMG, tanpa token,
 * tanpa server orang lain. Makanya selalu jalan, bahkan tanpa internet.
 *
 * Jujur soal kualitas: ini BUKAN AI super-resolution seperti Remini /
 * iLoveIMG yang "menciptakan" detail baru dari model AI. Yang dilakukan
 * di sini adalah pipeline klasik yang bisa jalan tanpa model:
 *   1. Upscale bilinear ke 2x / 4x
 *   2. Denoise ringan (box blur) supaya noise tidak ikut ditajamkan
 *   3. Unsharp mask — mempertajam tepi (detail yang memang sudah ada
 *      di foto jadi jauh lebih jelas)
 *   4. Kontras + saturasi sedikit, supaya hasil tidak terlihat pucat
 *      setelah di-upscale
 * Hasilnya: foto lebih tajam, bersih, dan besar — cocok untuk foto
 * buram / kompresan WA / screenshot. Foto yang memang sudah hancur
 * total (detailnya sudah hilang) tidak bisa dikembalikan seperti AI.
 *
 * Kalau nanti mau AI beneran di HP, jalannya adalah bundel model
 * Real-ESRGAN (TFLite, beberapa MB) ke APK — itu langkah berikutnya,
 * bukan di file ini, karena modelnya harus diunduh / disertakan dulu.
 */
object OfflineEnhancer {

    // Output dibatasi supaya HP tidak kehabisan memori:
    // 4x dari foto 1500px = 6000px (~144 MB sebagai bitmap) terlalu besar.
    private const val MAX_OUTPUT_SIDE = 4096

    fun enhance(source: Bitmap, scale: Int, sharpness: Float = 1.0f): Bitmap {
        val wantedScale = max(1, scale)
        val longest = max(source.width, source.height)
        val effectiveScale = min(
            wantedScale.toFloat(),
            MAX_OUTPUT_SIDE.toFloat() / longest.toFloat(),
        ).coerceAtLeast(1f)
        val outW = (source.width * effectiveScale).roundToInt().coerceAtLeast(1)
        val outH = (source.height * effectiveScale).roundToInt().coerceAtLeast(1)

        // 1) Upscale — filter=true = bilinear, jauh lebih halus dari nearest.
        var bmp = Bitmap.createScaledBitmap(source, outW, outH, true)

        // 2) + 3) Unsharp mask dari box-blur 3x3 (separable, cepat).
        bmp = unsharpMask(bmp, amount = sharpness)

        // 4) Kontras + saturasi tipis.
        bmp = adjustContrastSaturation(bmp, contrast = 1.08f, saturation = 1.06f)
        return bmp
    }

    fun toJpeg(bitmap: Bitmap, quality: Int = 95): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    // ---------- unsharp mask ----------

    private fun unsharpMask(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val blurred = boxBlur(pixels, w, h, radius = 1)
        val out = IntArray(w * h)
        for (i in pixels.indices) {
            val o = pixels[i]
            val b = blurred[i]
            val or = (o ushr 16) and 0xFF
            val og = (o ushr 8) and 0xFF
            val ob = o and 0xFF
            val br = (b ushr 16) and 0xFF
            val bg = (b ushr 8) and 0xFF
            val bb = b and 0xFF
            val r = (or + amount * (or - br)).roundToInt().coerceIn(0, 255)
            val g = (og + amount * (og - bg)).roundToInt().coerceIn(0, 255)
            val bl = (ob + amount * (ob - bb)).roundToInt().coerceIn(0, 255)
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    // Box blur separable: blur horizontal lalu vertikal, radius kecil.
    private fun boxBlur(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val tmp = IntArray(w * h)
        val out = IntArray(w * h)
        val div = radius * 2 + 1
        // Horizontal
        for (y in 0 until h) {
            var r = 0; var g = 0; var b = 0
            val row = y * w
            for (x in -radius..radius) {
                val px = src[row + x.coerceIn(0, w - 1)]
                r += (px ushr 16) and 0xFF; g += (px ushr 8) and 0xFF; b += px and 0xFF
            }
            for (x in 0 until w) {
                tmp[row + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
                val xOut = (x - radius).coerceIn(0, w - 1)
                val xIn = (x + radius + 1).coerceIn(0, w - 1)
                val pOut = src[row + xOut]; val pIn = src[row + xIn]
                r += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                g += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                b += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
        // Vertikal
        for (x in 0 until w) {
            var r = 0; var g = 0; var b = 0
            for (y in -radius..radius) {
                val px = tmp[y.coerceIn(0, h - 1) * w + x]
                r += (px ushr 16) and 0xFF; g += (px ushr 8) and 0xFF; b += px and 0xFF
            }
            for (y in 0 until h) {
                out[y * w + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
                val yOut = (y - radius).coerceIn(0, h - 1)
                val yIn = (y + radius + 1).coerceIn(0, h - 1)
                val pOut = tmp[yOut * w + x]; val pIn = tmp[yIn * w + x]
                r += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                g += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                b += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
        return out
    }

    // ---------- kontras + saturasi ----------

    private fun adjustContrastSaturation(src: Bitmap, contrast: Float, saturation: Float): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        // Luminance Rec. 709
        for (i in pixels.indices) {
            val px = pixels[i]
            var r = ((px ushr 16) and 0xFF).toFloat()
            var g = ((px ushr 8) and 0xFF).toFloat()
            var b = (px and 0xFF).toFloat()
            // Kontras di sekitar tengah (128)
            r = ((r - 128f) * contrast + 128f)
            g = ((g - 128f) * contrast + 128f)
            b = ((b - 128f) * contrast + 128f)
            // Saturasi: campur ke arah luminance
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            r = lum + (r - lum) * saturation
            g = lum + (g - lum) * saturation
            b = lum + (b - lum) * saturation
            pixels[i] = (0xFF shl 24) or
                (r.roundToInt().coerceIn(0, 255) shl 16) or
                (g.roundToInt().coerceIn(0, 255) shl 8) or
                b.roundToInt().coerceIn(0, 255)
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
