package com.example.features.editor.panels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.engine.BrushStyle
import com.example.core.engine.BrushTool
import com.example.core.engine.LayerType
import com.example.core.engine.ShapeKind
import com.example.core.engine.StickerKind
import com.example.core.engine.TextAlignMode
import com.example.core.engine.TextStylePreset
import com.example.core.ui.ColorSwatchRow
import com.example.core.ui.StudioSlider
import com.example.data.local.AssetEntity
import com.example.features.editor.EditorUiState
import com.example.features.editor.EditorViewModel
import com.example.ui.theme.StudioFont
import kotlin.math.roundToInt

@Composable
fun DrawingPanel(state: EditorUiState, viewModel: EditorViewModel, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Draw & Paint", style = MaterialTheme.typography.titleMedium)
            Row {
                IconButton(onClick = { viewModel.addDrawingLayer() }) { Icon(Icons.Rounded.Add, "New drawing layer") }
                IconButton(onClick = { viewModel.clearDrawingStrokes() }) { Icon(Icons.Rounded.Delete, "Clear strokes") }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BrushTool.entries) { tool ->
                FilterChip(selected = state.brushTool == tool, onClick = { viewModel.setBrushTool(tool) }, label = { Text(tool.label) })
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BrushStyle.entries) { style ->
                FilterChip(selected = state.brushStyle == style, onClick = { viewModel.setBrushStyle(style) }, label = { Text(style.label) })
            }
        }
        ColorSwatchRow(selectedColor = state.brushColor, onSelect = { viewModel.setBrushColor(it) })
        StudioSlider("Size", state.brushSize, 2f..120f, "${state.brushSize.roundToInt()} px", onValueChange = { viewModel.setBrushSize(it) })
        StudioSlider("Opacity", state.brushOpacity, 0.05f..1f, "${(state.brushOpacity * 100).roundToInt()}%", onValueChange = { viewModel.setBrushOpacity(it) })
        StudioSlider("Hardness", state.brushHardness, 0f..1f, "${(state.brushHardness * 100).roundToInt()}%", onValueChange = { viewModel.setBrushHardness(it) })
    }
}

