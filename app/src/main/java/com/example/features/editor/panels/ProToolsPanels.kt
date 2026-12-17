package com.example.features.editor.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.engine.LayerTransform
import com.example.core.engine.SelectionTool
import com.example.core.ui.StudioSlider
import com.example.features.editor.EditorUiState
import com.example.features.editor.EditorViewModel
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SelectionMaskPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onLaunchAiCutout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 250.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Selection & Masking", style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SelectionTool.entries) { tool ->
                FilterChip(
                    selected = !state.maskPaintMode && state.selection.kind == tool,
                    onClick = {
                        viewModel.setMaskPaintMode(false)
                        if (tool == SelectionTool.SUBJECT_AI) onLaunchAiCutout()
                        else viewModel.setSelectionTool(tool)
                    },
                    label = { Text(tool.label) },
                    leadingIcon = if (tool == SelectionTool.SUBJECT_AI) { { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(14.dp)) } } else null
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { FilterChip(selected = state.selection.inverted, onClick = { viewModel.updateSelection { it.copy(inverted = !it.inverted) } }, label = { Text("Invert") }) }
            item { FilterChip(selected = false, onClick = { viewModel.expandContractSelection(0.03f) }, label = { Text("Expand") }) }
            item { FilterChip(selected = false, onClick = { viewModel.expandContractSelection(-0.03f) }, label = { Text("Contract") }) }
            item { FilterChip(selected = false, onClick = { viewModel.clearSelection() }, label = { Text("Clear") }) }
        }
        StudioSlider("Feather", state.selection.feather, 0f..1f, "${(state.selection.feather * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateSelection { it.copy(feather = v) } }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { viewModel.convertSelectionToMask() }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Text("Apply as Mask")
            }
            FilledTonalButton(
                onClick = { viewModel.setMaskPaintMode(!state.maskPaintMode, reveal = false) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (state.maskPaintMode && !state.maskEraseReveal) "Stop Hide Brush" else "Mask Hide Brush")
            }
        }
        if (state.maskPaintMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !state.maskEraseReveal, onClick = { viewModel.setMaskPaintMode(true, false) }, label = { Text("Hide") })
                FilterChip(selected = state.maskEraseReveal, onClick = { viewModel.setMaskPaintMode(true, true) }, label = { Text("Reveal") })
            }
        }
    }
}

@Composable
fun ManipulationPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onPickDoubleExposure: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sel = state.selectedLayer
    val tr = sel?.transform ?: LayerTransform()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 270.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Transform, Crop & Liquify", style = MaterialTheme.typography.titleMedium)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilledTonalButton(onClick = onPickDoubleExposure) {
                    Icon(Icons.Rounded.Layers, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Double Exposure")
                }
            }
            item { FilledTonalButton(onClick = { viewModel.updateTransform("Flip H") { it.copy(flipH = !it.flipH) } }) { Icon(Icons.Rounded.Flip, null, modifier = Modifier.size(16.dp)); Text(" Flip H") } }
            item { FilledTonalButton(onClick = { viewModel.updateTransform("Flip V") { it.copy(flipV = !it.flipV) } }) { Text("Flip V") } }
            item { FilledTonalButton(onClick = { viewModel.updateTransform("Rotate 90") { it.copy(rotation = (it.rotation + 90f) % 360f) } }) { Icon(Icons.Rounded.RotateRight, null, modifier = Modifier.size(16.dp)); Text(" 90°") } }
            item { FilledTonalButton(onClick = { viewModel.toggleReflection() }) { Text(if (sel?.reflectionEnabled == true) "Reflection On" else "Reflection") } }
            item { FilledTonalButton(onClick = { viewModel.applyQuickDropShadow() }) { Text("Drop Shadow") } }
            item { FilledTonalButton(onClick = { viewModel.updateTransform("Reset Transform") { LayerTransform() } }) { Text("Reset") } }
        }

        // Liquify warp
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Liquify:", style = MaterialTheme.typography.labelLarge)
            listOf("push" to "Push", "bloat" to "Bloat", "pinch" to "Pinch").forEach { (m, lbl) ->
                FilterChip(
                    selected = state.liquifyActive && state.liquifyMode == m,
                    onClick = { viewModel.setLiquifyMode(!(state.liquifyActive && state.liquifyMode == m), m) },
                    label = { Text(lbl) }
                )
            }
            if ((sel?.warpPoints?.isNotEmpty()) == true) {
                FilterChip(selected = false, onClick = { viewModel.clearWarps() }, label = { Text("Clear") })
            }
        }

        StudioSlider("Scale", tr.scaleX, 0.15f..3.0f, "${(tr.scaleX * 100).roundToInt()}%",
            onValueChange = { v -> viewModel.updateTransform("Scale", false) { it.copy(scaleX = v, scaleY = v) } },
            onValueChangeFinished = { viewModel.updateTransform("Scale", true) { it } }
        )
        StudioSlider("Rotation", tr.rotation, -180f..180f, "${tr.rotation.roundToInt()}°",
            onValueChange = { v -> viewModel.updateTransform("Rotate", false) { it.copy(rotation = v) } },
            onValueChangeFinished = { viewModel.updateTransform("Rotate", true) { it } }
        )
        StudioSlider("Perspective Tilt X", tr.skewX, -0.55f..0.55f, String.format(Locale.US, "%.2f", tr.skewX),
            onValueChange = { v -> viewModel.updateTransform("Tilt X", false) { it.copy(skewX = v) } },
            onValueChangeFinished = { viewModel.updateTransform("Tilt X", true) { it } }
        )
        StudioSlider("Perspective Tilt Y", tr.skewY, -0.55f..0.55f, String.format(Locale.US, "%.2f", tr.skewY),
            onValueChange = { v -> viewModel.updateTransform("Tilt Y", false) { it.copy(skewY = v) } },
            onValueChangeFinished = { viewModel.updateTransform("Tilt Y", true) { it } }
        )

        Text("Crop Canvas Aspect", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(Triple("1:1", 1f, 1f), Triple("4:5", 4f, 5f), Triple("3:4", 3f, 4f), Triple("9:16", 9f, 16f), Triple("4:3", 4f, 3f), Triple("16:9", 16f, 9f))) { (lbl, w, h) ->
                FilterChip(selected = false, onClick = { viewModel.cropToAspect(w, h) }, label = { Text(lbl) })
            }
        }
    }
}

