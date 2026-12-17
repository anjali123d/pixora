package com.example.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.formatBytes
import com.example.data.local.StudioSettings
import com.example.ui.theme.EditorBackdrop
import com.example.ui.theme.StudioAccent
import com.example.ui.theme.UiFontPreference
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    onSetThemeMode: (String) -> Unit,
    onSetAccent: (String) -> Unit,
    onSetBackdrop: (String) -> Unit,
    onSetFont: (String) -> Unit,
    onSetCompactToolbar: (Boolean) -> Unit,
    onSetAutoSave: (Boolean) -> Unit,
    onSetDefaultQuality: (Int) -> Unit,
    onSetDefaultCanvasSize: (Int, Int) -> Unit,
    onLoadStorage: suspend () -> Pair<Long, Long>,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    var projectBytes by remember { mutableLongStateOf(0L) }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val (p, c) = onLoadStorage()
        projectBytes = p; cacheBytes = c
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Text("Customize your studio workspace, colors, and defaults", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Appearance
        item {
            SettingsCard(title = "Appearance") {
                Text("App Theme", style = MaterialTheme.typography.titleSmall)
                val modes = listOf("light" to "Light", "system" to "System", "dark" to "Dark")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { idx, (key, label) ->
                        SegmentedButton(
                            selected = settings.themeMode == key,
                            onClick = { onSetThemeMode(key) },
                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size)
                        ) { Text(label) }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Accent Color", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(StudioAccent.entries) { accent ->
                        val selected = settings.accentKey == accent.key
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(accent.primaryLight)
                                    .border(if (selected) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { onSetAccent(accent.key) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) Icon(Icons.Rounded.Check, contentDescription = "${accent.label} selected", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Text(accent.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Editor Canvas Backdrop", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EditorBackdrop.entries) { bd ->
                        val selected = settings.editorBackdropKey == bd.key
                        FilterChip(
                            selected = selected,
                            onClick = { onSetBackdrop(bd.key) },
                            label = { Text(bd.label) },
                            leadingIcon = {
                                Box(Modifier.size(14.dp).clip(CircleShape).background(bd.color).border(1.dp, Color.White.copy(0.4f), CircleShape))
                            }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Interface Typography", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(UiFontPreference.entries) { fp ->
                        FilterChip(selected = settings.fontKey == fp.key, onClick = { onSetFont(fp.key) }, label = { Text(fp.label) })
                    }
                }
            }
        }

        // Workspace & Defaults
        item {
            SettingsCard(title = "Workspace & Export") {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Compact Editor Dock", style = MaterialTheme.typography.titleSmall)
                        Text("Tighter icon spacing for more canvas room", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.compactToolbar, onCheckedChange = onSetCompactToolbar)
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Save Projects", style = MaterialTheme.typography.titleSmall)
                        Text("Automatically persist edits locally as you work", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.autoSave, onCheckedChange = onSetAutoSave)
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Default Export Quality", style = MaterialTheme.typography.titleSmall)
                        Text("${settings.defaultExportQuality}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.defaultExportQuality.toFloat(),
                        onValueChange = { onSetDefaultQuality(it.roundToInt()) },
                        valueRange = 60f..100f
                    )
                }

                Text("Default Canvas Size", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(
                        Triple("1080×1080", 1080, 1080),
                        Triple("1080×1350", 1080, 1350),
                        Triple("1080×1920", 1080, 1920),
                        Triple("1920×1080", 1920, 1080),
                        Triple("2048×2048", 2048, 2048)
                    )) { (lbl, w, h) ->
                        FilterChip(
                            selected = settings.defaultCanvasWidth == w && settings.defaultCanvasHeight == h,
                            onClick = { onSetDefaultCanvasSize(w, h) },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }

        // Storage
        item {
            SettingsCard(title = "Local Storage") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Projects, Media & Fonts", style = MaterialTheme.typography.bodyMedium)
                    Text(formatBytes(projectBytes), style = MaterialTheme.typography.labelLarge)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Temporary Export Cache", style = MaterialTheme.typography.bodyMedium)
                    Text(formatBytes(cacheBytes), style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = {
                        onClearCache()
                        cacheBytes = 0L
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear Export & Memory Cache")
                }
            }
        }

        // Privacy & About
        item {
            SettingsCard(title = "Privacy & About") {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.settings_privacy_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Pixora Studio", style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.settings_about_version), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.footer_developed_by), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
