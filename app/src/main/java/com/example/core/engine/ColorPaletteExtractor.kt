package com.example.core.engine

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

/**
 * Extracts a curated palette of visually distinct dominant colors from a Bitmap.
 */
object ColorPaletteExtractor {
    fun extract(bitmap: Bitmap, count: Int = 6): List<Long> {
        val scaled = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
        val buckets = HashMap<Int, IntArray>() // quantized key -> [sumR, sumG, sumB, count]
        for (y in 0 until scaled.height) {
            for (x in 0 until scaled.width) {
                val px = scaled.getPixel(x, y)
                if (Color.alpha(px) < 128) continue
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
                val acc = buckets.getOrPut(key) { IntArray(4) }
                acc[0] += r; acc[1] += g; acc[2] += b; acc[3] += 1
            }
        }
        if (scaled != bitmap) scaled.recycle()

        val sorted = buckets.values
            .sortedByDescending { acc ->
                val n = acc[3].coerceAtLeast(1)
                val r = acc[0] / n; val g = acc[1] / n; val b = acc[2] / n
                val spread = maxOf(r, g, b) - minOf(r, g, b)
                acc[3] * (1.0 + spread / 220.0)
            }
            .map { acc ->
                val n = acc[3].coerceAtLeast(1)
                Color.argb(255, acc[0] / n, acc[1] / n, acc[2] / n)
            }

        val picked = mutableListOf<Int>()
        for (c in sorted) {
            if (picked.size >= count) break
            val distinct = picked.all { existing ->
                abs(Color.red(c) - Color.red(existing)) +
                    abs(Color.green(c) - Color.green(existing)) +
                    abs(Color.blue(c) - Color.blue(existing)) > 68
            }
            if (distinct) picked.add(c)
        }
        for (c in sorted) {
            if (picked.size >= count) break
            if (c !in picked) picked.add(c)
        }
        return picked.map { it.toLong() and 0xFFFFFFFFL }
    }
}
