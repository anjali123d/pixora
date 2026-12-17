package com.example.core.engine

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Full multi-layer compositing renderer for PixoraDocument.
 * Supports all 8 layer types, all 16 blend modes, clipping masks, layer masks,
 * liquify mesh warps, reflections, shadows, blur, curved/styled typography,
 * 12 vector shapes, stickers, 10 brush styles, and keyframe interpolation.
 */
class BitmapRenderer(private val storage: ImageStorageManager) {

    fun render(
        document: PixoraDocument,
        maxDim: Int = 960,
        timeMs: Int = 0,
        originalOnly: Boolean = false
    ): Bitmap {
        val ratio = maxDim.toFloat() / max(document.width, document.height).coerceAtLeast(1)
        val scale = ratio.coerceAtMost(1f)
        val outW = (document.width * scale).roundToInt().coerceAtLeast(1)
        val outH = (document.height * scale).roundToInt().coerceAtLeast(1)
        return renderExact(document, outW, outH, timeMs, originalOnly, transparentOverride = false)
    }

    fun renderExact(
        document: PixoraDocument,
        outW: Int,
        outH: Int,
        timeMs: Int = 0,
        originalOnly: Boolean = false,
        transparentOverride: Boolean = false
    ): Bitmap {
        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val scaleFactor = outW.toFloat() / document.width.coerceAtLeast(1)

        val bg = if (transparentOverride) null else document.backgroundColor
        if (bg != null) {
            canvas.drawColor(bg.toInt())
        }

        val hiddenGroupIds = document.layers
            .filter { it.type == LayerType.GROUP && !it.visible }
            .map { it.id }
            .toSet()

        var lastNonClipBitmap: Bitmap? = null

        for (layer in document.layers) {
            if (!layer.visible || layer.type == LayerType.GROUP) continue
            if (layer.groupId != null && layer.groupId in hiddenGroupIds) continue
            if (originalOnly && (layer.type == LayerType.ADJUSTMENT || layer.type == LayerType.EFFECT)) continue

            // Inline adjustment or effect layer applies to the accumulated canvas so far
            if (layer.type == LayerType.ADJUSTMENT) {
                val adj = layer.adjustments
                if (!adj.isIdentity()) {
                    val processed = applyAdjustmentsToBitmap(result, adj, layer.opacity)
                    canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                    canvas.drawBitmap(processed, 0f, 0f, null)
                    processed.recycle()
                }
                continue
            }
            if (layer.type == LayerType.EFFECT) {
                var cur = result.copy(Bitmap.Config.ARGB_8888, true)
                for (fx in layer.effects) {
                    val next = PixelProcessor.applyEffect(cur, fx.copy(intensity = fx.intensity * layer.opacity))
                    if (next != cur) { cur.recycle(); cur = next }
                }
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                canvas.drawBitmap(cur, 0f, 0f, null)
                cur.recycle()
                continue
            }

            val interp = interpolateLayer(layer, timeMs)
            if (interp.opacity <= 0.005f) continue

            val layerBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val lc = Canvas(layerBmp)

            when (layer.type) {
                LayerType.IMAGE -> drawImageLayer(lc, layer, interp.transform, outW, outH, scaleFactor, originalOnly)
                LayerType.TEXT -> drawTextLayer(lc, layer, interp.transform, outW, outH, scaleFactor)
                LayerType.SHAPE -> drawShapeLayer(lc, layer, interp.transform, outW, outH, scaleFactor)
                LayerType.STICKER -> drawStickerLayer(lc, layer, interp.transform, outW, outH, scaleFactor)
                LayerType.DRAWING -> drawDrawingLayer(lc, layer, interp.transform, outW, outH, scaleFactor)
                else -> {}
            }

            var finalized = layerBmp
            // Per-layer adjustments & effects
            if (!originalOnly && !layer.adjustments.isIdentity()) {
                val adjBmp = applyAdjustmentsToBitmap(finalized, layer.adjustments, 1f)
                finalized.recycle()
                finalized = adjBmp
            }
            if (!originalOnly && layer.blurRadius > 0.5f) {
                val blurred = PixelProcessor.fastBlur(finalized, (layer.blurRadius * scaleFactor).roundToInt().coerceAtLeast(1))
                finalized.recycle()
                finalized = blurred
            }
            if (!originalOnly && layer.effects.isNotEmpty()) {
                for (fx in layer.effects) {
                    val next = PixelProcessor.applyEffect(finalized, fx)
                    if (next != finalized) { finalized.recycle(); finalized = next }
                }
            }

            // Layer mask
            if (layer.maskEnabled && (layer.maskStrokes.isNotEmpty() || layer.maskInverted)) {
                applyLayerMask(finalized, layer.maskStrokes, layer.maskInverted, outW, outH, scaleFactor)
            }

            // Clipping mask to previous base layer alpha
            if (layer.clippingMask && lastNonClipBitmap != null) {
                val clipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                }
                Canvas(finalized).drawBitmap(lastNonClipBitmap, 0f, 0f, clipPaint)
            }

            // Drop shadow underneath layer
            if (layer.shadowRadius > 0.5f && layer.type != LayerType.TEXT) {
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    maskFilter = BlurMaskFilter((layer.shadowRadius * scaleFactor).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                    color = layer.shadowColor.toInt()
                    alpha = (Color.alpha(layer.shadowColor.toInt()) * interp.opacity).toInt()
                }
                val alphaBmp = finalized.extractAlpha()
                canvas.drawBitmap(
                    alphaBmp,
                    layer.shadowOffsetX * scaleFactor,
                    layer.shadowOffsetY * scaleFactor,
                    shadowPaint
                )
                alphaBmp.recycle()
            }

            val compPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (interp.opacity.coerceIn(0f, 1f) * 255).roundToInt()
                applyBlendMode(this, layer.blendMode)
            }
            canvas.drawBitmap(finalized, 0f, 0f, compPaint)

