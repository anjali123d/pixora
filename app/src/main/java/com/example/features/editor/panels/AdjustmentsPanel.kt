package com.example.features.editor.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.core.engine.AdjustmentValues
import com.example.core.ui.ColorSwatchRow
import com.example.core.ui.StudioSlider
import com.example.features.editor.EditorUiState
import com.example.features.editor.EditorViewModel
import kotlin.math.roundToInt

private data class AdjParam(val key: String, val label: String, val range: ClosedFloatingPointRange<Float> = -1f..1f)

private val basicParams = listOf(
    AdjParam("exposure", "Exposure"),
    AdjParam("brightness", "Brightness"),
    AdjParam("contrast", "Contrast"),
    AdjParam("highlights", "Highlights"),
    AdjParam("shadows", "Shadows"),
    AdjParam("whites", "Whites"),
    AdjParam("blacks", "Blacks"),
    AdjParam("saturation", "Saturation"),
    AdjParam("vibrance", "Vibrance"),
    AdjParam("temperature", "Temperature"),
    AdjParam("tint", "Tint"),
    AdjParam("hue", "Hue"),
    AdjParam("gamma", "Gamma"),
    AdjParam("clarity", "Clarity"),
    AdjParam("sharpness", "Sharpness", 0f..1f),
    AdjParam("vignette", "Vignette", 0f..1f),
    AdjParam("grain", "Grain", 0f..1f)
)