@Composable
fun TypographyPanel(
    state: EditorUiState,
    customFonts: List<AssetEntity>,
    viewModel: EditorViewModel,
    onImportFont: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sel = state.selectedLayer
    val isText = sel?.type == LayerType.TEXT

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isText) {
            Button(onClick = { viewModel.addTextLayer("PIXORA") }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Add New Text Layer")
            }
            Text("Or tap an existing Text layer in Layers to edit its typography.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return
        }

        val layer = sel!!
        OutlinedTextField(
            value = layer.text,
            onValueChange = { txt -> viewModel.updateTextLayer("Edit Text", false) { it.copy(text = txt, name = txt.lineSequence().firstOrNull()?.take(18).orEmpty().ifBlank { "Text" }) } },
            label = { Text("Text Content") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(onClick = { viewModel.addTextLayer("NEW TEXT") }) { Text("+ Add") }
            FilledTonalButton(onClick = onImportFont) {
                Icon(Icons.Rounded.FontDownload, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Font")
            }
            IconButton(onClick = { viewModel.updateTextLayer("Bold") { it.copy(isBold = !it.isBold) } }) {
                Icon(Icons.Rounded.FormatBold, "Bold", tint = if (layer.isBold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
            IconButton(onClick = { viewModel.updateTextLayer("Italic") { it.copy(isItalic = !it.isItalic) } }) {
                Icon(Icons.Rounded.FormatItalic, "Italic", tint = if (layer.isItalic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
            IconButton(onClick = {
                val next = when (layer.textAlign) {
                    TextAlignMode.LEFT -> TextAlignMode.CENTER
                    TextAlignMode.CENTER -> TextAlignMode.RIGHT
                    TextAlignMode.RIGHT -> TextAlignMode.LEFT
                }
                viewModel.updateTextLayer("Align") { it.copy(textAlign = next) }
            }) {
                val ic = when (layer.textAlign) {
                    TextAlignMode.LEFT -> Icons.Rounded.FormatAlignLeft
                    TextAlignMode.CENTER -> Icons.Rounded.FormatAlignCenter
                    TextAlignMode.RIGHT -> Icons.Rounded.FormatAlignRight
                }
                Icon(ic, "Text alignment")
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(StudioFont.entries) { sf ->
                FilterChip(
                    selected = layer.customFontPath == null && layer.fontKey == sf.key,
                    onClick = { viewModel.updateTextLayer("Font") { it.copy(fontKey = sf.key, customFontPath = null) } },
                    label = { Text(sf.label, fontFamily = sf.family) }
                )
            }
            items(customFonts, key = { it.id }) { cf ->
                FilterChip(
                    selected = layer.customFontPath == cf.filePath,
                    onClick = { viewModel.updateTextLayer("Font") { it.copy(customFontPath = cf.filePath) } },
                    label = { Text(cf.name) }
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TextStylePreset.entries) { preset ->
                FilterChip(selected = layer.textStyle == preset, onClick = { viewModel.updateTextLayer("Text Style") { it.copy(textStyle = preset) } }, label = { Text(preset.label) })
            }
        }

        Text("Color", style = MaterialTheme.typography.labelMedium)
        ColorSwatchRow(selectedColor = layer.textColor, onSelect = { c -> viewModel.updateTextLayer("Text Color") { it.copy(textColor = c) } })
        if (layer.textStyle == TextStylePreset.GRADIENT || layer.textStyle == TextStylePreset.MASKED_PILL) {
            Text(if (layer.textStyle == TextStylePreset.GRADIENT) "Gradient End" else "Badge Color", style = MaterialTheme.typography.labelMedium)
            ColorSwatchRow(selectedColor = layer.textGradientEnd, onSelect = { c -> viewModel.updateTextLayer("Gradient Color") { it.copy(textGradientEnd = c) } })
        }

        StudioSlider("Size", layer.fontSizeSp, 16f..240f, "${layer.fontSizeSp.roundToInt()} sp",
            onValueChange = { v -> viewModel.updateTextLayer("Size", false) { it.copy(fontSizeSp = v) } },
            onValueChangeFinished = { viewModel.updateTextLayer("Size", true) { it } }
        )
        StudioSlider("Letter Spacing", layer.letterSpacing, -0.08f..0.6f, "${(layer.letterSpacing * 100).roundToInt()}",
            onValueChange = { v -> viewModel.updateTextLayer("Spacing", false) { it.copy(letterSpacing = v) } },
            onValueChangeFinished = { viewModel.updateTextLayer("Spacing", true) { it } }
        )
        StudioSlider("Line Height", layer.lineSpacing, 0.8f..2.2f, String.format("%.2f", layer.lineSpacing),
            onValueChange = { v -> viewModel.updateTextLayer("Line Height", false) { it.copy(lineSpacing = v) } },
            onValueChangeFinished = { viewModel.updateTextLayer("Line Height", true) { it } }
        )
        StudioSlider("Curve Arc", layer.textCurveAngle, -350f..350f, "${layer.textCurveAngle.roundToInt()}°",
            onValueChange = { v -> viewModel.updateTextLayer("Curve", false) { it.copy(textCurveAngle = v) } },
            onValueChangeFinished = { viewModel.updateTextLayer("Curve", true) { it } }
        )
        StudioSlider("Outline", layer.textOutlineWidth, 0f..18f, "${layer.textOutlineWidth.roundToInt()} px",
            onValueChange = { v -> viewModel.updateTextLayer("Outline", false) { it.copy(textOutlineWidth = v) } },
            onValueChangeFinished = { viewModel.updateTextLayer("Outline", true) { it } }
        )
        StudioSlider("Shadow", layer.shadowRadius, 0f..48f, "${layer.shadowRadius.roundToInt()} px",
            onValueChange = { v -> viewModel.updateTextLayer("Shadow", false) { it.copy(shadowRadius = v) } },
            onValueChangeFinished = { viewModel.updateTextLayer("Shadow", true) { it } }
        )
    }
}

@Composable
fun ShapesStickersPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onImportPngLayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf("Shapes") }
    val sel = state.selectedLayer
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = mode == "Shapes", onClick = { mode = "Shapes" }, label = { Text("Shapes") })
            FilterChip(selected = mode == "Stickers", onClick = { mode = "Stickers" }, label = { Text("Stickers") })
            FilledTonalButton(onClick = onImportPngLayer) {
                Icon(Icons.Rounded.Image, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add PNG")
            }
        }

        if (mode == "Shapes") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ShapeKind.entries) { kind ->
                    FilterChip(
                        selected = sel?.type == LayerType.SHAPE && sel.shapeKind == kind,
                        onClick = { viewModel.addShapeLayer(kind) },
                        label = { Text(kind.label) }
                    )
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(StickerKind.entries) { st ->
                    FilterChip(
                        selected = sel?.type == LayerType.STICKER && sel.stickerKind == st,
                        onClick = { viewModel.addStickerLayer(st) },
                        label = { Text("${st.glyph} ${st.label}", fontSize = 13.sp) }
                    )
                }
            }
        }

        if (sel != null && (sel.type == LayerType.SHAPE || sel.type == LayerType.STICKER)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Fill Color", style = MaterialTheme.typography.labelLarge)
                if (sel.type == LayerType.SHAPE) {
                    Switch(checked = sel.fillEnabled, onCheckedChange = { en -> viewModel.updateShapeLayer("Fill") { it.copy(fillEnabled = en) } })
                }
            }
            ColorSwatchRow(selectedColor = sel.fillColor, onSelect = { c -> viewModel.updateShapeLayer("Fill Color") { it.copy(fillColor = c) } })
            if (sel.type == LayerType.SHAPE) {
                Text("Stroke Color", style = MaterialTheme.typography.labelMedium)
                ColorSwatchRow(selectedColor = sel.strokeColor, onSelect = { c -> viewModel.updateShapeLayer("Stroke Color") { it.copy(strokeColor = c) } })
                StudioSlider("Stroke Width", sel.strokeWidth, 0f..36f, "${sel.strokeWidth.roundToInt()} px",
                    onValueChange = { v -> viewModel.updateShapeLayer("Stroke", false) { it.copy(strokeWidth = v) } },
                    onValueChangeFinished = { viewModel.updateShapeLayer("Stroke", true) { it } }
                )
                StudioSlider("Corner Radius", sel.cornerRadius, 0f..140f, "${sel.cornerRadius.roundToInt()} px",
                    onValueChange = { v -> viewModel.updateShapeLayer("Corners", false) { it.copy(cornerRadius = v) } },
                    onValueChangeFinished = { viewModel.updateShapeLayer("Corners", true) { it } }
                )
            }
        }
    }
}
