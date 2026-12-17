package com.example.core.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Real pixel-level image processing engine for adjustments, curves, HSL, split toning,
 * filters, blurs, sharpening, distortion, glitch, halftone, pixelate, and magic wand selection.
 */
object PixelProcessor {

    private fun clamp255(v: Float): Int = v.roundToInt().coerceIn(0, 255)
    private fun clamp255(v: Int): Int = v.coerceIn(0, 255)

    fun buildColorMatrix(adj: AdjustmentValues): ColorMatrix {
        val m = ColorMatrix()

        // 1. Filter preset blend
        FilterCatalog.blendedMatrix(adj.filterId, adj.filterIntensity)?.let {
            m.postConcat(ColorMatrix(it))
        }

        // 2. Exposure & Brightness & Contrast
        val expGain = 2f.pow(adj.exposure * 1.4f)
        val contrast = 1f + adj.contrast * 0.75f
        val bright = adj.brightness * 90f
        val shift = (1f - contrast) * 128f + bright
        val tempR = 1f + adj.temperature * 0.22f
        val tempB = 1f - adj.temperature * 0.22f
        val tintG = 1f - adj.tint * 0.16f
        val tintRB = 1f + adj.tint * 0.08f

        m.postConcat(
            ColorMatrix(
                floatArrayOf(
                    expGain * contrast * tempR * tintRB, 0f, 0f, 0f, shift,
                    0f, expGain * contrast * tintG, 0f, 0f, shift,
                    0f, 0f, expGain * contrast * tempB * tintRB, 0f, shift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        // 3. Saturation
        if (adj.saturation != 0f) {
            val sat = (1f + adj.saturation).coerceIn(0f, 2.5f)
            m.postConcat(ColorMatrix().apply { setSaturation(sat) })
        }

        // 4. Hue rotation
        if (abs(adj.hue) > 0.005f) {
            val angle = adj.hue * PI.toFloat()
            val cosV = cos(angle)
            val sinV = sin(angle)
            val lumR = 0.213f; val lumG = 0.715f; val lumB = 0.072f
            m.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        lumR + cosV * (1 - lumR) + sinV * (-lumR), lumG + cosV * (-lumG) + sinV * (-lumG), lumB + cosV * (-lumB) + sinV * (1 - lumB), 0f, 0f,
                        lumR + cosV * (-lumR) + sinV * 0.143f, lumG + cosV * (1 - lumG) + sinV * 0.140f, lumB + cosV * (-lumB) + sinV * (-0.283f), 0f, 0f,
                        lumR + cosV * (-lumR) + sinV * (-(1 - lumR)), lumG + cosV * (-lumG) + sinV * lumG, lumB + cosV * (1 - lumB) + sinV * lumB, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        return m
    }

    private fun sampleCurveLut(points: List<Float>): IntArray {
        val lut = IntArray(256)
        val p = if (points.size == 5) points else listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (i in 0 until 256) {
            val x = i / 255f
            val scaled = x * 4f
            val idx = scaled.toInt().coerceIn(0, 3)
            val t = scaled - idx
            // Smoothstep interpolation between 5 control nodes
            val st = t * t * (3f - 2f * t)
            val y = p[idx] + (p[idx + 1] - p[idx]) * st
            lut[i] = clamp255(y * 255f)
        }
        return lut
    }

    fun applyPixelAdjustments(src: Bitmap, adj: AdjustmentValues): Bitmap {
        val w = src.width
        val h = src.height
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        out.getPixels(pixels, 0, w, 0, 0, w, h)

        val lutRgb = sampleCurveLut(adj.curveRgb)
        val lutR = sampleCurveLut(adj.curveRed)
        val lutG = sampleCurveLut(adj.curveGreen)
        val lutB = sampleCurveLut(adj.curveBlue)

        val gammaInv = 1f / (1f + adj.gamma * 0.8f).coerceIn(0.3f, 2.5f)
        val gammaLut = IntArray(256) { clamp255((it / 255f).pow(gammaInv) * 255f) }

        val shR = Color.red(adj.shadowTintColor.toInt()); val shG = Color.green(adj.shadowTintColor.toInt()); val shB = Color.blue(adj.shadowTintColor.toInt())
        val hiR = Color.red(adj.highlightTintColor.toInt()); val hiG = Color.green(adj.highlightTintColor.toInt()); val hiB = Color.blue(adj.highlightTintColor.toInt())
        val gmDR = Color.red(adj.gradientMapDark.toInt()); val gmDG = Color.green(adj.gradientMapDark.toInt()); val gmDB = Color.blue(adj.gradientMapDark.toInt())
        val gmLR = Color.red(adj.gradientMapLight.toInt()); val gmLG = Color.green(adj.gradientMapLight.toInt()); val gmLB = Color.blue(adj.gradientMapLight.toInt())

        val hasHsl = adj.hslRedSat != 0f || adj.hslRedLum != 0f || adj.hslRedHue != 0f ||
            adj.hslGreenSat != 0f || adj.hslGreenLum != 0f || adj.hslGreenHue != 0f ||
            adj.hslBlueSat != 0f || adj.hslBlueLum != 0f || adj.hslBlueHue != 0f
        val hsv = FloatArray(3)

        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            if (a == 0) continue
            var r = ((c ushr 16) and 0xFF).toFloat()
            var g = ((c ushr 8) and 0xFF).toFloat()
            var b = (c and 0xFF).toFloat()

            // Gamma
            if (adj.gamma != 0f) {
                r = gammaLut[clamp255(r)].toFloat()
                g = gammaLut[clamp255(g)].toFloat()
                b = gammaLut[clamp255(b)].toFloat()
            }

            // Highlights / Shadows / Whites / Blacks
            val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            if (adj.shadows != 0f) {
                val weight = (1f - lum).pow(2f)
                val delta = adj.shadows * weight * 110f
                r += delta; g += delta; b += delta
            }
            if (adj.highlights != 0f) {
                val weight = lum.pow(2f)
                val delta = adj.highlights * weight * 110f
                r += delta; g += delta; b += delta
            }
            if (adj.blacks != 0f && lum < 0.35f) {
                val delta = adj.blacks * ((0.35f - lum) / 0.35f) * 90f
                r += delta; g += delta; b += delta
            }
            if (adj.whites != 0f && lum > 0.65f) {
                val delta = adj.whites * ((lum - 0.65f) / 0.35f) * 90f
                r += delta; g += delta; b += delta
            }

            // Vibrance (boost muted colors more than already saturated ones)
            if (adj.vibrance != 0f) {
                val maxC = maxOf(r, g, b)
                val avg = (r + g + b) / 3f
                val amt = ((abs(maxC - avg) * 2f / 255f) * (-adj.vibrance) + adj.vibrance) * 0.7f
                r += (r - avg) * amt
                g += (g - avg) * amt
                b += (b - avg) * amt
            }

            // Curves LUT
            r = lutRgb[lutR[clamp255(r)]].toFloat()
            g = lutRgb[lutG[clamp255(g)]].toFloat()
            b = lutRgb[lutB[clamp255(b)]].toFloat()

            // Selective HSL (Red/Warm, Green, Blue)
            if (hasHsl) {
                Color.RGBToHSV(clamp255(r), clamp255(g), clamp255(b), hsv)
                val hDeg = hsv[0]
                when {
                    hDeg < 60f || hDeg >= 300f -> {
                        hsv[0] = (hDeg + adj.hslRedHue * 40f + 360f) % 360f
                        hsv[1] = (hsv[1] + adj.hslRedSat * 0.5f).coerceIn(0f, 1f)
                        hsv[2] = (hsv[2] + adj.hslRedLum * 0.35f).coerceIn(0f, 1f)
                    }
                    hDeg in 60f..180f -> {
                        hsv[0] = (hDeg + adj.hslGreenHue * 40f + 360f) % 360f
                        hsv[1] = (hsv[1] + adj.hslGreenSat * 0.5f).coerceIn(0f, 1f)
                        hsv[2] = (hsv[2] + adj.hslGreenLum * 0.35f).coerceIn(0f, 1f)
                    }
                    else -> {
                        hsv[0] = (hDeg + adj.hslBlueHue * 40f + 360f) % 360f
                        hsv[1] = (hsv[1] + adj.hslBlueSat * 0.5f).coerceIn(0f, 1f)
                        hsv[2] = (hsv[2] + adj.hslBlueLum * 0.35f).coerceIn(0f, 1f)
                    }
                }
                val nc = Color.HSVToColor(hsv)
                r = Color.red(nc).toFloat(); g = Color.green(nc).toFloat(); b = Color.blue(nc).toFloat()
            }

            // Split toning
            if (adj.shadowTintAmount > 0.01f) {
                val wt = (1f - lum) * adj.shadowTintAmount * 0.45f
                r += (shR - r) * wt; g += (shG - g) * wt; b += (shB - b) * wt
            }
            if (adj.highlightTintAmount > 0.01f) {
                val wt = lum * adj.highlightTintAmount * 0.45f
                r += (hiR - r) * wt; g += (hiG - g) * wt; b += (hiB - b) * wt
            }

            // Gradient map
            if (adj.gradientMapEnabled && adj.gradientMapAmount > 0.01f) {
                val l2 = ((0.299f * r + 0.587f * g + 0.114f * b) / 255f).coerceIn(0f, 1f)
                val tr = gmDR + (gmLR - gmDR) * l2
                val tg = gmDG + (gmLG - gmDG) * l2
                val tb = gmDB + (gmLB - gmDB) * l2
                val amt = adj.gradientMapAmount.coerceIn(0f, 1f)
                r += (tr - r) * amt; g += (tg - g) * amt; b += (tb - b) * amt
            }

            pixels[i] = (a shl 24) or (clamp255(r) shl 16) or (clamp255(g) shl 8) or clamp255(b)
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)

        val sharpTotal = (adj.sharpness + adj.clarity * 0.55f).coerceIn(-0.6f, 1.5f)
        if (sharpTotal > 0.05f) {
            return applyUnsharpMask(out, sharpTotal)
        } else if (sharpTotal < -0.05f) {
            return fastBlur(out, (-sharpTotal * 6f).roundToInt().coerceAtLeast(1))
        }
        return out
    }

    fun applyVignetteAndGrain(canvas: Canvas, w: Int, h: Int, vignette: Float, grain: Float) {
        if (vignette > 0.01f) {
            val radius = sqrt((w * w + h * h).toDouble()).toFloat() * 0.62f
            val alpha = (vignette.coerceIn(0f, 1f) * 210).toInt()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w / 2f, h / 2f, radius,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        }
        if (grain > 0.01f) {
            val rng = Random(42)
            val paint = Paint()
            val count = ((w * h) * 0.018f * grain).toInt().coerceIn(200, 18000)
            val maxAlpha = (grain * 110).toInt().coerceIn(8, 130)
            for (i in 0 until count) {
                val x = rng.nextFloat() * w
                val y = rng.nextFloat() * h
                val bright = if (rng.nextBoolean()) 255 else 0
                paint.color = Color.argb(rng.nextInt(maxAlpha), bright, bright, bright)
                canvas.drawRect(x, y, x + 2f, y + 2f, paint)
            }
        }
    }

    fun applyEffect(src: Bitmap, effect: EffectItem): Bitmap {
        if (!effect.enabled || effect.intensity <= 0.01f) return src
        val t = effect.intensity.coerceIn(0f, 1f)
        return when (effect.type) {
            EffectType.GAUSSIAN_BLUR, EffectType.LENS_BLUR -> fastBlur(src, (t * 22f).roundToInt().coerceAtLeast(1))
            EffectType.MOTION_BLUR -> motionBlur(src, (t * 18f).roundToInt().coerceAtLeast(2))
            EffectType.RADIAL_BLUR -> radialBlur(src, t)
            EffectType.SHARPEN -> applyUnsharpMask(src, t * 1.4f)
            EffectType.GLOW, EffectType.BLOOM -> applyGlow(src, t)
            EffectType.VIGNETTE -> src.copy(Bitmap.Config.ARGB_8888, true).also {
                applyVignetteAndGrain(Canvas(it), it.width, it.height, t, 0f)
            }
            EffectType.FILM_GRAIN, EffectType.NOISE -> src.copy(Bitmap.Config.ARGB_8888, true).also {
                applyVignetteAndGrain(Canvas(it), it.width, it.height, 0f, t)
            }
            EffectType.LIGHT_LEAK -> applyLightLeak(src, t)
            EffectType.LENS_FLARE -> applyLensFlare(src, t)
            EffectType.BOKEH -> applyBokeh(src, t)
            EffectType.PIXELATE -> applyPixelate(src, (4 + t * 42).roundToInt())
            EffectType.RGB_SPLIT, EffectType.CHROMATIC -> applyRgbSplit(src, (2 + t * 24).roundToInt())
            EffectType.GLITCH -> applyGlitch(src, t)
            EffectType.HALFTONE -> applyHalftone(src, (6 + t * 14).roundToInt())
            EffectType.DISTORTION -> applySwirl(src, t * 3.2f)
        }
    }

    /** Fast downscale-upscale Gaussian approximation with box smoothing — crisp & responsive on all APIs. */
    fun fastBlur(src: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return src
        val scale = (1f / (1f + radius * 0.25f)).coerceIn(0.06f, 0.8f)
        val sw = (src.width * scale).roundToInt().coerceAtLeast(2)
        val sh = (src.height * scale).roundToInt().coerceAtLeast(2)
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        val out = Bitmap.createScaledBitmap(small, src.width, src.height, true)
        small.recycle()
        return out
    }

    private fun motionBlur(src: Bitmap, steps: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG)
        val n = steps.coerceIn(3, 12)
        p.alpha = (255 / n).coerceAtLeast(28)
        c.drawBitmap(src, 0f, 0f, null)
        for (i in 1..n) {
            val dx = (i - n / 2f) * (steps * 0.45f)
            c.drawBitmap(src, dx, 0f, p)
        }
        return out
    }

    private fun radialBlur(src: Bitmap, t: Float): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 52 }
        val cx = src.width / 2f; val cy = src.height / 2f
        for (i in 1..5) {
            c.save()
            val sc = 1f + i * t * 0.045f
            c.scale(sc, sc, cx, cy)
            c.drawBitmap(src, 0f, 0f, p)
            c.restore()
        }
        return out
    }