            if (!layer.clippingMask) {
                lastNonClipBitmap?.recycle()
                lastNonClipBitmap = finalized
            } else {
                finalized.recycle()
            }
        }
        lastNonClipBitmap?.recycle()

        // Global adjustments & effects (unless comparing original)
        var finalBitmap = result
        if (!originalOnly && !document.globalAdjustments.isIdentity()) {
            val adjBmp = applyAdjustmentsToBitmap(finalBitmap, document.globalAdjustments, 1f)
            finalBitmap.recycle()
            finalBitmap = adjBmp
        }
        if (!originalOnly && document.globalEffects.isNotEmpty()) {
            for (fx in document.globalEffects) {
                val next = PixelProcessor.applyEffect(finalBitmap, fx)
                if (next != finalBitmap) { finalBitmap.recycle(); finalBitmap = next }
            }
        }
        return finalBitmap
    }

    private data class InterpolatedState(val transform: LayerTransform, val opacity: Float)

    private fun interpolateLayer(layer: PixoraLayer, timeMs: Int): InterpolatedState {
        val kfs = layer.keyframes.sortedBy { it.timeMs }
        if (kfs.isEmpty()) return InterpolatedState(layer.transform, layer.opacity)
        if (kfs.size == 1 || timeMs <= kfs.first().timeMs) {
            val k = kfs.first()
            return InterpolatedState(layer.transform.copy(x = k.x, y = k.y, scaleX = k.scale, scaleY = k.scale, rotation = k.rotation), k.opacity)
        }
        if (timeMs >= kfs.last().timeMs) {
            val k = kfs.last()
            return InterpolatedState(layer.transform.copy(x = k.x, y = k.y, scaleX = k.scale, scaleY = k.scale, rotation = k.rotation), k.opacity)
        }
        val idx = kfs.indexOfLast { it.timeMs <= timeMs }.coerceAtLeast(0)
        val a = kfs[idx]; val b = kfs[idx + 1]
        val rawT = (timeMs - a.timeMs).toFloat() / (b.timeMs - a.timeMs).coerceAtLeast(1)
        val t = rawT * rawT * (3f - 2f * rawT) // easeInOut
        val lerp = { v1: Float, v2: Float -> v1 + (v2 - v1) * t }
        return InterpolatedState(
            layer.transform.copy(
                x = lerp(a.x, b.x),
                y = lerp(a.y, b.y),
                scaleX = lerp(a.scale, b.scale),
                scaleY = lerp(a.scale, b.scale),
                rotation = lerp(a.rotation, b.rotation)
            ),
            lerp(a.opacity, b.opacity)
        )
    }

    private fun applyTransform(canvas: Canvas, tr: LayerTransform, outW: Int, outH: Int) {
        canvas.translate(tr.x * outW, tr.y * outH)
        canvas.rotate(tr.rotation)
        if (tr.skewX != 0f || tr.skewY != 0f) canvas.skew(tr.skewX, tr.skewY)
        val sx = tr.scaleX * if (tr.flipH) -1f else 1f
        val sy = tr.scaleY * if (tr.flipV) -1f else 1f
        canvas.scale(sx, sy)
    }

    private fun drawImageLayer(
        canvas: Canvas,
        layer: PixoraLayer,
        tr: LayerTransform,
        outW: Int,
        outH: Int,
        scaleFactor: Float,
        originalOnly: Boolean
    ) {
        val src = storage.loadBitmap(layer.imageSource, maxDim = max(outW, outH)) ?: return
        val boxW = outW * layer.widthRatio
        val boxH = outH * layer.heightRatio

        canvas.save()
        applyTransform(canvas, tr, outW, outH)

        val srcRect = if (layer.imageFitCover) {
            val srcAspect = src.width.toFloat() / src.height.coerceAtLeast(1)
            val dstAspect = boxW / boxH.coerceAtLeast(1f)
            if (srcAspect > dstAspect) {
                val cropW = (src.height * dstAspect).toInt()
                val left = (src.width - cropW) / 2
                Rect(left, 0, left + cropW, src.height)
            } else {
                val cropH = (src.width / dstAspect).toInt()
                val top = (src.height - cropH) / 2
                Rect(0, top, src.width, top + cropH)
            }
        } else {
            Rect(0, 0, src.width, src.height)
        }

        val dstRect = RectF(-boxW / 2f, -boxH / 2f, boxW / 2f, boxH / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (!originalOnly && layer.warpPoints.isNotEmpty()) {
            drawWarpedBitmap(canvas, src, dstRect, layer.warpPoints, paint)
        } else {
            canvas.drawBitmap(src, srcRect, dstRect, paint)
        }

        // Reflection beneath image
        if (!originalOnly && layer.reflectionEnabled) {
            canvas.save()
            canvas.translate(0f, boxH + 6f * scaleFactor)
            canvas.scale(1f, -0.45f)
            val reflBmp = Bitmap.createBitmap(boxW.toInt().coerceAtLeast(2), boxH.toInt().coerceAtLeast(2), Bitmap.Config.ARGB_8888)
            val rc = Canvas(reflBmp)
            rc.drawBitmap(src, srcRect, RectF(0f, 0f, reflBmp.width.toFloat(), reflBmp.height.toFloat()), paint)
            val fade = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f, 0f, 0f, reflBmp.height.toFloat(),
                    intArrayOf(Color.TRANSPARENT, Color.argb(140, 0, 0, 0)),
                    null, Shader.TileMode.CLAMP
                )
            }
            rc.drawRect(0f, 0f, reflBmp.width.toFloat(), reflBmp.height.toFloat(), fade)
            canvas.drawBitmap(reflBmp, -boxW / 2f, -boxH / 2f, paint)
            reflBmp.recycle()
            canvas.restore()
        }
        canvas.restore()
    }

    private fun drawWarpedBitmap(canvas: Canvas, src: Bitmap, dst: RectF, warps: List<WarpPoint>, paint: Paint) {
        val cols = 16; val rows = 16
        val verts = FloatArray((cols + 1) * (rows + 1) * 2)
        var i = 0
        for (y in 0..rows) {
            val fy = y.toFloat() / rows
            for (x in 0..cols) {
                val fx = x.toFloat() / cols
                var nx = fx; var ny = fy
                for (w in warps) {
                    val dx = nx - w.startX
                    val dy = ny - w.startY
                    val d = sqrt(dx * dx + dy * dy)
                    if (d < w.radius && w.radius > 0.001f) {
                        val falloff = exp(-(d * d) / (2f * (w.radius * 0.45f) * (w.radius * 0.45f)))
                        when (w.mode) {
                            "bloat" -> { nx += dx * falloff * w.strength * 0.7f; ny += dy * falloff * w.strength * 0.7f }
                            "pinch" -> { nx -= dx * falloff * w.strength * 0.6f; ny -= dy * falloff * w.strength * 0.6f }
                            else -> { nx += (w.endX - w.startX) * falloff * w.strength; ny += (w.endY - w.startY) * falloff * w.strength }
                        }
                    }
                }
                verts[i++] = dst.left + nx * dst.width()
                verts[i++] = dst.top + ny * dst.height()
            }
        }
        canvas.drawBitmapMesh(src, cols, rows, verts, 0, null, 0, paint)
    }

    private fun drawTextLayer(canvas: Canvas, layer: PixoraLayer, tr: LayerTransform, outW: Int, outH: Int, scaleFactor: Float) {
        if (layer.text.isEmpty()) return
        canvas.save()
        applyTransform(canvas, tr, outW, outH)

        val baseTf = storage.getTypeface(layer.fontKey, layer.customFontPath)
        val styleBits = (if (layer.isBold) Typeface.BOLD else 0) or (if (layer.isItalic) Typeface.ITALIC else 0)
        val tf = Typeface.create(baseTf, styleBits)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = (layer.fontSizeSp * scaleFactor * 1.15f).coerceAtLeast(8f)
            letterSpacing = layer.letterSpacing
            textAlign = when (layer.textAlign) {
                TextAlignMode.LEFT -> Paint.Align.LEFT
                TextAlignMode.CENTER -> Paint.Align.CENTER
                TextAlignMode.RIGHT -> Paint.Align.RIGHT
            }
        }

        val lines = layer.text.split("\n")
        val fm = paint.fontMetrics
        val lineH = (fm.descent - fm.ascent) * layer.lineSpacing
        val totalH = lineH * lines.size
        val startY = -totalH / 2f - fm.ascent

        // Badge pill background
        if (layer.textStyle == TextStylePreset.MASKED_PILL) {
            val maxW = lines.maxOfOrNull { paint.measureText(it) } ?: 40f
            val padX = paint.textSize * 0.45f
            val padY = paint.textSize * 0.25f
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = layer.textGradientEnd.toInt() }
            canvas.drawRoundRect(-maxW / 2f - padX, -totalH / 2f - padY, maxW / 2f + padX, totalH / 2f + padY, 24f * scaleFactor, 24f * scaleFactor, bgPaint)
        }

        if (kotlin.math.abs(layer.textCurveAngle) > 4f) {
            val textWidth = paint.measureText(layer.text.replace("\n", " ")).coerceAtLeast(40f)
            val sweep = layer.textCurveAngle.coerceIn(-355f, 355f)
            val radius = (textWidth / Math.toRadians(kotlin.math.abs(sweep).toDouble())).toFloat().coerceIn(40f, outW * 2.5f)
            val path = Path()
            if (sweep > 0) {
                path.addArc(RectF(-radius, 0f, radius, radius * 2f), -90f - sweep / 2f, sweep)
            } else {
                path.addArc(RectF(-radius, -radius * 2f, radius, 0f), 90f - sweep / 2f, sweep)
            }
            paint.color = layer.textColor.toInt()
            if (layer.textStyle == TextStylePreset.NEON) {
                paint.setShadowLayer(22f * scaleFactor, 0f, 0f, layer.textColor.toInt())
            }
            canvas.drawTextOnPath(layer.text.replace("\n", " "), path, 0f, 0f, paint)
            canvas.restore()
            return
        }

        lines.forEachIndexed { idx, line ->
            val y = startY + idx * lineH
            val lw = paint.measureText(line).coerceAtLeast(10f)

            when (layer.textStyle) {
                TextStylePreset.GLITCH -> {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.argb(210, 0, 240, 255)
                    canvas.drawText(line, -4f * scaleFactor, y, paint)
                    paint.color = Color.argb(210, 255, 0, 110)
                    canvas.drawText(line, 4f * scaleFactor, y, paint)
                    paint.color = layer.textColor.toInt()
                    canvas.drawText(line, 0f, y, paint)
                }
                TextStylePreset.EXTRUDED_3D -> {
                    paint.style = Paint.Style.FILL
                    val steps = 7
                    for (s in steps downTo 1) {
                        paint.color = Color.argb(220, 25, 25, 35)
                        canvas.drawText(line, s * 2.2f * scaleFactor, y + s * 2.2f * scaleFactor, paint)
                    }
                    paint.color = layer.textColor.toInt()
                    canvas.drawText(line, 0f, y, paint)
                }
                TextStylePreset.NEON -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 6f * scaleFactor
                    paint.color = layer.textColor.toInt()
                    paint.maskFilter = BlurMaskFilter(18f * scaleFactor, BlurMaskFilter.Blur.NORMAL)
                    canvas.drawText(line, 0f, y, paint)
                    paint.maskFilter = null
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    canvas.drawText(line, 0f, y, paint)
                }
                TextStylePreset.GRADIENT -> {
                    paint.shader = LinearGradient(
                        -lw / 2f, y + fm.ascent, lw / 2f, y + fm.descent,
                        layer.textColor.toInt(), layer.textGradientEnd.toInt(), Shader.TileMode.CLAMP
                    )
                    canvas.drawText(line, 0f, y, paint)
                    paint.shader = null
                }
                TextStylePreset.METALLIC -> {
                    paint.shader = LinearGradient(
                        0f, y + fm.ascent, 0f, y + fm.descent,
                        intArrayOf(0xFFFFFFFF.toInt(), 0xFFB8C0CC.toInt(), 0xFF4B5563.toInt(), 0xFFF3F4F6.toInt()),
                        floatArrayOf(0f, 0.35f, 0.55f, 1f), Shader.TileMode.CLAMP
                    )
                    canvas.drawText(line, 0f, y, paint)
                    paint.shader = null
                }
                TextStylePreset.OUTLINE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(4f, layer.textOutlineWidth) * scaleFactor
                    paint.color = layer.textColor.toInt()
                    canvas.drawText(line, 0f, y, paint)
                }
                else -> {
                    if (layer.shadowRadius > 0.5f) {
                        paint.setShadowLayer(
                            layer.shadowRadius * scaleFactor,
                            layer.shadowOffsetX * scaleFactor,
                            layer.shadowOffsetY * scaleFactor,
                            layer.shadowColor.toInt()
                        )
                    }
                    if (layer.textOutlineWidth > 0.5f) {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = layer.textOutlineWidth * scaleFactor
                        paint.color = layer.textOutlineColor.toInt()
                        canvas.drawText(line, 0f, y, paint)
                    }
                    paint.style = Paint.Style.FILL
                    paint.color = layer.textColor.toInt()
                    canvas.drawText(line, 0f, y, paint)
                }
            }
        }
        canvas.restore()
    }

    private fun drawShapeLayer(canvas: Canvas, layer: PixoraLayer, tr: LayerTransform, outW: Int, outH: Int, scaleFactor: Float) {
        val w = outW * layer.widthRatio
        val h = outH * layer.heightRatio
        canvas.save()
        applyTransform(canvas, tr, outW, outH)

        val path = buildShapePath(layer.shapeKind, w, h, layer.cornerRadius * scaleFactor)
        if (layer.fillEnabled && layer.shapeKind != ShapeKind.LINE && layer.shapeKind != ShapeKind.FRAME) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = layer.fillColor.toInt()
            }
            canvas.drawPath(path, fill)
        }
        val effectiveStroke = when (layer.shapeKind) {
            ShapeKind.LINE, ShapeKind.FRAME -> max(3f, layer.strokeWidth)
            else -> layer.strokeWidth
        }
        if (effectiveStroke > 0.2f) {
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = effectiveStroke * scaleFactor
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = layer.strokeColor.toInt()
            }
            canvas.drawPath(path, stroke)
        }
        canvas.restore()
    }

    private fun buildShapePath(kind: ShapeKind, w: Float, h: Float, radius: Float): Path {
        val p = Path()
        val hw = w / 2f; val hh = h / 2f
        val r = min(hw, hh)
        when (kind) {
            ShapeKind.RECTANGLE, ShapeKind.FRAME -> p.addRect(-hw, -hh, hw, hh, Path.Direction.CW)
            ShapeKind.ROUNDED_RECT -> p.addRoundRect(RectF(-hw, -hh, hw, hh), radius, radius, Path.Direction.CW)
            ShapeKind.CIRCLE -> p.addOval(RectF(-hw, -hh, hw, hh), Path.Direction.CW)
            ShapeKind.LINE -> { p.moveTo(-hw, 0f); p.lineTo(hw, 0f) }
            ShapeKind.TRIANGLE -> addPolygon(p, 3, r, -90.0)
            ShapeKind.PENTAGON -> addPolygon(p, 5, r, -90.0)
            ShapeKind.HEXAGON -> addPolygon(p, 6, r, -90.0)
            ShapeKind.STAR -> addStar(p, 5, r, r * 0.44f)
            ShapeKind.BADGE -> addStar(p, 12, r, r * 0.82f)
            ShapeKind.ARROW -> {
                p.moveTo(-hw, -hh * 0.3f)
                p.lineTo(hw * 0.2f, -hh * 0.3f)
                p.lineTo(hw * 0.2f, -hh)
                p.lineTo(hw, 0f)
                p.lineTo(hw * 0.2f, hh)
                p.lineTo(hw * 0.2f, hh * 0.3f)
                p.lineTo(-hw, hh * 0.3f)
                p.close()
            }
            ShapeKind.HEART -> {
                p.moveTo(0f, hh * 0.85f)
                p.cubicTo(-hw * 1.15f, hh * 0.2f, -hw * 0.95f, -hh * 0.95f, 0f, -hh * 0.25f)
                p.cubicTo(hw * 0.95f, -hh * 0.95f, hw * 1.15f, hh * 0.2f, 0f, hh * 0.85f)
                p.close()
            }
        }
        return p
    }

    private fun addPolygon(p: Path, sides: Int, r: Float, startDeg: Double) {
        for (i in 0 until sides) {
            val a = Math.toRadians(startDeg + i * 360.0 / sides)
            val x = (cos(a) * r).toFloat(); val y = (sin(a) * r).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }

    private fun addStar(p: Path, points: Int, outer: Float, inner: Float) {
        val total = points * 2
        for (i in 0 until total) {
            val rad = if (i % 2 == 0) outer else inner
            val a = -PI / 2.0 + i * PI / points
            val x = (cos(a) * rad).toFloat(); val y = (sin(a) * rad).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }

    private fun drawStickerLayer(canvas: Canvas, layer: PixoraLayer, tr: LayerTransform, outW: Int, outH: Int, scaleFactor: Float) {
        canvas.save()
        applyTransform(canvas, tr, outW, outH)
        val size = min(outW, outH) * layer.widthRatio
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.fillColor.toInt()
            textSize = size
            textAlign = Paint.Align.CENTER
        }
        val fm = p.fontMetrics
        val baseline = -(fm.ascent + fm.descent) / 2f
        canvas.drawText(layer.stickerKind.glyph, 0f, baseline, p)
        canvas.restore()
    }

    private fun drawDrawingLayer(canvas: Canvas, layer: PixoraLayer, tr: LayerTransform, outW: Int, outH: Int, scaleFactor: Float) {
        if (layer.strokes.isEmpty()) return
        canvas.save()
        applyTransform(canvas, tr, outW, outH)
        canvas.translate(-outW / 2f, -outH / 2f)
        for (stroke in layer.strokes) {
            drawStroke(canvas, stroke, outW, outH, scaleFactor, forceMaskWhite = false)
        }
        canvas.restore()
    }

    private fun applyLayerMask(target: Bitmap, strokes: List<DrawStroke>, inverted: Boolean, outW: Int, outH: Int, scaleFactor: Float) {
        val mask = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val mc = Canvas(mask)
        if (!inverted) {
            mc.drawColor(Color.WHITE) // fully visible until painted away
        }
        for (s in strokes) {
            drawStroke(mc, s.copy(isEraser = !s.isEraser && !inverted), outW, outH, scaleFactor, forceMaskWhite = true)
        }
        val p = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        Canvas(target).drawBitmap(mask, 0f, 0f, p)
        mask.recycle()
    }

    private fun drawStroke(canvas: Canvas, stroke: DrawStroke, outW: Int, outH: Int, scaleFactor: Float, forceMaskWhite: Boolean) {
        if (stroke.points.isEmpty()) return
        val path = Path()
        val first = stroke.points.first()
        path.moveTo(first.x * outW, first.y * outH)
        for (i in 1 until stroke.points.size) {
            val prev = stroke.points[i - 1]
            val cur = stroke.points[i]
            val mx = ((prev.x + cur.x) / 2f) * outW
            val my = ((prev.y + cur.y) / 2f) * outH
            path.quadTo(prev.x * outW, prev.y * outH, mx, my)
        }
        val last = stroke.points.last()
        path.lineTo(last.x * outW, last.y * outH)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (stroke.size * scaleFactor).coerceAtLeast(1.5f)
            strokeCap = if (stroke.style == BrushStyle.CALLIGRAPHY) Paint.Cap.SQUARE else Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        if (stroke.isEraser) {
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            canvas.drawPath(path, paint)
            return
        }

        val col = if (forceMaskWhite) Color.WHITE else stroke.color.toInt()
        val baseAlpha = (stroke.opacity.coerceIn(0f, 1f) * 255).roundToInt()
        paint.color = col
        paint.alpha = baseAlpha

        when (stroke.style) {
            BrushStyle.SOFT, BrushStyle.GLOW -> {
                paint.maskFilter = BlurMaskFilter(max(2f, paint.strokeWidth * 0.55f), BlurMaskFilter.Blur.NORMAL)
            }
            BrushStyle.WATERCOLOR -> {
                paint.alpha = (baseAlpha * 0.32f).roundToInt().coerceAtLeast(16)
                paint.maskFilter = BlurMaskFilter(max(2f, paint.strokeWidth * 0.35f), BlurMaskFilter.Blur.NORMAL)
            }
            BrushStyle.NEON -> {
                val glow = Paint(paint).apply {
                    strokeWidth = paint.strokeWidth * 1.9f
                    maskFilter = BlurMaskFilter(max(4f, paint.strokeWidth * 0.9f), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawPath(path, glow)
                paint.color = Color.WHITE
                paint.strokeWidth = paint.strokeWidth * 0.55f
            }
            BrushStyle.SKETCH -> {
                paint.strokeWidth = max(1f, paint.strokeWidth * 0.55f)
                paint.alpha = (baseAlpha * 0.72f).roundToInt()
                paint.pathEffect = DashPathEffect(floatArrayOf(paint.strokeWidth * 3f, paint.strokeWidth * 0.8f), 0f)
            }
            BrushStyle.TEXTURE -> {
                paint.pathEffect = DashPathEffect(floatArrayOf(paint.strokeWidth * 0.9f, paint.strokeWidth * 0.9f), 0f)
            }
            BrushStyle.OIL -> {
                paint.strokeWidth = paint.strokeWidth * 1.25f
                paint.maskFilter = BlurMaskFilter(max(1f, paint.strokeWidth * 0.14f), BlurMaskFilter.Blur.SOLID)
            }
            BrushStyle.CALLIGRAPHY -> {
                canvas.save()
                canvas.scale(1f, 0.55f)
                canvas.drawPath(path, paint)
                canvas.restore()
                return
            }
            else -> {
                if (stroke.hardness < 0.95f) {
                    paint.maskFilter = BlurMaskFilter(max(1f, paint.strokeWidth * (1f - stroke.hardness) * 0.5f), BlurMaskFilter.Blur.NORMAL)
                }
            }
        }
        canvas.drawPath(path, paint)
    }

    private fun applyAdjustmentsToBitmap(src: Bitmap, adj: AdjustmentValues, opacity: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(PixelProcessor.buildColorMatrix(adj))
        }
        c.drawBitmap(src, 0f, 0f, p)
        var cur = out
        if (adj.hasPixelPass()) {
            val px = PixelProcessor.applyPixelAdjustments(cur, adj)
            cur.recycle()
            cur = px
        }
        if (adj.vignette > 0.01f || adj.grain > 0.01f) {
            PixelProcessor.applyVignetteAndGrain(Canvas(cur), cur.width, cur.height, adj.vignette, adj.grain)
        }
        if (opacity < 0.99f) {
            val blended = src.copy(Bitmap.Config.ARGB_8888, true)
            Canvas(blended).drawBitmap(cur, 0f, 0f, Paint().apply { alpha = (opacity * 255).roundToInt() })
            cur.recycle()
            return blended
        }
        return cur
    }

    private fun applyBlendMode(paint: Paint, mode: BlendModeType) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            paint.blendMode = when (mode) {
                BlendModeType.NORMAL -> BlendMode.SRC_OVER
                BlendModeType.MULTIPLY -> BlendMode.MULTIPLY
                BlendModeType.SCREEN -> BlendMode.SCREEN
                BlendModeType.OVERLAY -> BlendMode.OVERLAY
                BlendModeType.SOFT_LIGHT -> BlendMode.SOFT_LIGHT
                BlendModeType.HARD_LIGHT -> BlendMode.HARD_LIGHT
                BlendModeType.DARKEN -> BlendMode.DARKEN
                BlendModeType.LIGHTEN -> BlendMode.LIGHTEN
                BlendModeType.COLOR_DODGE -> BlendMode.COLOR_DODGE
                BlendModeType.COLOR_BURN -> BlendMode.COLOR_BURN
                BlendModeType.DIFFERENCE -> BlendMode.DIFFERENCE
                BlendModeType.EXCLUSION -> BlendMode.EXCLUSION
                BlendModeType.HUE -> BlendMode.HUE
                BlendModeType.SATURATION -> BlendMode.SATURATION
                BlendModeType.COLOR -> BlendMode.COLOR
                BlendModeType.LUMINOSITY -> BlendMode.LUMINOSITY
            }
        } else {
            val pd = when (mode) {
                BlendModeType.MULTIPLY, BlendModeType.COLOR_BURN -> PorterDuff.Mode.MULTIPLY
                BlendModeType.SCREEN, BlendModeType.COLOR_DODGE -> PorterDuff.Mode.SCREEN
                BlendModeType.OVERLAY, BlendModeType.SOFT_LIGHT, BlendModeType.HARD_LIGHT -> PorterDuff.Mode.OVERLAY
                BlendModeType.DARKEN -> PorterDuff.Mode.DARKEN
                BlendModeType.LIGHTEN -> PorterDuff.Mode.LIGHTEN
                BlendModeType.DIFFERENCE, BlendModeType.EXCLUSION -> PorterDuff.Mode.XOR
                else -> PorterDuff.Mode.SRC_OVER
            }
            paint.xfermode = PorterDuffXfermode(pd)
        }
    }
}
