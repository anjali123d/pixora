package com.example.core.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ExportFormat(val label: String, val ext: String, val mime: String, val supportsQuality: Boolean) {
    PNG("PNG", "png", "image/png", false),
    PNG_TRANSPARENT("Transparent PNG", "png", "image/png", false),
    JPG("JPEG", "jpg", "image/jpeg", true),
    WEBP("WebP", "webp", "image/webp", true),
    GIF("Animated GIF", "gif", "image/gif", false)
}

class ExportManager(
    private val context: Context,
    private val renderer: BitmapRenderer,
    private val storage: ImageStorageManager
) {
    suspend fun exportToFile(
        document: PixoraDocument,
        format: ExportFormat,
        width: Int,
        height: Int,
        quality: Int
    ): File = withContext(Dispatchers.Default) {
        val safeName = document.name.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "pixora" }
        val file = File(storage.exportCacheDir, "${safeName}_${System.currentTimeMillis()}.${format.ext}")

        if (format == ExportFormat.GIF) {
            val fps = document.animationFps.coerceIn(6, 20)
            val totalFrames = ((document.animationDurationMs / 1000f) * fps).toInt().coerceIn(8, 36)
            val gifMax = 480
            val r = gifMax.toFloat() / maxOf(width, height).coerceAtLeast(1)
            val gw = (width * r.coerceAtMost(1f)).toInt().coerceAtLeast(64)
            val gh = (height * r.coerceAtMost(1f)).toInt().coerceAtLeast(64)
            val frames = (0 until totalFrames).map { i ->
                val t = (i * document.animationDurationMs) / totalFrames
                renderer.renderExact(document, gw, gh, timeMs = t)
            }
            FileOutputStream(file).use { out ->
                GifEncoder.encode(frames, (1000 / fps), out)
            }
            frames.forEach { it.recycle() }
            return@withContext file
        }

        val transparent = format == ExportFormat.PNG_TRANSPARENT
        val bmp = renderer.renderExact(document, width.coerceIn(128, 3840), height.coerceIn(128, 3840), transparentOverride = transparent)
        FileOutputStream(file).use { out ->
            val cf = when (format) {
                ExportFormat.JPG -> Bitmap.CompressFormat.JPEG
                ExportFormat.PNG, ExportFormat.PNG_TRANSPARENT -> Bitmap.CompressFormat.PNG
                ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                ExportFormat.GIF -> Bitmap.CompressFormat.PNG
            }
            bmp.compress(cf, quality.coerceIn(50, 100), out)
        }
        bmp.recycle()
        file
    }

    suspend fun saveToGallery(file: File, format: ExportFormat): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, format.mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Pixora")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val uri: Uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore entry.")
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { it.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            file.name
        }
    }

    fun buildShareIntent(file: File, mime: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun exportPresetFile(name: String, json: String): File = withContext(Dispatchers.IO) {
        val safe = name.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "preset" }
        File(storage.presetDir, "$safe.pixorapreset.json").apply { writeText(json) }
    }
}
