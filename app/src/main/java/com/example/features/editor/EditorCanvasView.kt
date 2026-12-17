package com.example.features.editor

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.core.engine.BrushTool
import com.example.core.engine.LayerType
import com.example.core.engine.SelectionTool
import com.example.core.engine.StrokePoint
import com.example.core.ui.BeforeAfterSlider
import com.example.core.ui.CheckerboardBackground
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun EditorCanvasView(
    state: EditorUiState,
    backdropColor: Color,
    viewModel: EditorViewModel,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val dashPhase by rememberInfiniteTransition(label = "ants").animateFloat(
        initialValue = 0f,
        targetValue = 28f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "dash"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(backdropColor)
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val availW = with(density) { (maxWidth - if (state.showRulers) 36.dp else 20.dp).toPx() }.coerceAtLeast(100f)
        val availH = with(density) { (maxHeight - if (state.showRulers) 36.dp else 20.dp).toPx() }.coerceAtLeast(100f)
        val docAspect = state.document.width.toFloat() / state.document.height.coerceAtLeast(1)
        val boxAspect = availW / availH
        val baseW = if (docAspect > boxAspect) availW else availH * docAspect
        val baseH = if (docAspect > boxAspect) availW / docAspect else availH
        val baseWDp = with(density) { baseW.toDp() }
        val baseHDp = with(density) { baseH.toDp() }

        if (state.compareMode && state.renderedBitmap != null && state.originalBitmap != null) {
            Box(modifier = Modifier.size(baseWDp, baseHDp)) {
                BeforeAfterSlider(before = state.originalBitmap, after = state.renderedBitmap, modifier = Modifier.fillMaxSize())
            }
        } else {
            val isStrokeMode = state.activeTool == EditorTool.DRAW || state.maskPaintMode
            val isSelectMode = state.activeTool == EditorTool.SELECT && !state.maskPaintMode
            val isLiquifyMode = state.liquifyActive

            Box(
                modifier = Modifier
                    .size(baseWDp, baseHDp)
                    .graphicsLayer(
                        scaleX = state.canvasZoom,
                        scaleY = state.canvasZoom,
                        translationX = state.canvasPanX,
                        translationY = state.canvasPanY,
                        rotationZ = state.canvasRotation
                    )
                    .shadow(16.dp)
                    .pointerInput(isStrokeMode, isSelectMode, isLiquifyMode, state.selectedLayerId, state.selection.kind, state.brushTool) {
                        awaitEachGesture {
                            val first = awaitFirstDown(requireUnconsumed = false)
                            var warpStart = Offset(first.position.x / baseW, first.position.y / baseH)
                            var selStart = warpStart
                            var multiTouchUsed = false
                            var movedLayer = false
                            var lastPos = first.position

                            if (isStrokeMode) {
                                viewModel.beginStroke(StrokePoint((first.position.x / baseW).coerceIn(0f, 1f), (first.position.y / baseH).coerceIn(0f, 1f)))
                            } else if (isSelectMode) {
                                when (state.selection.kind) {
                                    SelectionTool.MAGIC_WAND -> {
                                        viewModel.runMagicWand(selStart.x.coerceIn(0f, 1f), selStart.y.coerceIn(0f, 1f))
                                    }
                                    SelectionTool.LASSO, SelectionTool.BRUSH -> {
                                        viewModel.updateSelection { it.copy(active = true, lassoPoints = listOf(StrokePoint(selStart.x, selStart.y))) }
                                    }
                                    else -> {
                                        viewModel.updateSelection { it.copy(active = true, left = selStart.x, top = selStart.y, right = selStart.x + 0.02f, bottom = selStart.y + 0.02f) }
                                    }
                                }
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    multiTouchUsed = true
                                    val z = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val rot = event.calculateRotation()
                                    if (z != 1f || pan != Offset.Zero || abs(rot) > 0.2f) {
                                        val cur = viewModel.ui.value
                                        viewModel.updateViewport(
                                            cur.canvasZoom * z,
                                            cur.canvasPanX + pan.x,
                                            cur.canvasPanY + pan.y,
                                            cur.canvasRotation + rot
                                        )
                                    }
                                    pressed.forEach { it.consume() }
                                    continue
                                }

                                val change = pressed.first()
                                val delta = change.position - lastPos
                                lastPos = change.position
                                val nx = (change.position.x / baseW).coerceIn(0f, 1f)
                                val ny = (change.position.y / baseH).coerceIn(0f, 1f)

                                when {
                                    isStrokeMode -> {
                                        if (state.brushTool != BrushTool.EYEDROPPER) {
                                            viewModel.appendStroke(StrokePoint(nx, ny))
                                        }
                                        change.consume()
                                    }
                                    isLiquifyMode -> {
                                        change.consume()
                                    }
                                    isSelectMode -> {
                                        when (state.selection.kind) {
                                            SelectionTool.LASSO, SelectionTool.BRUSH -> {
                                                viewModel.updateSelection { it.copy(lassoPoints = it.lassoPoints + StrokePoint(nx, ny)) }
                                            }
                                            SelectionTool.RECTANGLE, SelectionTool.ELLIPSE -> {
                                                viewModel.updateSelection {
                                                    it.copy(
                                                        left = min(selStart.x, nx),
                                                        top = min(selStart.y, ny),
                                                        right = maxOf(selStart.x, nx),
                                                        bottom = maxOf(selStart.y, ny)
                                                    )
                                                }
                                            }
                                            else -> {}
                                        }
                                        change.consume()
                                    }
                                    !multiTouchUsed && state.selectedLayerId != null -> {
                                        if (delta != Offset.Zero) {
                                            movedLayer = true
                                            viewModel.dragSelectedLayer(delta.x / baseW, delta.y / baseH, finished = false)
                                            change.consume()
                                        }
                                    }
                                }
                            }

                            if (isStrokeMode && !multiTouchUsed) {
                                viewModel.endStroke()
                            } else if (isLiquifyMode && !multiTouchUsed) {
                                val ex = (lastPos.x / baseW).coerceIn(0f, 1f)
                                val ey = (lastPos.y / baseH).coerceIn(0f, 1f)
                                viewModel.addWarp(warpStart.x, warpStart.y, ex, ey)
                            } else if (movedLayer) {
                                viewModel.dragSelectedLayer(0f, 0f, finished = true)
                            }
                        }
                    }
            ) {
                CheckerboardBackground(Modifier.fillMaxSize(), cellDp = 12f)

                val bmp = state.renderedBitmap
                if (bmp != null) {
                    val img = remember(bmp) { bmp.asImageBitmap() }
                    Image(
                        bitmap = img,
                        contentDescription = "Editing canvas",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Live overlays: in-progress stroke, grid, snap guides, selection box, marching ants
                val accent = MaterialTheme.colorScheme.primary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Grid
                    if (state.showGrid) {
                        val gridColor = Color.White.copy(alpha = 0.22f)
                        for (i in 1..2) {
                            val gx = size.width * i / 3f
                            val gy = size.height * i / 3f
                            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        }
                    }

                    // Snap alignment guides
                    if (state.snapGuideX) {
                        drawLine(Color(0xFFF59E0B), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 2f)
                    }
                    if (state.snapGuideY) {
                        drawLine(Color(0xFFF59E0B), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 2f)
                    }

                    // In-progress stroke
                    state.inProgressStroke?.let { s ->
                        if (s.points.size >= 2) {
                            val path = Path().apply {
                                moveTo(s.points.first().x * size.width, s.points.first().y * size.height)
                                s.points.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                            }
                            val strokeW = (s.size * (size.width / state.document.width.coerceAtLeast(1))).coerceAtLeast(2f)
                            drawPath(
                                path = path,
                                color = if (state.maskPaintMode) Color(0x99EC4899) else Color(s.color.toInt()).copy(alpha = s.opacity),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    // Selected layer bounding handles
                    val sel = state.selectedLayer
                    if (sel != null && !state.fullScreen && !isStrokeMode && !isSelectMode && !state.isPlaying &&
                        sel.type in listOf(LayerType.TEXT, LayerType.SHAPE, LayerType.STICKER, LayerType.IMAGE)
                    ) {
                        val cx = sel.transform.x * size.width
                        val cy = sel.transform.y * size.height
                        val bw = (if (sel.type == LayerType.TEXT) 0.56f else sel.widthRatio) * size.width * sel.transform.scaleX
                        val bh = (if (sel.type == LayerType.TEXT) 0.18f else sel.heightRatio) * size.height * sel.transform.scaleY
                        val left = cx - bw / 2f; val top = cy - bh / 2f
                        drawRect(accent, Offset(left, top), Size(bw, bh), style = Stroke(width = 1.6.dp.toPx()))
                        listOf(
                            Offset(left, top), Offset(left + bw, top),
                            Offset(left, top + bh), Offset(left + bw, top + bh)
                        ).forEach { corner ->
                            drawCircle(Color.White, 5.dp.toPx(), corner)
                            drawCircle(accent, 5.dp.toPx(), corner, style = Stroke(1.8.dp.toPx()))
                        }
                    }

                    // Marching ants selection overlay
                    if (state.selection.active) {
                        val s = state.selection
                        val ants = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), dashPhase))
                        val darkAnts = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), dashPhase + 11f))
                        when (s.kind) {
                            SelectionTool.LASSO, SelectionTool.BRUSH -> {
                                if (s.lassoPoints.size >= 2) {
                                    val p = Path().apply {
                                        moveTo(s.lassoPoints.first().x * size.width, s.lassoPoints.first().y * size.height)
                                        s.lassoPoints.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                                        close()
                                    }
                                    drawPath(p, Color.Black, style = darkAnts)
                                    drawPath(p, Color.White, style = ants)
                                }
                            }
                            SelectionTool.ELLIPSE -> {
                                val tl = Offset(s.left * size.width, s.top * size.height)
                                val sz = Size((s.right - s.left) * size.width, (s.bottom - s.top) * size.height)
                                drawOval(Color.Black, tl, sz, style = darkAnts)
                                drawOval(Color.White, tl, sz, style = ants)
                            }
                            else -> {
                                val tl = Offset(s.left * size.width, s.top * size.height)
                                val sz = Size((s.right - s.left) * size.width, (s.bottom - s.top) * size.height)
                                drawRect(Color.Black, tl, sz, style = darkAnts)
                                drawRect(Color.White, tl, sz, style = ants)
                            }
                        }
                    }
                }
            }
        }

        // Rulers overlay
        if (state.showRulers) {
            Canvas(modifier = Modifier.align(Alignment.TopStart).width(maxWidth).height(18.dp).background(Color(0xCC12141A))) {
                val step = 12.dp.toPx()
                var x = 0f; var i = 0
                while (x < size.width) {
                    val h = if (i % 5 == 0) size.height * 0.7f else size.height * 0.35f
                    drawLine(Color.White.copy(0.55f), Offset(x, size.height - h), Offset(x, size.height), 1f)
                    x += step; i++
                }
            }
            Canvas(modifier = Modifier.align(Alignment.TopStart).width(18.dp).height(maxHeight).background(Color(0xCC12141A))) {
                val step = 12.dp.toPx()
                var y = 0f; var i = 0
                while (y < size.height) {
                    val w = if (i % 5 == 0) size.width * 0.7f else size.width * 0.35f
                    drawLine(Color.White.copy(0.55f), Offset(size.width - w, y), Offset(size.width, y), 1f)
                    y += step; i++
                }
            }
        }

        // Mode indicator badge
        if (state.maskPaintMode || state.liquifyActive || state.canvasZoom != 1f) {
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = if (state.showRulers) 24.dp else 8.dp)
            ) {
                val text = when {
                    state.maskPaintMode -> if (state.maskEraseReveal) "MASK: REVEAL" else "MASK: HIDE"
                    state.liquifyActive -> "LIQUIFY: ${state.liquifyMode.uppercase()}"
                    else -> "${(state.canvasZoom * 100).roundToInt()}%  •  ${state.document.width}×${state.document.height}"
                }
                Text(text, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }

        if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(36.dp))
        }
    }
}