@Composable
fun AnimationPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onExportGif: () -> Unit,
    modifier: Modifier = Modifier
) {
    val doc = state.document
    val sel = state.selectedLayer
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.togglePlayback() }) {
                    Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause")
                }
                Text(
                    String.format(Locale.US, "%.1fs / %.1fs", state.playbackTimeMs / 1000f, doc.animationDurationMs / 1000f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = { viewModel.addOrUpdateKeyframe() }) {
                    Icon(Icons.Rounded.Diamond, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Keyframe")
                }
                Button(onClick = onExportGif) { Text("GIF") }
            }
        }

        // Scrubber with keyframe markers
        Slider(
            value = state.playbackTimeMs.toFloat(),
            onValueChange = { viewModel.setPlaybackTime(it.roundToInt()) },
            valueRange = 0f..doc.animationDurationMs.toFloat().coerceAtLeast(1000f)
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            val dur = doc.animationDurationMs.toFloat().coerceAtLeast(1f)
            sel?.keyframes?.forEach { kf ->
                val x = (kf.timeMs / dur) * size.width
                drawCircle(Color(0xFFF59E0B), 5.dp.toPx(), Offset(x, size.height / 2f))
            }
            val px = (state.playbackTimeMs / dur) * size.width
            drawLine(accent, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2.5.dp.toPx())
        }

        Text("Quick Motion (${sel?.name ?: "Select a layer"})", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("fade" to "Fade In", "slide" to "Slide Up", "zoom" to "Zoom Pop", "spin" to "Spin", "pulse" to "Pulse", "float" to "Float")) { (k, lbl) ->
                FilterChip(selected = false, onClick = { viewModel.applyMotionPreset(k) }, label = { Text(lbl) })
            }
            item { FilterChip(selected = false, onClick = { viewModel.clearKeyframes() }, label = { Text("Clear") }) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(2000 to "2s", 3000 to "3s", 5000 to "5s").forEach { (ms, lbl) ->
                FilterChip(selected = doc.animationDurationMs == ms, onClick = { viewModel.setAnimationConfig(ms, doc.animationFps) }, label = { Text(lbl) })
            }
            listOf(10, 12, 16).forEach { fps ->
                FilterChip(selected = doc.animationFps == fps, onClick = { viewModel.setAnimationConfig(doc.animationDurationMs, fps) }, label = { Text("${fps}fps") })
            }
        }
    }
}
