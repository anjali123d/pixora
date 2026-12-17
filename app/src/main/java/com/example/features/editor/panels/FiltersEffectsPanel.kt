package com.example.features.editor.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.engine.EffectType
import com.example.core.engine.FilterCatalog
import com.example.core.ui.StudioSlider
import com.example.data.local.PresetEntity
import com.example.features.editor.EditorUiState
import com.example.features.editor.EditorViewModel
import kotlin.math.roundToInt

@Composable
fun FiltersPanel(
    state: EditorUiState,
    presets: List<PresetEntity>,
    viewModel: EditorViewModel,
    modifier: Modifier = Modifier
) {
    var category by remember { mutableStateOf("All") }
    val adj = state.activeAdjustments
    val filters = remember(category) {
        if (category == "All") FilterCatalog.all else FilterCatalog.all.filter { it.category == category || it.id == "none" }
    }

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (adj.filterId != "none") {
            StudioSlider(
                label = "Intensity — ${FilterCatalog.byId(adj.filterId).name}",
                value = adj.filterIntensity,
                valueRange = 0f..1f,
                valueText = "${(adj.filterIntensity * 100).roundToInt()}%",
                onValueChange = { v -> viewModel.updateAdjustments("Filter", false) { it.copy(filterIntensity = v) } },
                onValueChangeFinished = { viewModel.updateAdjustments("Filter", true) { it } }
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { FilterChip(selected = category == "Saved", onClick = { category = "Saved" }, label = { Text("Saved (${presets.size})") }) }
            items(FilterCatalog.categories) { cat ->
                FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
            }
        }

        if (category == "Saved") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(presets, key = { it.id }) { p ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .width(96.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.applyPreset(p) }
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(p.accentColor.toInt())))
                            Spacer(Modifier.height(6.dp))
                            Text(p.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filters, key = { it.id }) { f ->
                    val selected = adj.filterId == f.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(74.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.updateAdjustments("Filter: ${f.name}", true) {
                                    it.copy(filterId = f.id, filterIntensity = if (f.id == "none") 0f else if (it.filterId == f.id) it.filterIntensity else 0.85f)
                                }
                            }
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(Color(f.swatchA.toInt()), Color(f.swatchB.toInt()))))
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(0.2f), RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            f.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EffectsPanel(
    state: EditorUiState,
    viewModel: EditorViewModel,
    modifier: Modifier = Modifier
) {
    val stack = state.document.globalEffects
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Add Effect (${EffectType.entries.size})", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(EffectType.entries) { fx ->
                FilterChip(
                    selected = stack.any { it.type == fx && it.enabled },
                    onClick = { viewModel.addEffect(fx) },
                    label = { Text(fx.label) },
                    leadingIcon = { Icon(Icons.Rounded.Add, null, modifier = Modifier.size(14.dp)) }
                )
            }
        }

        if (stack.isEmpty()) {
            Text(
                "Tap any effect above to stack it non-destructively.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(stack, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(checked = item.enabled, onCheckedChange = { viewModel.toggleEffect(item.id) })
                                Spacer(Modifier.width(8.dp))
                                Text("${item.type.label} (${(item.intensity * 100).roundToInt()}%)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                IconButton(onClick = { viewModel.moveEffect(item.id, -1) }) { Icon(Icons.Rounded.ArrowUpward, "Move up", modifier = Modifier.size(16.dp)) }
                                IconButton(onClick = { viewModel.moveEffect(item.id, +1) }) { Icon(Icons.Rounded.ArrowDownward, "Move down", modifier = Modifier.size(16.dp)) }
                                IconButton(onClick = { viewModel.removeEffect(item.id) }) { Icon(Icons.Rounded.Delete, "Remove effect", modifier = Modifier.size(16.dp)) }
                            }
                            if (item.enabled) {
                                Slider(
                                    value = item.intensity,
                                    onValueChange = { viewModel.updateEffectIntensity(item.id, it, false) },
                                    onValueChangeFinished = { viewModel.updateEffectIntensity(item.id, item.intensity, true) },
                                    valueRange = 0f..1f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