@Composable
fun AdjustmentsPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    modifier: Modifier = Modifier
) {
    val subTabs = listOf("Basic", "Curves", "HSL", "Grade", "Palette")
    var subTab by remember { mutableStateOf("Basic") }
    var activeParam by remember { mutableStateOf(basicParams.first()) }
    var showSavePreset by remember { mutableStateOf(false) }
    val adj = state.activeAdjustments

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                items(subTabs) { t ->
                    FilterChip(selected = subTab == t, onClick = { subTab = t }, label = { Text(t) })
                }
            }
            TextButton(onClick = { showSavePreset = true }) { Text("Save") }
            TextButton(onClick = { viewModel.resetAdjustments() }) { Text("Reset") }
        }

        // Scope toggle (Global vs Selected Layer)
        if (state.selectedLayer != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = state.adjustGlobal, onClick = { viewModel.setAdjustGlobal(true) }, label = { Text("Whole Canvas") })
                FilterChip(selected = !state.adjustGlobal, onClick = { viewModel.setAdjustGlobal(false) }, label = { Text("Layer: ${state.selectedLayer!!.name.take(14)}") })
            }
        }

        when (subTab) {
            "Basic" -> {
                val curVal = getParamValue(adj, activeParam.key)
                StudioSlider(
                    label = activeParam.label,
                    value = curVal,
                    valueRange = activeParam.range,
                    onValueChange = { v -> viewModel.updateAdjustments(activeParam.label, finish = false) { setParamValue(it, activeParam.key, v) } },
                    onValueChangeFinished = { viewModel.updateAdjustments(activeParam.label, finish = true) { it } }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(basicParams) { p ->
                        val v = getParamValue(adj, p.key)
                        val modified = kotlin.math.abs(v) > 0.01f
                        FilterChip(
                            selected = activeParam.key == p.key,
                            onClick = { activeParam = p },
                            label = {
                                Text(if (modified) "${p.label} ${(v * 100).roundToInt()}" else p.label)
                            }
                        )
                    }
                }
            }
            "Curves" -> {
                var channel by remember { mutableStateOf("RGB") }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("RGB", "Red", "Green", "Blue").forEach { ch ->
                        FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch) })
                    }
                }
                val pts = when (channel) {
                    "Red" -> adj.curveRed; "Green" -> adj.curveGreen; "Blue" -> adj.curveBlue; else -> adj.curveRgb
                }
                val lineColor = when (channel) {
                    "Red" -> Color(0xFFEF4444); "Green" -> Color(0xFF22C55E); "Blue" -> Color(0xFF3B82F6); else -> Color.White
                }
                var activeNode by remember { mutableIntStateOf(2) }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .pointerInput(channel, pts) {
                            detectDragGestures(
                                onDragStart = { off ->
                                    val fx = (off.x / size.width).coerceIn(0f, 1f)
                                    activeNode = (fx * 4f).roundToInt().coerceIn(0, 4)
                                },
                                onDragEnd = { viewModel.updateAdjustments("Tone Curve", finish = true) { it } }
                            ) { change, _ ->
                                val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                                val next = pts.toMutableList().apply { this[activeNode] = ny }
                                viewModel.updateAdjustments("Tone Curve", finish = false) { a ->
                                    when (channel) {
                                        "Red" -> a.copy(curveRed = next)
                                        "Green" -> a.copy(curveGreen = next)
                                        "Blue" -> a.copy(curveBlue = next)
                                        else -> a.copy(curveRgb = next)
                                    }
                                }
                                change.consume()
                            }
                        }
                ) {
                    drawLine(Color.White.copy(0.18f), Offset(0f, size.height), Offset(size.width, 0f), 1.2f)
                    val path = Path()
                    pts.forEachIndexed { idx, py ->
                        val x = size.width * idx / 4f
                        val y = size.height * (1f - py)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, lineColor, style = Stroke(2.5.dp.toPx()))
                    pts.forEachIndexed { idx, py ->
                        val x = size.width * idx / 4f
                        val y = size.height * (1f - py)
                        drawCircle(lineColor, if (idx == activeNode) 7.dp.toPx() else 5.dp.toPx(), Offset(x, y))
                        drawCircle(Color.Black, 3.dp.toPx(), Offset(x, y))
                    }
                }
            }
            "HSL" -> {
                var band by remember { mutableStateOf("Reds") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Reds" to Color(0xFFEF4444), "Greens" to Color(0xFF22C55E), "Blues" to Color(0xFF3B82F6)).forEach { (b, c) ->
                        FilterChip(
                            selected = band == b,
                            onClick = { band = b },
                            label = { Text(b) },
                            leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(c)) }
                        )
                    }
                }
                val (h, s, l) = when (band) {
                    "Reds" -> Triple(adj.hslRedHue, adj.hslRedSat, adj.hslRedLum)
                    "Greens" -> Triple(adj.hslGreenHue, adj.hslGreenSat, adj.hslGreenLum)
                    else -> Triple(adj.hslBlueHue, adj.hslBlueSat, adj.hslBlueLum)
                }
                StudioSlider("Hue", h, onValueChange = { v -> viewModel.updateAdjustments("HSL", false) { a -> when (band) { "Reds" -> a.copy(hslRedHue = v); "Greens" -> a.copy(hslGreenHue = v); else -> a.copy(hslBlueHue = v) } } }, onValueChangeFinished = { viewModel.updateAdjustments("HSL", true) { it } })
                StudioSlider("Saturation", s, onValueChange = { v -> viewModel.updateAdjustments("HSL", false) { a -> when (band) { "Reds" -> a.copy(hslRedSat = v); "Greens" -> a.copy(hslGreenSat = v); else -> a.copy(hslBlueSat = v) } } }, onValueChangeFinished = { viewModel.updateAdjustments("HSL", true) { it } })
                StudioSlider("Luminance", l, onValueChange = { v -> viewModel.updateAdjustments("HSL", false) { a -> when (band) { "Reds" -> a.copy(hslRedLum = v); "Greens" -> a.copy(hslGreenLum = v); else -> a.copy(hslBlueLum = v) } } }, onValueChangeFinished = { viewModel.updateAdjustments("HSL", true) { it } })
            }
            "Grade" -> {
                Column(modifier = Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Shadow Tint", style = MaterialTheme.typography.labelLarge)
                    ColorSwatchRow(selectedColor = adj.shadowTintColor, onSelect = { c -> viewModel.updateAdjustments("Shadow Tint", true) { it.copy(shadowTintColor = c) } })
                    StudioSlider("Shadow Amount", adj.shadowTintAmount, 0f..1f, onValueChange = { v -> viewModel.updateAdjustments("Shadow Tint", false) { it.copy(shadowTintAmount = v) } }, onValueChangeFinished = { viewModel.updateAdjustments("Shadow Tint", true) { it } })

                    Text("Highlight Tint", style = MaterialTheme.typography.labelLarge)
                    ColorSwatchRow(selectedColor = adj.highlightTintColor, onSelect = { c -> viewModel.updateAdjustments("Highlight Tint", true) { it.copy(highlightTintColor = c) } })
                    StudioSlider("Highlight Amount", adj.highlightTintAmount, 0f..1f, onValueChange = { v -> viewModel.updateAdjustments("Highlight Tint", false) { it.copy(highlightTintAmount = v) } }, onValueChangeFinished = { viewModel.updateAdjustments("Highlight Tint", true) { it } })

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Gradient Map (Duotone)", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = adj.gradientMapEnabled, onCheckedChange = { en -> viewModel.updateAdjustments("Gradient Map", true) { it.copy(gradientMapEnabled = en) } })
                    }
                    if (adj.gradientMapEnabled) {
                        ColorSwatchRow(selectedColor = adj.gradientMapDark, onSelect = { c -> viewModel.updateAdjustments("Gradient Dark", true) { it.copy(gradientMapDark = c) } })
                        ColorSwatchRow(selectedColor = adj.gradientMapLight, onSelect = { c -> viewModel.updateAdjustments("Gradient Light", true) { it.copy(gradientMapLight = c) } })
                    }
                }
            }
            "Palette" -> {
                FilledTonalButton(onClick = { viewModel.extractPalette() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Extract Dominant Palette from Canvas")
                }
                if (state.extractedPalette.isNotEmpty()) {
                    Text("Tap a swatch to load it into Brush & Accent Color", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.extractedPalette.forEach { hex ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(hex.toInt()))
                                        .border(1.dp, Color.White.copy(0.25f), RoundedCornerShape(10.dp))
                                        .clickable {
                                            viewModel.setBrushColor(hex)
                                            viewModel.postMessage("Loaded #${String.format("%06X", hex and 0xFFFFFF)}")
                                        }
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("#${String.format("%06X", hex and 0xFFFFFF)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSavePreset) {
        var name by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Custom") }
        AlertDialog(
            onDismissRequest = { showSavePreset = false },
            title = { Text("Save Editing Preset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Preset Name") }, singleLine = true)
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) viewModel.saveCurrentAsPreset(name, cat.ifBlank { "Custom" })
                    showSavePreset = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSavePreset = false }) { Text("Cancel") } }
        )
    }
}

