package com.example.features.editor

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.engine.AdjustmentValues
import com.example.core.engine.BlendModeType
import com.example.core.engine.BrushStyle
import com.example.core.engine.BrushTool
import com.example.core.engine.ColorPaletteExtractor
import com.example.core.engine.DocumentJsonCodec
import com.example.core.engine.DrawStroke
import com.example.core.engine.EffectItem
import com.example.core.engine.EffectType
import com.example.core.engine.ExportFormat
import com.example.core.engine.ExportManager
import com.example.core.engine.HistoryEntry
import com.example.core.engine.HistoryManager
import com.example.core.engine.LayerKeyframe
import com.example.core.engine.LayerTransform
import com.example.core.engine.LayerType
import com.example.core.engine.PixelProcessor
import com.example.core.engine.PixoraDocument
import com.example.core.engine.PixoraLayer
import com.example.core.engine.SelectionState
import com.example.core.engine.SelectionTool
import com.example.core.engine.ShapeKind
import com.example.core.engine.StickerKind
import com.example.core.engine.StrokePoint
import com.example.core.engine.WarpPoint
import com.example.core.engine.newId
import com.example.data.local.PresetEntity
import com.example.data.repository.PixoraRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

enum class EditorTool(val key: String, val label: String) {
    NONE("none", "Select"),
    LAYERS("layers", "Layers"),
    ADJUST("adjust", "Adjust"),
    FILTER("filter", "Filters"),
    FX("fx", "Effects"),
    DRAW("draw", "Draw"),
    TEXT("text", "Text"),
    SHAPE("shape", "Shapes"),
    SELECT("select", "Select"),
    TRANSFORM("transform", "Warp"),
    ANIMATE("animate", "Motion"),
    AI("ai", "AI Studio")
}

data class EditorUiState(
    val document: PixoraDocument = PixoraDocument(),
    val isLoading: Boolean = true,
    val renderedBitmap: Bitmap? = null,
    val originalBitmap: Bitmap? = null,
    val isRendering: Boolean = false,
    val selectedLayerId: String? = null,
    val activeTool: EditorTool = EditorTool.NONE,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val history: List<HistoryEntry> = emptyList(),
    val historyIndex: Int = 0,
    val compareMode: Boolean = false,
    val fullScreen: Boolean = false,
    val showGrid: Boolean = false,
    val showRulers: Boolean = false,
    val snapToGuides: Boolean = true,
    val snapGuideX: Boolean = false,
    val snapGuideY: Boolean = false,
    // Viewport
    val canvasZoom: Float = 1f,
    val canvasPanX: Float = 0f,
    val canvasPanY: Float = 0f,
    val canvasRotation: Float = 0f,
    // Drawing
    val brushTool: BrushTool = BrushTool.BRUSH,
    val brushStyle: BrushStyle = BrushStyle.BASIC,
    val brushColor: Long = 0xFFFFFFFF,
    val brushSize: Float = 20f,
    val brushOpacity: Float = 1f,
    val brushHardness: Float = 0.85f,
    val maskPaintMode: Boolean = false,
    val maskEraseReveal: Boolean = false,
    val inProgressStroke: DrawStroke? = null,
    // Selection
    val selection: SelectionState = SelectionState(),
    // Warp / Liquify
    val liquifyActive: Boolean = false,
    val liquifyMode: String = "push",
    val liquifyRadius: Float = 0.16f,
    val liquifyStrength: Float = 0.55f,
    // Adjust scope: true = global document, false = selected layer
    val adjustGlobal: Boolean = true,
    val extractedPalette: List<Long> = emptyList(),
    // Clipboard
    val copiedLayer: PixoraLayer? = null,
    // Animation
    val playbackTimeMs: Int = 0,
    val isPlaying: Boolean = false,
    // Sheets & messages
    val showHistorySheet: Boolean = false,
    val showExportSheet: Boolean = false,
    val statusMessage: String? = null,
    val lastExportedFile: File? = null
) {
    val selectedLayer: PixoraLayer? get() = document.layers.firstOrNull { it.id == selectedLayerId }
    val activeAdjustments: AdjustmentValues
        get() = if (adjustGlobal || selectedLayer == null) document.globalAdjustments else selectedLayer!!.adjustments
}

