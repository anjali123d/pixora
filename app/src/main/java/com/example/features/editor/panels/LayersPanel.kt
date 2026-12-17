package com.example.features.editor.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.engine.BlendModeType
import com.example.core.engine.LayerType
import com.example.core.engine.PixoraLayer
import com.example.core.engine.StickerKind
import com.example.core.ui.StudioSlider
import com.example.features.editor.EditorUiState
import com.example.features.editor.EditorViewModel
import kotlin.math.roundToInt

@Composable
fun LayersPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onAddImageLayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var addMenuOpen by remember { mutableStateOf(false) }
    var renameLayer by remember { mutableStateOf<PixoraLayer?>(null) }
    val selected = state.selectedLayer
    val reversed = remember(state.document.layers) { state.document.layers.asReversed() }

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Layers (${state.document.layers.size})", style = MaterialTheme.typography.titleMedium)
            Row {
                if (state.copiedLayer != null) {
                    IconButton(onClick = { viewModel.pasteLayer() }) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste layer", modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(onClick = { viewModel.mergeVisibleLayers() }) {
                    Icon(Icons.Rounded.MergeType, contentDescription = "Merge visible", modifier = Modifier.size(20.dp))
                }
                Box {
                    IconButton(onClick = { addMenuOpen = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add layer")
                    }
                    DropdownMenu(expanded = addMenuOpen, onDismissRequest = { addMenuOpen = false }) {
                        DropdownMenuItem(text = { Text("Image Layer") }, leadingIcon = { Icon(Icons.Rounded.Image, null) }, onClick = { addMenuOpen = false; onAddImageLayer() })
                        DropdownMenuItem(text = { Text("Text Layer") }, leadingIcon = { Icon(Icons.Rounded.TextFields, null) }, onClick = { addMenuOpen = false; viewModel.addTextLayer() })
                        DropdownMenuItem(text = { Text("Shape Layer") }, leadingIcon = { Icon(Icons.Rounded.Category, null) }, onClick = { addMenuOpen = false; viewModel.addShapeLayer() })
                        DropdownMenuItem(text = { Text("Drawing Layer") }, leadingIcon = { Icon(Icons.Rounded.Brush, null) }, onClick = { addMenuOpen = false; viewModel.addDrawingLayer() })
                        DropdownMenuItem(text = { Text("Sticker Layer") }, leadingIcon = { Icon(Icons.Rounded.EmojiEmotions, null) }, onClick = { addMenuOpen = false; viewModel.addStickerLayer(StickerKind.SPARK) })
                        DropdownMenuItem(text = { Text("Adjustment Layer") }, leadingIcon = { Icon(Icons.Rounded.Tune, null) }, onClick = { addMenuOpen = false; viewModel.addAdjustmentLayer() })
                        DropdownMenuItem(text = { Text("Effect Layer") }, leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null) }, onClick = { addMenuOpen = false; viewModel.addEffectLayer() })
                        DropdownMenuItem(text = { Text("Group / Ungroup") }, leadingIcon = { Icon(Icons.Rounded.Folder, null) }, onClick = { addMenuOpen = false; viewModel.groupSelectedLayer() })
                    }
                }
            }
        }

        // Selected layer quick controls
        if (selected != null) {
            StudioSlider(
                label = "Opacity",
                value = selected.opacity,
                valueRange = 0f..1f,
                valueText = "${(selected.opacity * 100).roundToInt()}%",
                onValueChange = { viewModel.setLayerOpacity(selected.id, it, finish = false) },
                onValueChangeFinished = { viewModel.setLayerOpacity(selected.id, selected.opacity, finish = true) }
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BlendModeType.entries) { mode ->
                    FilterChip(
                        selected = selected.blendMode == mode,
                        onClick = { viewModel.setLayerBlendMode(selected.id, mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = selected.clippingMask, onClick = { viewModel.toggleClippingMask(selected.id) }, label = { Text("Clip Mask") })
                }
                item {
                    FilterChip(selected = selected.alphaLock, onClick = { viewModel.toggleAlphaLock(selected.id) }, label = { Text("Alpha Lock") })
                }
                item {
                    FilterChip(
                        selected = selected.maskEnabled,
                        onClick = { viewModel.toggleLayerMask(selected.id) },
                        label = { Text("Mask") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.maskPaintMode,
                        onClick = {
                            if (!selected.maskEnabled) viewModel.toggleLayerMask(selected.id)
                            viewModel.setMaskPaintMode(!state.maskPaintMode)
                        },
                        label = { Text(if (state.maskPaintMode) "Done Masking" else "Paint Mask") }
                    )
                }
                if (selected.maskEnabled) {
                    item { FilterChip(selected = selected.maskInverted, onClick = { viewModel.invertLayerMask(selected.id) }, label = { Text("Invert Mask") }) }
                    item { FilterChip(selected = false, onClick = { viewModel.clearLayerMask(selected.id) }, label = { Text("Clear Mask") }) }
                }
                item {
                    FilterChip(
                        selected = selected.shadowRadius > 1f,
                        onClick = { viewModel.setLayerShadow(selected.id, if (selected.shadowRadius > 1f) 0f else 24f, true) },
                        label = { Text("Shadow") }
                    )
                }
                item {
                    FilterChip(
                        selected = selected.blurRadius > 0.5f,
                        onClick = { viewModel.setLayerBlur(selected.id, if (selected.blurRadius > 0.5f) 0f else 8f, true) },
                        label = { Text("Blur") }
                    )
                }
            }
        }

        // Layer stack
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(reversed, key = { it.id }) { layer ->
                val isSel = layer.id == state.selectedLayerId
                var menuOpen by remember { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (layer.groupId != null) 16.dp else 0.dp)
                        .border(1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.selectLayer(layer.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(iconForLayer(layer.type), contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = (if (layer.clippingMask) "↳ " else "") + layer.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${layer.type.label} • ${layer.blendMode.label} • ${(layer.opacity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = { viewModel.toggleLayerVisibility(layer.id) }) {
                            Icon(
                                if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = if (layer.visible) "Hide layer" else "Show layer",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { viewModel.toggleLayerLock(layer.id) }) {
                            Icon(
                                if (layer.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (layer.locked) "Unlock layer" else "Lock layer",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Layer options", modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("Move Up") }, leadingIcon = { Icon(Icons.Rounded.ArrowUpward, null) }, onClick = { menuOpen = false; viewModel.moveLayer(layer.id, +1) })
                                DropdownMenuItem(text = { Text("Move Down") }, leadingIcon = { Icon(Icons.Rounded.ArrowDownward, null) }, onClick = { menuOpen = false; viewModel.moveLayer(layer.id, -1) })
                                DropdownMenuItem(text = { Text("Duplicate") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menuOpen = false; viewModel.duplicateLayer(layer.id) })
                                DropdownMenuItem(text = { Text("Copy") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menuOpen = false; viewModel.copyLayer(layer.id) })
                                DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menuOpen = false; renameLayer = layer })
                                DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }, onClick = { menuOpen = false; viewModel.deleteLayer(layer.id) })
                            }
                        }
                    }
                }
            }
        }
    }

    renameLayer?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameLayer = null },
            title = { Text("Rename Layer") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = { Button(onClick = { viewModel.renameLayer(target.id, text); renameLayer = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renameLayer = null }) { Text("Cancel") } }
        )
    }
}

private fun iconForLayer(type: LayerType): ImageVector = when (type) {
    LayerType.IMAGE -> Icons.Rounded.Image
    LayerType.TEXT -> Icons.Rounded.TextFields
    LayerType.SHAPE -> Icons.Rounded.Category
    LayerType.DRAWING -> Icons.Rounded.Brush
    LayerType.STICKER -> Icons.Rounded.EmojiEmotions
    LayerType.ADJUSTMENT -> Icons.Rounded.Tune
    LayerType.EFFECT -> Icons.Rounded.AutoFixHigh
    LayerType.GROUP -> Icons.Rounded.Layers
}