private fun getParamValue(a: AdjustmentValues, key: String): Float = when (key) {
    "exposure" -> a.exposure; "brightness" -> a.brightness; "contrast" -> a.contrast
    "highlights" -> a.highlights; "shadows" -> a.shadows; "whites" -> a.whites; "blacks" -> a.blacks
    "saturation" -> a.saturation; "vibrance" -> a.vibrance; "temperature" -> a.temperature
    "tint" -> a.tint; "hue" -> a.hue; "gamma" -> a.gamma; "clarity" -> a.clarity
    "sharpness" -> a.sharpness; "vignette" -> a.vignette; "grain" -> a.grain
    else -> 0f
}

private fun setParamValue(a: AdjustmentValues, key: String, v: Float): AdjustmentValues = when (key) {
    "exposure" -> a.copy(exposure = v); "brightness" -> a.copy(brightness = v); "contrast" -> a.copy(contrast = v)
    "highlights" -> a.copy(highlights = v); "shadows" -> a.copy(shadows = v); "whites" -> a.copy(whites = v); "blacks" -> a.copy(blacks = v)
    "saturation" -> a.copy(saturation = v); "vibrance" -> a.copy(vibrance = v); "temperature" -> a.copy(temperature = v)
    "tint" -> a.copy(tint = v); "hue" -> a.copy(hue = v); "gamma" -> a.copy(gamma = v); "clarity" -> a.copy(clarity = v)
    "sharpness" -> a.copy(sharpness = v); "vignette" -> a.copy(vignette = v); "grain" -> a.copy(grain = v)
    else -> a
}