class EditorViewModel(
    private val projectId: String,
    private val initialToolKey: String?,
    private val repository: PixoraRepository,
    val exportManager: ExportManager
) : ViewModel() {

    private val history = HistoryManager(50)
    private val _ui = MutableStateFlow(EditorUiState())
    val ui: StateFlow<EditorUiState> = _ui.asStateFlow()

    private var renderJob: Job? = null
    private var autoSaveJob: Job? = null
    private var playJob: Job? = null

    init {
        loadProject()
    }

    private fun loadProject() {
        viewModelScope.launch {
            val settings = repository.settings.settingsFlow.first()
            val doc = repository.getDocument(projectId) ?: PixoraDocument(id = projectId, name = "Untitled Studio")
            history.reset(doc, "Opened Project")
            val startTool = EditorTool.entries.firstOrNull { it.key == initialToolKey } ?: EditorTool.NONE
            _ui.update {
                it.copy(
                    document = doc,
                    isLoading = false,
                    selectedLayerId = doc.layers.lastOrNull()?.id,
                    activeTool = if (startTool == EditorTool.AI) EditorTool.NONE else startTool,
                    showGrid = settings.showGrid,
                    showRulers = settings.showRulers,
                    snapToGuides = settings.snapToGuides,
                    history = history.entries,
                    historyIndex = history.currentIndex,
                    canUndo = false,
                    canRedo = false
                )
            }
            scheduleRender(immediate = true, fast = false)
        }
    }

    fun clearMessage() = _ui.update { it.copy(statusMessage = null) }
    fun postMessage(msg: String) = _ui.update { it.copy(statusMessage = msg) }

    fun selectTool(tool: EditorTool) {
        _ui.update {
            val next = if (it.activeTool == tool && tool != EditorTool.NONE) EditorTool.NONE else tool
            it.copy(
                activeTool = next,
                maskPaintMode = if (next != EditorTool.SELECT && next != EditorTool.LAYERS) false else it.maskPaintMode,
                liquifyActive = if (next != EditorTool.TRANSFORM) false else it.liquifyActive
            )
        }
    }

    fun selectLayer(id: String?) {
        _ui.update { state ->
            val layer = state.document.layers.firstOrNull { it.id == id }
            state.copy(
                selectedLayerId = id,
                adjustGlobal = if (layer?.type == LayerType.ADJUSTMENT) false else state.adjustGlobal
            )
        }
    }

    fun toggleCompare() {
        val next = !_ui.value.compareMode
        _ui.update { it.copy(compareMode = next) }
        if (next && _ui.value.originalBitmap == null) {
            viewModelScope.launch(Dispatchers.Default) {
                val orig = repository.renderer.render(_ui.value.document, maxDim = 900, originalOnly = true)
                _ui.update { it.copy(originalBitmap = orig) }
            }
        }
    }

    fun toggleFullScreen() = _ui.update { it.copy(fullScreen = !it.fullScreen) }
    fun toggleGrid() = _ui.update { it.copy(showGrid = !it.showGrid) }
    fun toggleRulers() = _ui.update { it.copy(showRulers = !it.showRulers) }
    fun toggleSnap() = _ui.update { it.copy(snapToGuides = !it.snapToGuides) }
    fun setShowHistory(show: Boolean) = _ui.update { it.copy(showHistorySheet = show) }
    fun setShowExport(show: Boolean) = _ui.update { it.copy(showExportSheet = show) }

    fun updateViewport(zoom: Float, panX: Float, panY: Float, rotation: Float) {
        _ui.update {
            it.copy(
                canvasZoom = zoom.coerceIn(0.4f, 6f),
                canvasPanX = panX,
                canvasPanY = panY,
                canvasRotation = rotation
            )
        }
    }

    fun fitToScreen() = _ui.update { it.copy(canvasZoom = 1f, canvasPanX = 0f, canvasPanY = 0f, canvasRotation = 0f) }

    private fun commitDocument(
        newDoc: PixoraDocument,
        label: String,
        recordHistory: Boolean = true,
        fastRender: Boolean = false,
        invalidateOriginal: Boolean = false,
        newSelectedLayerId: String? = _ui.value.selectedLayerId
    ) {
        if (recordHistory) history.push(newDoc, label)
        _ui.update {
            it.copy(
                document = newDoc,
                selectedLayerId = newSelectedLayerId?.takeIf { sid -> newDoc.layers.any { l -> l.id == sid } } ?: newDoc.layers.lastOrNull()?.id,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                history = history.entries,
                historyIndex = history.currentIndex,
                originalBitmap = if (invalidateOriginal) null else it.originalBitmap
            )
        }
        scheduleRender(fast = fastRender)
        scheduleAutoSave()
    }

    private fun updateSelectedLayer(
        label: String,
        recordHistory: Boolean = true,
        fastRender: Boolean = false,
        transform: (PixoraLayer) -> PixoraLayer
    ) {
        val doc = _ui.value.document
        val sid = _ui.value.selectedLayerId ?: return
        val existing = doc.layers.firstOrNull { it.id == sid } ?: return
        if (existing.locked) {
            postMessage("Layer \"${existing.name}\" is locked")
            return
        }
        val updated = doc.layers.map { if (it.id == sid) transform(it) else it }
        commitDocument(doc.copy(layers = updated), label, recordHistory, fastRender)
    }

    fun undo() {
        history.undo()?.let { doc ->
            commitDocument(doc, "", recordHistory = false, invalidateOriginal = true)
            postMessage("Undid")
        }
    }

    fun redo() {
        history.redo()?.let { doc ->
            commitDocument(doc, "", recordHistory = false, invalidateOriginal = true)
            postMessage("Redid")
        }
    }

    fun jumpToHistory(index: Int) {
        history.jumpTo(index)?.let { doc ->
            commitDocument(doc, "", recordHistory = false, invalidateOriginal = true)
            setShowHistory(false)
        }
    }

    fun revertToOriginal() {
        history.revertToOriginal()?.let { doc ->
            commitDocument(doc, "", recordHistory = false, invalidateOriginal = true)
            setShowHistory(false)
            postMessage("Reverted to initial state")
        }
    }

    // ---- Document metadata ----
    fun renameDocument(newName: String) {
        val clean = newName.trim().ifBlank { return }
        commitDocument(_ui.value.document.copy(name = clean), "Rename Project")
    }

    fun setCanvasBackground(color: Long?) {
        commitDocument(_ui.value.document.copy(backgroundColor = color), "Canvas Background", invalidateOriginal = true)
    }

    fun cropToAspect(aspectW: Float, aspectH: Float) {
        val doc = _ui.value.document
        val base = maxOf(doc.width, doc.height).coerceIn(720, 2048)
        val nw: Int; val nh: Int
        if (aspectW >= aspectH) {
            nw = base; nh = (base * aspectH / aspectW).toInt().coerceAtLeast(256)
        } else {
            nh = base; nw = (base * aspectW / aspectH).toInt().coerceAtLeast(256)
        }
        commitDocument(doc.copy(width = nw, height = nh), "Crop Canvas ${aspectW.toInt()}:${aspectH.toInt()}", invalidateOriginal = true)
        postMessage("Canvas cropped to ${nw}×${nh}")
    }

    // ---- Layer Management ----
    fun addTextLayer(initial: String = "PIXORA") {
        val doc = _ui.value.document
        val count = doc.layers.count { it.type == LayerType.TEXT } + 1
        val layer = PixoraLayer(name = "Text $count", type = LayerType.TEXT, text = initial, fontSizeSp = 88f, textColor = 0xFFFFFFFF)
        commitDocument(doc.copy(layers = doc.layers + layer), "Add Text Layer", newSelectedLayerId = layer.id)
        _ui.update { it.copy(activeTool = EditorTool.TEXT) }
    }

    fun addShapeLayer(kind: ShapeKind = ShapeKind.ROUNDED_RECT) {
        val doc = _ui.value.document
        val layer = PixoraLayer(
            name = kind.label,
            type = LayerType.SHAPE,
            shapeKind = kind,
            fillColor = 0xFF2F6BFF,
            strokeColor = 0xFFFFFFFF,
            strokeWidth = if (kind == ShapeKind.FRAME || kind == ShapeKind.LINE) 8f else 0f,
            fillEnabled = kind != ShapeKind.FRAME && kind != ShapeKind.LINE,
            widthRatio = if (kind == ShapeKind.LINE) 0.7f else 0.42f,
            heightRatio = if (kind == ShapeKind.LINE) 0.04f else 0.42f
        )
        commitDocument(doc.copy(layers = doc.layers + layer), "Add ${kind.label}", newSelectedLayerId = layer.id)
    }

    fun addStickerLayer(kind: StickerKind) {
        val doc = _ui.value.document
        val layer = PixoraLayer(
            name = kind.label,
            type = LayerType.STICKER,
            stickerKind = kind,
            fillColor = kind.defaultColor,
            widthRatio = 0.24f,
            heightRatio = 0.24f
        )
        commitDocument(doc.copy(layers = doc.layers + layer), "Add ${kind.label} Sticker", newSelectedLayerId = layer.id)
    }

    fun addDrawingLayer(): PixoraLayer {
        val doc = _ui.value.document
        val count = doc.layers.count { it.type == LayerType.DRAWING } + 1
        val layer = PixoraLayer(name = "Drawing $count", type = LayerType.DRAWING)
        commitDocument(doc.copy(layers = doc.layers + layer), "Add Drawing Layer", newSelectedLayerId = layer.id)
        return layer
    }

    fun addAdjustmentLayer() {
        val doc = _ui.value.document
        val count = doc.layers.count { it.type == LayerType.ADJUSTMENT } + 1
        val layer = PixoraLayer(name = "Adjustments $count", type = LayerType.ADJUSTMENT)
        commitDocument(doc.copy(layers = doc.layers + layer), "Add Adjustment Layer", newSelectedLayerId = layer.id)
        _ui.update { it.copy(adjustGlobal = false, activeTool = EditorTool.ADJUST) }
    }

    fun addEffectLayer(type: EffectType = EffectType.GLOW) {
        val doc = _ui.value.document
        val layer = PixoraLayer(name = "${type.label} Layer", type = LayerType.EFFECT, effects = listOf(EffectItem(type = type, intensity = 0.45f)))
        commitDocument(doc.copy(layers = doc.layers + layer), "Add ${type.label} Layer", newSelectedLayerId = layer.id)
    }

    fun addImageLayerFromUri(uri: Uri, blendMode: BlendModeType = BlendModeType.NORMAL, opacity: Float = 1f) {
        viewModelScope.launch {
            val path = repository.storage.importImageUri(uri)
            if (path == null) {
                postMessage("Could not import image")
                return@launch
            }
            addImageLayerFromSource(path, if (blendMode != BlendModeType.NORMAL) "Double Exposure" else "Image Layer", blendMode, opacity)
        }
    }

    fun addImageLayerFromSource(source: String, name: String = "Image Layer", blendMode: BlendModeType = BlendModeType.NORMAL, opacity: Float = 1f) {
        val doc = _ui.value.document
        val layer = PixoraLayer(
            name = name,
            type = LayerType.IMAGE,
            imageSource = source,
            blendMode = blendMode,
            opacity = opacity,
            widthRatio = if (blendMode != BlendModeType.NORMAL) 1f else 0.85f,
            heightRatio = if (blendMode != BlendModeType.NORMAL) 1f else 0.85f
        )
        commitDocument(doc.copy(layers = doc.layers + layer), "Add $name", invalidateOriginal = true, newSelectedLayerId = layer.id)
        postMessage("Added \"$name\" layer")
    }

    fun deleteLayer(id: String) {
        val doc = _ui.value.document
        val next = doc.layers.filterNot { it.id == id }
        commitDocument(doc.copy(layers = next), "Delete Layer", invalidateOriginal = true)
    }

    fun duplicateLayer(id: String) {
        val doc = _ui.value.document
        val idx = doc.layers.indexOfFirst { it.id == id }
        if (idx < 0) return
        val orig = doc.layers[idx]
        val copy = orig.copy(
            id = newId("lyr"),
            name = "${orig.name} Copy",
            locked = false,
            transform = orig.transform.copy(x = (orig.transform.x + 0.03f).coerceAtMost(0.95f), y = (orig.transform.y + 0.03f).coerceAtMost(0.95f))
        )
        val list = doc.layers.toMutableList().apply { add(idx + 1, copy) }
        commitDocument(doc.copy(layers = list), "Duplicate Layer", newSelectedLayerId = copy.id)
    }

    fun copyLayer(id: String) {
        val l = _ui.value.document.layers.firstOrNull { it.id == id } ?: return
        _ui.update { it.copy(copiedLayer = l) }
        postMessage("Copied \"${l.name}\"")
    }

    fun pasteLayer() {
        val clip = _ui.value.copiedLayer ?: return
        val doc = _ui.value.document
        val copy = clip.copy(id = newId("lyr"), name = "${clip.name} Pasted", locked = false, transform = clip.transform.copy(x = (clip.transform.x + 0.04f).coerceAtMost(0.95f)))
        commitDocument(doc.copy(layers = doc.layers + copy), "Paste Layer", newSelectedLayerId = copy.id)
    }

    fun renameLayer(id: String, name: String) {
        val doc = _ui.value.document
        commitDocument(doc.copy(layers = doc.layers.map { if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it }), "Rename Layer")
    }

    fun toggleLayerVisibility(id: String) {
        val doc = _ui.value.document
        commitDocument(doc.copy(layers = doc.layers.map { if (it.id == id) it.copy(visible = !it.visible) else it }), "Toggle Visibility")
    }

    fun toggleLayerLock(id: String) {
        val doc = _ui.value.document
        commitDocument(doc.copy(layers = doc.layers.map { if (it.id == id) it.copy(locked = !it.locked) else it }), "Toggle Lock")
    }

    fun moveLayer(id: String, delta: Int) {
        val doc = _ui.value.document
        val idx = doc.layers.indexOfFirst { it.id == id }
        val target = (idx + delta).coerceIn(0, doc.layers.lastIndex)
        if (idx < 0 || idx == target) return
        val list = doc.layers.toMutableList()
        val item = list.removeAt(idx)
        list.add(target, item)
        commitDocument(doc.copy(layers = list), "Reorder Layer")
    }

    fun setLayerOpacity(id: String, opacity: Float, finish: Boolean = false) {
        val doc = _ui.value.document
        commitDocument(doc.copy(layers = doc.layers.map { if (it.id == id) it.copy(opacity = opacity.coerceIn(0f, 1f)) else it }), "Layer Opacity", recordHistory = finish, fastRender = !finish)
    }

    fun setLayerBlendMode(id: String, mode: BlendModeType) {
        val doc = _ui.value.document
        commitDocument(doc.copy(layers = doc.layers.map { if (it.id == id) it.copy(blendMode = mode) else it }), "Blend: ${mode.label}")
    }

    fun toggleClippingMask(id: String) = updateLayerById(id, "Clipping Mask") { it.copy(clippingMask = !it.clippingMask) }
    fun toggleAlphaLock(id: String) = updateLayerById(id, "Alpha Lock") { it.copy(alphaLock = !it.alphaLock) }
    fun toggleLayerMask(id: String) = updateLayerById(id, "Layer Mask") { it.copy(maskEnabled = !it.maskEnabled) }
    fun invertLayerMask(id: String) = updateLayerById(id, "Invert Mask") { it.copy(maskEnabled = true, maskInverted = !it.maskInverted) }
    fun clearLayerMask(id: String) = updateLayerById(id, "Clear Mask") { it.copy(maskStrokes = emptyList(), maskInverted = false, maskEnabled = false) }
    fun setLayerBlur(id: String, blur: Float, finish: Boolean) = updateLayerById(id, "Layer Blur", finish, !finish) { it.copy(blurRadius = blur.coerceIn(0f, 32f)) }
    fun setLayerShadow(id: String, radius: Float, finish: Boolean) = updateLayerById(id, "Layer Shadow", finish, !finish) { it.copy(shadowRadius = radius.coerceIn(0f, 60f)) }

    private fun updateLayerById(id: String, label: String, recordHistory: Boolean = true, fast: Boolean = false, fn: (PixoraLayer) -> PixoraLayer) {
        val doc = _ui.value.document
        commitDocument(doc.copy(layers = doc.layers.map { if (it.id == id) fn(it) else it }), label, recordHistory, fast)
    }

    fun groupSelectedLayer() {
        val doc = _ui.value.document
        val sid = _ui.value.selectedLayerId ?: return
        val idx = doc.layers.indexOfFirst { it.id == sid }
        if (idx < 0) return
        val group = PixoraLayer(name = "Group ${doc.layers.count { it.type == LayerType.GROUP } + 1}", type = LayerType.GROUP)
        val target = doc.layers[idx]
        val list = doc.layers.toMutableList()
        if (target.groupId != null) {
            list[idx] = target.copy(groupId = null)
            commitDocument(doc.copy(layers = list), "Ungroup Layer")
        } else {
            list[idx] = target.copy(groupId = group.id)
            list.add(idx, group)
            commitDocument(doc.copy(layers = list), "Group Layer", newSelectedLayerId = group.id)
        }
    }

    fun mergeVisibleLayers() {
        val doc = _ui.value.document
        if (doc.layers.count { it.visible } < 2) {
            postMessage("Need at least 2 visible layers to merge")
            return
        }
        viewModelScope.launch {
            val flattened = withContext(Dispatchers.Default) {
                repository.renderer.renderExact(doc.copy(globalAdjustments = AdjustmentValues(), globalEffects = emptyList()), doc.width.coerceAtMost(1600), doc.height.coerceAtMost(1600), transparentOverride = doc.backgroundColor == null)
            }
            val path = repository.storage.saveBitmapAsMedia(flattened, "merged")
            flattened.recycle()
            val hidden = doc.layers.filter { !it.visible }
            val merged = PixoraLayer(name = "Merged Layer", type = LayerType.IMAGE, imageSource = path, widthRatio = 1f, heightRatio = 1f)
            commitDocument(doc.copy(layers = hidden + merged), "Merge Visible", invalidateOriginal = true, newSelectedLayerId = merged.id)
            postMessage("Merged visible layers")
        }
    }

    // ---- Transform & Manipulation ----
    fun dragSelectedLayer(dxNorm: Float, dyNorm: Float, finished: Boolean = false) {
        val doc = _ui.value.document
        val sid = _ui.value.selectedLayerId ?: return
        val layer = doc.layers.firstOrNull { it.id == sid } ?: return
        if (layer.locked) return
        var nx = (layer.transform.x + dxNorm).coerceIn(-0.4f, 1.4f)
        var ny = (layer.transform.y + dyNorm).coerceIn(-0.4f, 1.4f)
        var snapX = false; var snapY = false
        if (_ui.value.snapToGuides) {
            if (abs(nx - 0.5f) < 0.018f) { nx = 0.5f; snapX = true }
            if (abs(ny - 0.5f) < 0.018f) { ny = 0.5f; snapY = true }
        }
        _ui.update { it.copy(snapGuideX = if (finished) false else snapX, snapGuideY = if (finished) false else snapY) }
        commitDocument(
            doc.copy(layers = doc.layers.map { if (it.id == sid) it.copy(transform = it.transform.copy(x = nx, y = ny)) else it }),
            "Move Layer",
            recordHistory = finished,
            fastRender = !finished
        )
    }

    fun updateTransform(label: String = "Transform", finish: Boolean = true, fn: (LayerTransform) -> LayerTransform) {
        updateSelectedLayer(label, recordHistory = finish, fastRender = !finish) { it.copy(transform = fn(it.transform)) }
    }

    fun toggleReflection() = updateSelectedLayer("Toggle Reflection") { it.copy(reflectionEnabled = !it.reflectionEnabled) }
    fun applyQuickDropShadow() = updateSelectedLayer("Add Drop Shadow") {
        val has = it.shadowRadius > 1f
        it.copy(shadowRadius = if (has) 0f else 28f, shadowOffsetY = 14f, shadowColor = 0xAA000000)
    }
    fun setLiquifyMode(active: Boolean, mode: String = _ui.value.liquifyMode) = _ui.update { it.copy(liquifyActive = active, liquifyMode = mode) }
    fun setLiquifyParams(radius: Float, strength: Float) = _ui.update { it.copy(liquifyRadius = radius, liquifyStrength = strength) }
    fun addWarp(sx: Float, sy: Float, ex: Float, ey: Float) {
        val st = _ui.value
        updateSelectedLayer("Liquify Warp") {
            it.copy(warpPoints = it.warpPoints + WarpPoint(sx, sy, ex, ey, st.liquifyRadius, st.liquifyStrength, st.liquifyMode))
        }
    }
    fun clearWarps() = updateSelectedLayer("Clear Warp") { it.copy(warpPoints = emptyList()) }

    // ---- Text & Shapes ----
    fun updateTextLayer(label: String = "Edit Text", finish: Boolean = true, fn: (PixoraLayer) -> PixoraLayer) {
        updateSelectedLayer(label, recordHistory = finish, fastRender = !finish, transform = fn)
    }

    fun importCustomFontAndApply(uri: Uri) {
        viewModelScope.launch {
            val asset = repository.importAssetFont(uri)
            if (asset == null) {
                postMessage("Invalid font file")
                return@launch
            }
            updateTextLayer("Apply Custom Font") { it.copy(customFontPath = asset.filePath) }
            postMessage("Applied font: ${asset.name}")
        }
    }

    fun updateShapeLayer(label: String = "Edit Shape", finish: Boolean = true, fn: (PixoraLayer) -> PixoraLayer) {
        updateSelectedLayer(label, recordHistory = finish, fastRender = !finish, transform = fn)
    }

    // ---- Drawing & Mask Painting ----
    fun setBrushTool(tool: BrushTool) = _ui.update { it.copy(brushTool = tool) }
    fun setBrushStyle(style: BrushStyle) = _ui.update { it.copy(brushStyle = style) }
    fun setBrushColor(color: Long) = _ui.update { it.copy(brushColor = color) }
    fun setBrushSize(size: Float) = _ui.update { it.copy(brushSize = size.coerceIn(2f, 120f)) }
    fun setBrushOpacity(opacity: Float) = _ui.update { it.copy(brushOpacity = opacity.coerceIn(0.05f, 1f)) }
    fun setBrushHardness(hardness: Float) = _ui.update { it.copy(brushHardness = hardness.coerceIn(0f, 1f)) }
    fun setMaskPaintMode(enabled: Boolean, reveal: Boolean = false) = _ui.update { it.copy(maskPaintMode = enabled, maskEraseReveal = reveal) }

    fun sampleColorAt(normX: Float, normY: Float) {
        val bmp = _ui.value.renderedBitmap ?: return
        val x = (normX * bmp.width).toInt().coerceIn(0, bmp.width - 1)
        val y = (normY * bmp.height).toInt().coerceIn(0, bmp.height - 1)
        val px = bmp.getPixel(x, y)
        val hex = (0xFF000000L) or (px.toLong() and 0x00FFFFFFL)
        _ui.update { it.copy(brushColor = hex, brushTool = BrushTool.BRUSH) }
        postMessage("Picked #${String.format("%06X", hex and 0xFFFFFF)}")
    }

    fun beginStroke(pt: StrokePoint) {
        val st = _ui.value
        if (st.brushTool == BrushTool.EYEDROPPER && !st.maskPaintMode) {
            sampleColorAt(pt.x, pt.y)
            return
        }
        val effectiveStyle = when (st.brushTool) {
            BrushTool.PENCIL -> BrushStyle.SKETCH
            BrushTool.PEN -> BrushStyle.HARD
            BrushTool.BLUR, BrushTool.SMUDGE -> BrushStyle.SOFT
            else -> st.brushStyle
        }
        val effectiveColor = when (st.brushTool) {
            BrushTool.DODGE -> 0x55FFFFFF
            BrushTool.BURN -> 0x55000000
            BrushTool.HEAL, BrushTool.CLONE -> st.brushColor
            else -> st.brushColor
        }
        val effectiveOpacity = when (st.brushTool) {
            BrushTool.DODGE, BrushTool.BURN -> (st.brushOpacity * 0.35f)
            BrushTool.BLUR, BrushTool.SMUDGE -> (st.brushOpacity * 0.45f)
            else -> st.brushOpacity
        }
        _ui.update {
            it.copy(
                inProgressStroke = DrawStroke(
                    points = listOf(pt),
                    color = effectiveColor,
                    size = st.brushSize,
                    opacity = effectiveOpacity,
                    hardness = st.brushHardness,
                    style = effectiveStyle,
                    isEraser = st.brushTool.isEraser || (st.maskPaintMode && st.maskEraseReveal)
                )
            )
        }
    }

    fun appendStroke(pt: StrokePoint) {
        _ui.update { st ->
            val cur = st.inProgressStroke ?: return@update st
            st.copy(inProgressStroke = cur.copy(points = cur.points + pt))
        }
    }

    fun endStroke() {
        val st = _ui.value
        val stroke = st.inProgressStroke ?: return
        _ui.update { it.copy(inProgressStroke = null) }
        if (st.maskPaintMode) {
            updateSelectedLayer("Paint Mask") { it.copy(maskEnabled = true, maskStrokes = it.maskStrokes + stroke) }
            return
        }
        val sel = st.selectedLayer
        val target = if (sel?.type == LayerType.DRAWING) sel else addDrawingLayer()
        val doc = _ui.value.document
        commitDocument(
            doc.copy(layers = doc.layers.map { if (it.id == target.id) it.copy(strokes = it.strokes + stroke) else it }),
            if (stroke.isEraser) "Erase Stroke" else "Brush Stroke"
        )
    }

    fun clearDrawingStrokes() {
        updateSelectedLayer("Clear Drawing") { it.copy(strokes = emptyList()) }
    }

    // ---- Selection ----
    fun setSelectionTool(tool: SelectionTool) = _ui.update { it.copy(selection = it.selection.copy(kind = tool)) }
    fun updateSelection(fn: (SelectionState) -> SelectionState) = _ui.update { it.copy(selection = fn(it.selection)) }
    fun clearSelection() = _ui.update { it.copy(selection = SelectionState()) }
    fun expandContractSelection(delta: Float) = _ui.update { st ->
        val s = st.selection
        if (!s.active) return@update st
        st.copy(selection = s.copy(
            left = (s.left - delta).coerceIn(0f, 0.9f),
            top = (s.top - delta).coerceIn(0f, 0.9f),
            right = (s.right + delta).coerceIn(0.1f, 1f),
            bottom = (s.bottom + delta).coerceIn(0.1f, 1f)
        ))
    }
    fun runMagicWand(normX: Float, normY: Float) {
        val bmp = _ui.value.renderedBitmap ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val bounds = PixelProcessor.magicWandBounds(bmp, normX, normY)
            _ui.update {
                it.copy(selection = it.selection.copy(active = true, kind = SelectionTool.MAGIC_WAND, left = bounds[0], top = bounds[1], right = bounds[2], bottom = bounds[3]))
            }
        }
    }
    fun convertSelectionToMask() {
        val s = _ui.value.selection
        if (!s.active) {
            postMessage("Draw a selection on the canvas first")
            return
        }
        // Build reveal stroke covering selection
        val pts = listOf(
            StrokePoint((s.left + s.right) / 2f, s.top),
            StrokePoint((s.left + s.right) / 2f, s.bottom)
        )
        val widthPx = ((s.right - s.left) * _ui.value.document.width).coerceAtLeast(30f)
        val stroke = DrawStroke(points = pts, size = widthPx, opacity = 1f, hardness = 1f - s.feather, isEraser = false)
        updateSelectedLayer("Selection to Mask") {
            it.copy(maskEnabled = true, maskInverted = !s.inverted, maskStrokes = listOf(stroke))
        }
        clearSelection()
        postMessage("Converted selection to layer mask")
    }

    // ---- Adjustments, Filters & Effects ----
    fun setAdjustGlobal(global: Boolean) = _ui.update { it.copy(adjustGlobal = global) }

    fun updateAdjustments(label: String = "Adjust", finish: Boolean = false, fn: (AdjustmentValues) -> AdjustmentValues) {
        val st = _ui.value
        val doc = st.document
        if (st.adjustGlobal || st.selectedLayer == null) {
            commitDocument(doc.copy(globalAdjustments = fn(doc.globalAdjustments)), label, recordHistory = finish, fastRender = !finish)
        } else {
            val sid = st.selectedLayer!!.id
            commitDocument(doc.copy(layers = doc.layers.map { if (it.id == sid) it.copy(adjustments = fn(it.adjustments)) else it }), label, recordHistory = finish, fastRender = !finish)
        }
    }

    fun resetAdjustments() = updateAdjustments("Reset Adjustments", finish = true) { AdjustmentValues() }

    fun applyPreset(preset: PresetEntity) {
        val (adj, fx) = DocumentJsonCodec.decodePresetPayload(preset.payloadJson)
        val doc = _ui.value.document
        commitDocument(doc.copy(globalAdjustments = adj, globalEffects = fx), "Preset: ${preset.name}")
        postMessage("Applied \"${preset.name}\"")
    }

    fun saveCurrentAsPreset(name: String, category: String) {
        viewModelScope.launch {
            val doc = _ui.value.document
            repository.savePreset(name, category, doc.globalAdjustments, doc.globalEffects)
            postMessage("Saved preset \"$name\"")
        }
    }

    fun saveCurrentAsTemplate(name: String) {
        viewModelScope.launch {
            val copy = _ui.value.document.copy(id = newId("tpl"), name = name.ifBlank { "${_ui.value.document.name} Template" })
            repository.saveDocument(copy, isTemplate = true, templateCategory = "Custom")
            postMessage("Saved custom template")
        }
    }

    fun addEffect(type: EffectType) {
        val doc = _ui.value.document
        commitDocument(doc.copy(globalEffects = doc.globalEffects + EffectItem(type = type, intensity = 0.45f)), "Add ${type.label}")
    }

    fun updateEffectIntensity(id: String, intensity: Float, finish: Boolean) {
        val doc = _ui.value.document
        commitDocument(doc.copy(globalEffects = doc.globalEffects.map { if (it.id == id) it.copy(intensity = intensity) else it }), "Effect Intensity", recordHistory = finish, fastRender = !finish)
    }

    fun toggleEffect(id: String) {
        val doc = _ui.value.document
        commitDocument(doc.copy(globalEffects = doc.globalEffects.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }), "Toggle Effect")
    }

    fun removeEffect(id: String) {
        val doc = _ui.value.document
        commitDocument(doc.copy(globalEffects = doc.globalEffects.filterNot { it.id == id }), "Remove Effect")
    }

    fun moveEffect(id: String, delta: Int) {
        val doc = _ui.value.document
        val idx = doc.globalEffects.indexOfFirst { it.id == id }
        val target = (idx + delta).coerceIn(0, doc.globalEffects.lastIndex)
        if (idx < 0 || idx == target) return
        val list = doc.globalEffects.toMutableList()
        val item = list.removeAt(idx)
        list.add(target, item)
        commitDocument(doc.copy(globalEffects = list), "Reorder Effect")
    }

    fun extractPalette() {
        val bmp = _ui.value.renderedBitmap ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val palette = ColorPaletteExtractor.extract(bmp, 6)
            _ui.update { it.copy(extractedPalette = palette) }
        }
    }

    // ---- Animation ----
    fun setPlaybackTime(ms: Int) {
        val clamped = ms.coerceIn(0, _ui.value.document.animationDurationMs)
        _ui.update { it.copy(playbackTimeMs = clamped) }
        scheduleRender(fast = true)
    }

    fun setAnimationConfig(durationMs: Int, fps: Int) {
        commitDocument(_ui.value.document.copy(animationDurationMs = durationMs.coerceIn(1000, 10000), animationFps = fps.coerceIn(8, 24)), "Animation Settings")
    }

    fun addOrUpdateKeyframe() {
        val layer = _ui.value.selectedLayer ?: run { postMessage("Select a layer first"); return }
        val t = _ui.value.playbackTimeMs
        val kf = LayerKeyframe(t, layer.transform.x, layer.transform.y, layer.transform.scaleX, layer.transform.rotation, layer.opacity)
        updateSelectedLayer("Add Keyframe") {
            val filtered = it.keyframes.filterNot { k -> abs(k.timeMs - t) < 80 }
            it.copy(keyframes = (filtered + kf).sortedBy { k -> k.timeMs })
        }
        postMessage("Keyframe added at ${t / 1000f}s")
    }

    fun applyMotionPreset(preset: String) {
        val layer = _ui.value.selectedLayer ?: run { postMessage("Select a layer first"); return }
        val dur = _ui.value.document.animationDurationMs
        val tr = layer.transform
        val kfs = when (preset) {
            "fade" -> listOf(
                LayerKeyframe(0, tr.x, tr.y, tr.scaleX, tr.rotation, 0f),
                LayerKeyframe(dur / 3, tr.x, tr.y, tr.scaleX, tr.rotation, 1f),
                LayerKeyframe(dur, tr.x, tr.y, tr.scaleX, tr.rotation, 1f)
            )
            "slide" -> listOf(
                LayerKeyframe(0, tr.x, (tr.y + 0.25f).coerceAtMost(1.2f), tr.scaleX, tr.rotation, 0f),
                LayerKeyframe(dur / 2, tr.x, tr.y, tr.scaleX, tr.rotation, 1f),
                LayerKeyframe(dur, tr.x, tr.y, tr.scaleX, tr.rotation, 1f)
            )
            "zoom" -> listOf(
                LayerKeyframe(0, tr.x, tr.y, 0.35f, tr.rotation, 0f),
                LayerKeyframe(dur / 2, tr.x, tr.y, tr.scaleX, tr.rotation, 1f),
                LayerKeyframe(dur, tr.x, tr.y, tr.scaleX * 1.08f, tr.rotation, 1f)
            )
            "spin" -> listOf(
                LayerKeyframe(0, tr.x, tr.y, tr.scaleX, 0f, layer.opacity),
                LayerKeyframe(dur, tr.x, tr.y, tr.scaleX, 360f, layer.opacity)
            )
            "pulse" -> listOf(
                LayerKeyframe(0, tr.x, tr.y, tr.scaleX, tr.rotation, layer.opacity),
                LayerKeyframe(dur / 2, tr.x, tr.y, tr.scaleX * 1.15f, tr.rotation, layer.opacity),
                LayerKeyframe(dur, tr.x, tr.y, tr.scaleX, tr.rotation, layer.opacity)
            )
            else -> listOf( // float
                LayerKeyframe(0, tr.x, tr.y, tr.scaleX, tr.rotation, layer.opacity),
                LayerKeyframe(dur / 2, tr.x, tr.y - 0.05f, tr.scaleX, tr.rotation, layer.opacity),
                LayerKeyframe(dur, tr.x, tr.y, tr.scaleX, tr.rotation, layer.opacity)
            )
        }
        updateSelectedLayer("Motion: $preset") { it.copy(keyframes = kfs) }
        postMessage("Applied $preset motion")
    }

    fun clearKeyframes() = updateSelectedLayer("Clear Keyframes") { it.copy(keyframes = emptyList()) }

    fun togglePlayback() {
        if (_ui.value.isPlaying) {
            playJob?.cancel()
            _ui.update { it.copy(isPlaying = false) }
            scheduleRender(fast = false)
            return
        }
        _ui.update { it.copy(isPlaying = true) }
        playJob = viewModelScope.launch {
            var t = _ui.value.playbackTimeMs
            while (isActive) {
                val doc = _ui.value.document
                val step = (1000 / doc.animationFps.coerceIn(8, 24)).coerceAtLeast(45)
                t = (t + step) % doc.animationDurationMs.coerceAtLeast(500)
                _ui.update { it.copy(playbackTimeMs = t) }
                val frame = withContext(Dispatchers.Default) {
                    repository.renderer.render(doc, maxDim = 540, timeMs = t)
                }
                _ui.update { it.copy(renderedBitmap = frame) }
                delay(step.toLong())
            }
        }
    }

    // ---- Save & Render ----
    fun saveNow(onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.saveDocument(_ui.value.document)
            onDone?.invoke()
        }
    }

    suspend fun export(format: ExportFormat, width: Int, height: Int, quality: Int, saveToGallery: Boolean): Result<File> {
        return runCatching {
            val file = exportManager.exportToFile(_ui.value.document, format, width, height, quality)
            if (saveToGallery) {
                exportManager.saveToGallery(file, format).getOrThrow()
            }
            _ui.update { it.copy(lastExportedFile = file) }
            file
        }
    }

    private fun scheduleRender(immediate: Boolean = false, fast: Boolean = false) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (!immediate && !fast) delay(28)
            _ui.update { it.copy(isRendering = true) }
            val snap = _ui.value.document
            val t = _ui.value.playbackTimeMs
            val dim = if (fast) 560 else 1024
            val bmp = withContext(Dispatchers.Default) {
                repository.renderer.render(snap, maxDim = dim, timeMs = t)
            }
            _ui.update { it.copy(renderedBitmap = bmp, isRendering = false) }
        }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1400)
            if (repository.settings.settingsFlow.first().autoSave) {
                repository.saveDocument(_ui.value.document)
            }
        }
    }

    override fun onCleared() {
        playJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun factory(
            projectId: String,
            initialToolKey: String?,
            repository: PixoraRepository,
            exportManager: ExportManager
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { EditorViewModel(projectId, initialToolKey, repository, exportManager) }
        }
    }
}