    private fun applyUnsharpMask(src: Bitmap, amount: Float): Bitmap {
        val blurred = fastBlur(src, 2)
        val w = src.width; val h = src.height
        val sPx = IntArray(w * h); val bPx = IntArray(w * h)
        src.getPixels(sPx, 0, w, 0, 0, w, h)
        blurred.getPixels(bPx, 0, w, 0, 0, w, h)
        blurred.recycle()
        for (i in sPx.indices) {
            val c = sPx[i]; val bc = bPx[i]
            val a = (c ushr 24) and 0xFF
            val r = clamp255(((c ushr 16) and 0xFF) + (((c ushr 16) and 0xFF) - ((bc ushr 16) and 0xFF)) * amount)
            val g = clamp255(((c ushr 8) and 0xFF) + (((c ushr 8) and 0xFF) - ((bc ushr 8) and 0xFF)) * amount)
            val b = clamp255((c and 0xFF) + ((c and 0xFF) - (bc and 0xFF)) * amount)
            sPx[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(sPx, 0, w, 0, 0, w, h)
        return out
    }

    private fun applyGlow(src: Bitmap, t: Float): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val blurred = fastBlur(src, (10 + t * 18).roundToInt())
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (t * 175).toInt()
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        c.drawBitmap(blurred, 0f, 0f, p)
        blurred.recycle()
        return out
    }

    private fun applyLightLeak(src: Bitmap, t: Float): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val p = Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            shader = LinearGradient(
                0f, 0f, src.width * 0.75f, src.height * 0.85f,
                intArrayOf(
                    Color.argb((t * 210).toInt(), 255, 112, 67),
                    Color.argb((t * 140).toInt(), 255, 202, 40),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        return out
    }

    private fun applyLensFlare(src: Bitmap, t: Float): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val fx = src.width * 0.72f; val fy = src.height * 0.24f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            shader = RadialGradient(
                fx, fy, src.width * 0.45f,
                intArrayOf(Color.argb((t * 235).toInt(), 255, 250, 220), Color.argb((t * 110).toInt(), 255, 180, 90), Color.TRANSPARENT),
                floatArrayOf(0f, 0.25f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(fx, fy, src.width * 0.45f, p)
        p.shader = null
        listOf(0.42f to 0.52f, 0.26f to 0.68f, 0.16f to 0.78f).forEachIndexed { idx, (rx, ry) ->
            p.color = Color.argb((t * (70 - idx * 14)).toInt(), 120 + idx * 45, 200, 255)
            c.drawCircle(src.width * rx, src.height * ry, src.width * (0.045f + idx * 0.02f), p)
        }
        return out
    }

    private fun applyBokeh(src: Bitmap, t: Float): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val rng = Random(17)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
        val colors = intArrayOf(0xFFFFE082.toInt(), 0xFF80DEEA.toInt(), 0xFFFFAB91.toInt(), 0xFFFFFFFF.toInt())
        val count = (12 + t * 26).toInt()
        for (i in 0 until count) {
            val r = (src.width * (0.025f + rng.nextFloat() * 0.065f))
            val col = colors[rng.nextInt(colors.size)]
            p.color = Color.argb((t * (40 + rng.nextInt(70))).toInt(), Color.red(col), Color.green(col), Color.blue(col))
            c.drawCircle(rng.nextFloat() * src.width, rng.nextFloat() * src.height, r, p)
        }
        return out
    }

    private fun applyPixelate(src: Bitmap, block: Int): Bitmap {
        val sw = (src.width / block).coerceAtLeast(2)
        val sh = (src.height / block).coerceAtLeast(2)
        val tiny = Bitmap.createScaledBitmap(src, sw, sh, false)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(tiny, null, Rect(0, 0, src.width, src.height), Paint().apply { isFilterBitmap = false })
        tiny.recycle()
        return out
    }

    private fun applyRgbSplit(src: Bitmap, shift: Int): Bitmap {
        val w = src.width; val h = src.height
        val sPx = IntArray(w * h); val oPx = IntArray(w * h)
        src.getPixels(sPx, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val xr = (x - shift).coerceIn(0, w - 1)
                val xb = (x + shift).coerceIn(0, w - 1)
                val a = (sPx[row + x] ushr 24) and 0xFF
                val r = (sPx[row + xr] ushr 16) and 0xFF
                val g = (sPx[row + x] ushr 8) and 0xFF
                val b = sPx[row + xb] and 0xFF
                oPx[row + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(oPx, 0, w, 0, 0, w, h) }
    }

    private fun applyGlitch(src: Bitmap, t: Float): Bitmap {
        val split = applyRgbSplit(src, (4 + t * 16).roundToInt())
        val out = split.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val rng = Random(99)
        val slices = (6 + t * 18).toInt()
        for (i in 0 until slices) {
            val y = rng.nextInt(src.height)
            val sh = (4 + rng.nextInt((src.height * 0.06f).toInt().coerceAtLeast(6))).coerceAtMost(src.height - y)
            val dx = (rng.nextFloat() * 2f - 1f) * src.width * 0.09f * t
            c.drawBitmap(split, Rect(0, y, src.width, y + sh), Rect(dx.toInt(), y, src.width + dx.toInt(), y + sh), null)
        }
        split.recycle()
        return out
    }

    private fun applyHalftone(src: Bitmap, cell: Int): Bitmap {
        val step = cell.coerceAtLeast(6)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (y in step / 2 until src.height step step) {
            for (x in step / 2 until src.width step step) {
                val px = src.getPixel(x, y)
                val lum = (0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)) / 255f
                val r = (1f - lum) * (step * 0.56f)
                if (r > 0.6f) {
                    p.color = px
                    c.drawCircle(x.toFloat(), y.toFloat(), r, p)
                }
            }
        }
        return out
    }

    private fun applySwirl(src: Bitmap, angleMax: Float): Bitmap {
        val w = src.width; val h = src.height
        val sPx = IntArray(w * h); val oPx = IntArray(w * h)
        src.getPixels(sPx, 0, w, 0, 0, w, h)
        val cx = w / 2f; val cy = h / 2f
        val radius = minOf(cx, cy) * 0.9f
        for (y in 0 until h) {
            val dy = y - cy
            for (x in 0 until w) {
                val dx = x - cx
                val dist = sqrt(dx * dx + dy * dy)
                if (dist < radius) {
                    val pct = (radius - dist) / radius
                    val theta = pct * pct * angleMax
                    val sinT = sin(theta); val cosT = cos(theta)
                    val sx = (cosT * dx - sinT * dy + cx).toInt().coerceIn(0, w - 1)
                    val sy = (sinT * dx + cosT * dy + cy).toInt().coerceIn(0, h - 1)
                    oPx[y * w + x] = sPx[sy * w + sx]
                } else {
                    oPx[y * w + x] = sPx[y * w + x]
                }
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(oPx, 0, w, 0, 0, w, h) }
    }

    /** Real BFS color-tolerance Magic Wand returning normalized bounding rect of contiguous region. */
    fun magicWandBounds(bitmap: Bitmap, normX: Float, normY: Float, tolerance: Int = 46): FloatArray {
        val sw = 128; val sh = 128
        val small = Bitmap.createScaledBitmap(bitmap, sw, sh, true)
        val sx = (normX * sw).toInt().coerceIn(0, sw - 1)
        val sy = (normY * sh).toInt().coerceIn(0, sh - 1)
        val seed = small.getPixel(sx, sy)
        val sr = Color.red(seed); val sg = Color.green(seed); val sb = Color.blue(seed)
        val visited = BooleanArray(sw * sh)
        val queue = IntArray(sw * sh)
        var head = 0; var tail = 0
        queue[tail++] = sy * sw + sx
        visited[sy * sw + sx] = true
        var minX = sx; var maxX = sx; var minY = sy; var maxY = sy
        while (head < tail) {
            val idx = queue[head++]
            val x = idx % sw; val y = idx / sw
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            val neighbors = intArrayOf(x - 1, y, x + 1, y, x, y - 1, x, y + 1)
            for (k in 0 until 8 step 2) {
                val nx = neighbors[k]; val ny = neighbors[k + 1]
                if (nx in 0 until sw && ny in 0 until sh) {
                    val ni = ny * sw + nx
                    if (!visited[ni]) {
                        val c = small.getPixel(nx, ny)
                        val diff = abs(Color.red(c) - sr) + abs(Color.green(c) - sg) + abs(Color.blue(c) - sb)
                        if (diff <= tolerance * 3) {
                            visited[ni] = true
                            queue[tail++] = ni
                        }
                    }
                }
            }
        }
        small.recycle()
        return floatArrayOf(
            (minX.toFloat() / sw).coerceIn(0f, 0.95f),
            (minY.toFloat() / sh).coerceIn(0f, 0.95f),
            ((maxX + 1f) / sw).coerceIn(0.05f, 1f),
            ((maxY + 1f) / sh).coerceIn(0.05f, 1f)
        )
    }
}
