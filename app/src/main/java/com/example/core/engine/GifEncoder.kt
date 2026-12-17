package com.example.core.engine

import android.graphics.Bitmap
import android.graphics.Color
import java.io.OutputStream

/**
 * Compact, self-contained animated GIF89a encoder using a 3-3-2 uniform 256-color palette
 * and standard variable-width LZW compression. Produces looping playable .gif files.
 */
object GifEncoder {

    fun encode(frames: List<Bitmap>, delayMs: Int, output: OutputStream) {
        if (frames.isEmpty()) return
        val w = frames.first().width
        val h = frames.first().height
        val delayCs = (delayMs / 10).coerceAtLeast(2)

        // Header
        output.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(output, w)
        writeShort(output, h)
        output.write(0xF7) // Global Color Table flag (1), color res 7, sort 0, size 7 (256 colors)
        output.write(0)    // Background index
        output.write(0)    // Aspect ratio

        // Global 256-color 3-3-2 palette
        for (i in 0 until 256) {
            val r = ((i shr 5) and 0x07) * 255 / 7
            val g = ((i shr 2) and 0x07) * 255 / 7
            val b = (i and 0x03) * 255 / 3
            output.write(r)
            output.write(g)
            output.write(b)
        }

        // NETSCAPE2.0 looping extension (infinite loop)
        output.write(byteArrayOf(
            0x21, 0xFF.toByte(), 0x0B,
            'N'.code.toByte(), 'E'.code.toByte(), 'T'.code.toByte(), 'S'.code.toByte(),
            'C'.code.toByte(), 'A'.code.toByte(), 'P'.code.toByte(), 'E'.code.toByte(),
            '2'.code.toByte(), '.'.code.toByte(), '0'.code.toByte(),
            0x03, 0x01, 0x00, 0x00, 0x00
        ))

        val pixels = IntArray(w * h)
        val indexed = ByteArray(w * h)

        for (frame in frames) {
            val bmp = if (frame.width == w && frame.height == h) frame else Bitmap.createScaledBitmap(frame, w, h, true)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            for (i in pixels.indices) {
                val c = pixels[i]
                val r = (Color.red(c) shr 5) and 0x07
                val g = (Color.green(c) shr 5) and 0x07
                val b = (Color.blue(c) shr 6) and 0x03
                indexed[i] = ((r shl 5) or (g shl 2) or b).toByte()
            }
            if (bmp != frame) bmp.recycle()

            // Graphic Control Extension
            output.write(0x21)
            output.write(0xF9)
            output.write(0x04)
            output.write(0x04) // disposal = do not dispose
            writeShort(output, delayCs)
            output.write(0x00)
            output.write(0x00)

            // Image Descriptor
            output.write(0x2C)
            writeShort(output, 0)
            writeShort(output, 0)
            writeShort(output, w)
            writeShort(output, h)
            output.write(0x00) // no local table

            // LZW compressed image data (min code size = 8)
            writeLzw(output, indexed)
        }

        // Trailer
        output.write(0x3B)
        output.flush()
    }

    private fun writeShort(out: OutputStream, v: Int) {
        out.write(v and 0xFF)
        out.write((v shr 8) and 0xFF)
    }

    private fun writeLzw(out: OutputStream, data: ByteArray) {
        val minCodeSize = 8
        out.write(minCodeSize)
        val clearCode = 256
        val eoiCode = 257
        var codeSize = 9
        var nextCode = 258
        val table = IntArray(4096 * 2) { -1 } // unused simple map below
        val dict = HashMap<Int, Int>(4096)

        val block = ByteArray(255)
        var blockLen = 0
        var bitBuf = 0
        var bitCount = 0

        fun flushBlock() {
            if (blockLen > 0) {
                out.write(blockLen)
                out.write(block, 0, blockLen)
                blockLen = 0
            }
        }

        fun emit(code: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                block[blockLen++] = (bitBuf and 0xFF).toByte()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
                if (blockLen == 255) flushBlock()
            }
        }

        emit(clearCode)
        var prefix = data[0].toInt() and 0xFF
        for (i in 1 until data.size) {
            val k = data[i].toInt() and 0xFF
            val key = (prefix shl 8) or k
            val existing = dict[key]
            if (existing != null) {
                prefix = existing
            } else {
                emit(prefix)
                if (nextCode < 4096) {
                    dict[key] = nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) codeSize++
                } else {
                    emit(clearCode)
                    dict.clear()
                    codeSize = 9
                    nextCode = 258
                }
                prefix = k
            }
        }
        emit(prefix)
        emit(eoiCode)
        if (bitCount > 0) {
            block[blockLen++] = (bitBuf and 0xFF).toByte()
        }
        flushBlock()
        out.write(0x00) // block terminator
        @Suppress("UNUSED_EXPRESSION")
        table.size
    }
}
