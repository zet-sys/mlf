package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException

/**
 * Downloads an image URL (reusing the app's OkHttp client / Coil cache) and saves it
 * into Pictures/MLFinder via MediaStore using zero-permission scoped storage.
 */
suspend fun saveImageUrlToGallery(
    context: Context,
    url: String,
    filePrefix: String,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val cleanUrl = url.trim()
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "URL gambar tidak valid"
        }

        val safePrefix = filePrefix
            .lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .take(40)
            .ifEmpty { "image" }

        val rawResult = runCatching {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "ZyeGram-Android/2.0")
                .build()
            NetworkModule.imageOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val body = resp.body ?: throw IOException("Respons kosong")
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                val bytes = body.bytes()
                if (bytes.isEmpty()) throw IOException("Data gambar kosong")
                bytes to contentType
            }
        }.getOrNull()

        val (mimeType, ext) = when {
            rawResult != null && (rawResult.second.contains("png") || cleanUrl.lowercase().endsWith(".png")) ->
                "image/png" to "png"
            rawResult != null && (rawResult.second.contains("webp") || cleanUrl.lowercase().endsWith(".webp")) ->
                "image/webp" to "webp"
            else -> "image/jpeg" to "jpg"
        }

        val fileName = "${safePrefix}_${System.currentTimeMillis()}.$ext"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ZyeGram Tools")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri: Uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Gagal membuat berkas galeri")

        try {
            val out = resolver.openOutputStream(uri)
                ?: throw IOException("Gagal membuka stream galeri")
            out.use { stream ->
                if (rawResult != null) {
                    stream.write(rawResult.first)
                } else {
                    val coilReq = ImageRequest.Builder(context)
                        .data(cleanUrl)
                        .allowHardware(false)
                        .build()
                    val coilRes = context.imageLoader.execute(coilReq)
                    val bitmap = (coilRes as? SuccessResult)?.drawable?.toBitmap()
                        ?: throw IOException("Gagal mengunduh gambar")
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publish, null, null)
            }
            "Pictures/ZyeGram Tools/$fileName"
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}
