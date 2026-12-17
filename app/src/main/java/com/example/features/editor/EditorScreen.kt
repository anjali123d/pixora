package com.example.features.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.engine.BlendModeType
import com.example.core.ui.ColorSwatchRow
import com.example.data.local.AssetEntity
import com.example.data.local.PresetEntity
import com.example.data.local.StudioSettings
import com.example.features.editor.panels.AdjustmentsPanel
import com.example.features.editor.panels.AnimationPanel
import com.example.features.editor.panels.DrawingPanel
import com.example.features.editor.panels.EffectsPanel
import com.example.features.editor.panels.ExportSheet
import com.example.features.editor.panels.FiltersPanel
import com.example.features.editor.panels.HistorySheet
import com.example.features.editor.panels.LayersPanel
import com.example.features.editor.panels.ManipulationPanel
import com.example.features.editor.panels.SelectionMaskPanel
import com.example.features.editor.panels.ShapesStickersPanel
import com.example.features.editor.panels.TypographyPanel
import com.example.ui.theme.EditorBackdrop
import com.example.ui.theme.PixoraTheme

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    settings: StudioSettings,
    presets: List<PresetEntity>,
    assets: List<AssetEntity>,
    onBack: () -> Unit,
    onOpenAiStudioWithProject: (projectId: String) -> Unit
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val customFonts = remember(assets) { assets.filter { it.kind == "font" } }
    val backdrop = remember(settings.editorBackdropKey) {
        EditorBackdrop.entries.firstOrNull { it.key == settings.editorBackdropKey } ?: EditorBackdrop.CHARCOAL
    }

    var menuOpen by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showBgDialog by remember { mutableStateOf(false) }
    var showSaveTemplate by remember { mutableStateOf(false) }
    var pickAsDoubleExposure by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            if (pickAsDoubleExposure) {
                viewModel.addImageLayerFromUri(uri, BlendModeType.SCREEN, 0.72f)
            } else {
                viewModel.addImageLayerFromUri(uri)
            }
        }
        pickAsDoubleExposure = false
    }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importCustomFontAndApply(uri)
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    BackHandler {
        when {
            state.fullScreen -> viewModel.toggleFullScreen()
            state.activeTool != EditorTool.NONE -> viewModel.selectTool(EditorTool.NONE)
            else -> viewModel.saveNow(onBack)
        }
    }

    val dockTools = listOf(
        EditorTool.LAYERS to Icons.Rounded.Layers,
        EditorTool.ADJUST to Icons.Rounded.Tune,
        EditorTool.FILTER to Icons.Rounded.FilterVintage,
        EditorTool.FX to Icons.Rounded.AutoFixHigh,
        EditorTool.TEXT to Icons.Rounded.TextFields,
        EditorTool.DRAW to Icons.Rounded.Brush,
        EditorTool.SHAPE to Icons.Rounded.Category,
        EditorTool.SELECT to Icons.Rounded.SelectAll,
        EditorTool.TRANSFORM to Icons.Rounded.CropRotate,
        EditorTool.ANIMATE to Icons.Rounded.MovieFilter,
        EditorTool.AI to Icons.Rounded.AutoAwesome
    )

    PixoraTheme(accentKey = settings.accentKey, fontKey = settings.fontKey, forceDark = true) {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            containerColor = backdrop.color,
            snackbarHost = { SnackbarHost(snackbar) }
        ) { inner ->
            BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(inner)) {
                val isWide = maxWidth >= 760.dp

                Column(modifier = Modifier.fillMaxSize()) {
                    // Top Editor Toolbar
                    AnimatedVisibility(visible = !state.fullScreen) {
                        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { viewModel.saveNow(onBack) }, modifier = Modifier.testTag("editor_back")) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                                Text(
                                    text = state.document.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).clickable { showRename = true }
                                )
                                IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo, modifier = Modifier.testTag("editor_undo")) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                                }
                                IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo, modifier = Modifier.testTag("editor_redo")) {
                                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                                }
                                IconButton(onClick = { viewModel.toggleCompare() }, modifier = Modifier.testTag("editor_compare")) {
                                    Icon(
                                        Icons.Rounded.Compare,
                                        contentDescription = "Compare before and after",
                                        tint = if (state.compareMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "More workspace options")
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        DropdownMenuItem(text = { Text("History Timeline") }, leadingIcon = { Icon(Icons.Rounded.History, null) }, onClick = { menuOpen = false; viewModel.setShowHistory(true) })
                                        DropdownMenuItem(text = { Text("Fit Canvas to Screen") }, leadingIcon = { Icon(Icons.Rounded.FitScreen, null) }, onClick = { menuOpen = false; viewModel.fitToScreen() })
                                        DropdownMenuItem(text = { Text(if (state.showGrid) "Hide Grid" else "Show Grid") }, leadingIcon = { Icon(Icons.Rounded.GridOn, null) }, onClick = { menuOpen = false; viewModel.toggleGrid() })
                                        DropdownMenuItem(text = { Text(if (state.showRulers) "Hide Rulers" else "Show Rulers") }, leadingIcon = { Icon(Icons.Rounded.Straighten, null) }, onClick = { menuOpen = false; viewModel.toggleRulers() })
                                        DropdownMenuItem(text = { Text(if (state.snapToGuides) "Disable Snap Guides" else "Enable Snap Guides") }, onClick = { menuOpen = false; viewModel.toggleSnap() })
                                        DropdownMenuItem(text = { Text("Full-Screen View") }, leadingIcon = { Icon(Icons.Rounded.Fullscreen, null) }, onClick = { menuOpen = false; viewModel.toggleFullScreen() })
                                        DropdownMenuItem(text = { Text("Canvas Background") }, onClick = { menuOpen = false; showBgDialog = true })
                                        DropdownMenuItem(text = { Text("Rename Project") }, onClick = { menuOpen = false; showRename = true })
                                        DropdownMenuItem(text = { Text("Save as Template") }, onClick = { menuOpen = false; showSaveTemplate = true })
                                    }
                                }
                                IconButton(onClick = { viewModel.setShowExport(true) }, modifier = Modifier.testTag("editor_export")) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = "Export image", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    // Main Canvas + Adaptive Side Inspector on Tablets
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            EditorCanvasView(state = state, backdropColor = backdrop.color, viewModel = viewModel)
                            if (state.fullScreen) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)
                                ) {
                                    IconButton(onClick = { viewModel.toggleFullScreen() }) {
                                        Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit full screen")
                                    }
                                }
                            }
                        }

                        if (isWide && !state.fullScreen && state.activeTool != EditorTool.NONE) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.width(340.dp).fillMaxHeight()
                            ) {
                                ActiveToolPanel(
                                    state = state,
                                    presets = presets,
                                    customFonts = customFonts,
                                    viewModel = viewModel,
                                    onAddImage = {
                                        pickAsDoubleExposure = false
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    onDoubleExposure = {
                                        pickAsDoubleExposure = true
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    onImportFont = { fontPicker.launch(arrayOf("font/*", "application/octet-stream")) },
                                    onLaunchAi = { viewModel.saveNow { onOpenAiStudioWithProject(state.document.id) } }
                                )
                            }
                        }
                    }

                    // Bottom Contextual Panel (Compact screens)
                    if (!isWide && !state.fullScreen && state.activeTool != EditorTool.NONE) {
                        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ActiveToolPanel(
                                    state = state,
                                    presets = presets,
                                    customFonts = customFonts,
                                    viewModel = viewModel,
                                    onAddImage = {
                                        pickAsDoubleExposure = false
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    onDoubleExposure = {
                                        pickAsDoubleExposure = true
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    onImportFont = { fontPicker.launch(arrayOf("font/*", "application/octet-stream")) },
                                    onLaunchAi = { viewModel.saveNow { onOpenAiStudioWithProject(state.document.id) } }
                                )
                            }
                        }
                    }

                    // Bottom Tool Dock
                    AnimatedVisibility(visible = !state.fullScreen) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, tonalElevation = 6.dp) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = if (settings.compactToolbar) 2.dp else 6.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(if (settings.compactToolbar) 2.dp else 6.dp)
                            ) {
                                items(dockTools) { (tool, icon) ->
                                    val active = state.activeTool == tool
                                    val tint = when {
                                        tool == EditorTool.AI -> MaterialTheme.colorScheme.secondary
                                        active -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLowest)
                                            .clickable {
                                                if (tool == EditorTool.AI) {
                                                    viewModel.saveNow { onOpenAiStudioWithProject(state.document.id) }
                                                } else {
                                                    viewModel.selectTool(tool)
                                                }
                                            }
                                            .padding(horizontal = if (settings.compactToolbar) 10.dp else 12.dp, vertical = 8.dp)
                                            .testTag("dock_${tool.key}")
                                    ) {
                                        if (tool == EditorTool.LAYERS) {
                                            BadgedBox(badge = { Badge { Text("${state.document.layers.size}") } }) {
                                                Icon(icon, contentDescription = tool.label, tint = tint, modifier = Modifier.size(21.dp))
                                            }
                                        } else {
                                            Icon(icon, contentDescription = tool.label, tint = tint, modifier = Modifier.size(21.dp))
                                        }
                                        Text(tool.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.showHistorySheet) {
            HistorySheet(
                entries = state.history,
                currentIndex = state.historyIndex,
                onJumpTo = { viewModel.jumpToHistory(it) },
                onRevert = { viewModel.revertToOriginal() },
                onDismiss = { viewModel.setShowHistory(false) }
            )
        }

        if (state.showExportSheet) {
            ExportSheet(
                state = state,
                defaultQuality = settings.defaultExportQuality,
                viewModel = viewModel,
                onDismiss = { viewModel.setShowExport(false) }
            )
        }

        if (showRename) {
            var txt by remember(state.document.name) { mutableStateOf(state.document.name) }
            AlertDialog(
                onDismissRequest = { showRename = false },
                title = { Text("Rename Project") },
                text = { OutlinedTextField(value = txt, onValueChange = { txt = it }, singleLine = true) },
                confirmButton = { Button(onClick = { viewModel.renameDocument(txt); showRename = false }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel") } }
            )
        }

        if (showBgDialog) {
            AlertDialog(
                onDismissRequest = { showBgDialog = false },
                title = { Text("Canvas Background") },
                text = {
                    ColorSwatchRow(
                        selectedColor = state.document.backgroundColor ?: 0L,
                        allowTransparent = true,
                        onSelect = { c -> viewModel.setCanvasBackground(if (c == 0L) null else c); showBgDialog = false }
                    )
                },
                confirmButton = { TextButton(onClick = { showBgDialog = false }) { Text("Close") } }
            )
        }

        if (showSaveTemplate) {
            var txt by remember { mutableStateOf("${state.document.name} Template") }
            AlertDialog(
                onDismissRequest = { showSaveTemplate = false },
                title = { Text("Save as Custom Template") },
                text = { OutlinedTextField(value = txt, onValueChange = { txt = it }, label = { Text("Template name") }, singleLine = true) },
                confirmButton = { Button(onClick = { viewModel.saveCurrentAsTemplate(txt); showSaveTemplate = false }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { showSaveTemplate = false }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
private fun ActiveToolPanel(
    state: EditorUiState,
    presets: List<PresetEntity>,
    customFonts: List<AssetEntity>,
    viewModel: EditorViewModel,
    onAddImage: () -> Unit,
    onDoubleExposure: () -> Unit,
    onImportFont: () -> Unit,
    onLaunchAi: () -> Unit
) {
    when (state.activeTool) {
        EditorTool.LAYERS -> LayersPanel(state, viewModel, onAddImageLayer = onAddImage)
        EditorTool.ADJUST -> AdjustmentsPanel(state, viewModel)
        EditorTool.FILTER -> FiltersPanel(state, presets, viewModel)
        EditorTool.FX -> EffectsPanel(state, viewModel)
        EditorTool.DRAW -> DrawingPanel(state, viewModel)
        EditorTool.TEXT -> TypographyPanel(state, customFonts, viewModel, onImportFont = onImportFont)
        EditorTool.SHAPE -> ShapesStickersPanel(state, viewModel, onImportPngLayer = onAddImage)
        EditorTool.SELECT -> SelectionMaskPanel(state, viewModel, onLaunchAiCutout = onLaunchAi)
        EditorTool.TRANSFORM -> ManipulationPanel(state, viewModel, onPickDoubleExposure = onDoubleExposure)
        EditorTool.ANIMATE -> AnimationPanel(state, viewModel, onExportGif = { viewModel.setShowExport(true) })
        else -> {}
    }
}
