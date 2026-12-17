package com.example.core.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import com.example.ui.theme.StudioFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ImageStorageManager(private val context: Context) {

    private val mediaDir: File get() = File(context.filesDir, "media").apply { mkdirs() }
    private val thumbDir: File get() = File(context.filesDir, "thumbnails").apply { mkdirs() }
    private val fontDir: File get() = File(context.filesDir, "fonts").apply { mkdirs() }
    val exportCacheDir: File get() = File(context.cacheDir, "exports").apply { mkdirs() }
    val presetDir: File get() = File(context.filesDir, "presets").apply { mkdirs() }

    private val bitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 6).coerceAtLeast(16 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val typefaceCache = mutableMapOf<String, Typeface>()

    fun getTypeface(fontKey: String, customFontPath: String? = null): Typeface {
        val cacheKey = customFontPath ?: fontKey
        typefaceCache[cacheKey]?.let { return it }
        val tf = runCatching {
            if (!customFontPath.isNullOrBlank() && File(customFontPath).exists()) {
                Typeface.createFromFile(customFontPath)
            } else {
                val sf = StudioFont.fromKey(fontKey)
                ResourcesCompat.getFont(context, sf.resId) ?: Typeface.DEFAULT
            }
        }.getOrDefault(Typeface.DEFAULT)
        typefaceCache[cacheKey] = tf
        return tf
    }

    suspend fun importImageUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(mediaDir, "${newId("img")}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val raw = BitmapFactory.decodeStream(input) ?: return@runCatching null
                val maxDim = 2048
                val scaled = if (raw.width > maxDim || raw.height > maxDim) {
                    val ratio = maxDim.toFloat() / maxOf(raw.width, raw.height)
                    Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt(), (raw.height * ratio).toInt(), true)
                        .also { raw.recycle() }
                } else raw
                FileOutputStream(dest).use { out -> scaled.compress(Bitmap.CompressFormat.PNG, 100, out) }
                scaled.recycle()
            }
            if (dest.exists()) dest.absolutePath else null
        }.getOrNull()
    }

    suspend fun importFontUri(uri: Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val id = newId("fnt")
            val dest = File(fontDir, "$id.ttf")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out) }
            }
            // Validate font parses
            Typeface.createFromFile(dest)
            val label = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Custom Font"
            label to dest.absolutePath
        }.getOrNull()
    }

    suspend fun saveBitmapAsMedia(bitmap: Bitmap, prefix: String = "gen"): String = withContext(Dispatchers.IO) {
        val dest = File(mediaDir, "${newId(prefix)}.png")
        FileOutputStream(dest).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        dest.absolutePath
    }

    suspend fun saveThumbnail(projectId: String, bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val dest = File(thumbDir, "$projectId.jpg")
        val maxDim = 480
        val ratio = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        val thumb = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap
        FileOutputStream(dest).use { out -> thumb.compress(Bitmap.CompressFormat.JPEG, 86, out) }
        if (thumb != bitmap) thumb.recycle()
        dest.absolutePath
    }

    fun loadBitmap(source: String?, maxDim: Int = 1024): Bitmap? {
        if (source.isNullOrBlank()) return null
        val bucket = if (maxDim <= 640) 640 else if (maxDim <= 1280) 1280 else 2048
        val key = "$source@$bucket"
        bitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        val resId = SampleAssets.drawableForKey(source)
        val decoded = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (resId != null) {
                BitmapFactory.decodeResource(context.resources, resId, bounds)
            } else {
                BitmapFactory.decodeFile(source, bounds)
            }
            var sample = 1
            while ((bounds.outWidth / sample) > bucket * 2 || (bounds.outHeight / sample) > bucket * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = if (resId != null) {
                BitmapFactory.decodeResource(context.resources, resId, opts)
            } else {
                BitmapFactory.decodeFile(source, opts)
            } ?: return@runCatching null

            if (raw.width > bucket || raw.height > bucket) {
                val r = bucket.toFloat() / maxOf(raw.width, raw.height)
                Bitmap.createScaledBitmap(raw, (raw.width * r).toInt().coerceAtLeast(1), (raw.height * r).toInt().coerceAtLeast(1), true)
                    .also { raw.recycle() }
            } else raw
        }.getOrNull()

        if (decoded != null) {
            bitmapCache.put(key, decoded)
        }
        return decoded
    }

    fun clearMemoryCache() {
        bitmapCache.evictAll()
    }

    suspend fun clearDiskCache(): Long = withContext(Dispatchers.IO) {
        val before = dirSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        before
    }

    suspend fun computeStorageBytes(): Pair<Long, Long> = withContext(Dispatchers.IO) {
        val projectBytes = dirSize(mediaDir) + dirSize(thumbDir) + dirSize(fontDir) + dirSize(presetDir)
        val cacheBytes = dirSize(context.cacheDir)
        projectBytes to cacheBytes
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
