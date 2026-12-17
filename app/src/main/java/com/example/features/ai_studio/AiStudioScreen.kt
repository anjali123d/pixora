package com.example.features.ai_studio

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ai.AiStudioTool
import com.example.core.ai.AiToolCategory
import com.example.core.ai.CompositionSuggestion
import com.example.core.ai.PixoraAiRepository
import com.example.core.engine.AdjustmentValues
import com.example.core.engine.SampleAssets
import com.example.core.ui.BeforeAfterSlider
import com.example.data.repository.PixoraRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AiStudioScreen(
    repository: PixoraRepository,
    aiRepository: PixoraAiRepository,
    initialTool: AiStudioTool?,
    targetProjectId: String?,
    onApplyResultToProject: (projectId: String?, bitmap: Bitmap, label: String) -> Unit,
    onApplyAdjustmentsToProject: (projectId: String?, sourceKey: String?, bitmap: Bitmap?, adj: AdjustmentValues) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var selectedCategory by remember { mutableStateOf(AiToolCategory.ALL) }
    var activeTool by remember { mutableStateOf(initialTool) }

    LaunchedEffect(initialTool) {
        if (initialTool != null) activeTool = initialTool
    }

    if (activeTool == null) {
        val tools = remember(selectedCategory) {
            if (selectedCategory == AiToolCategory.ALL) AiStudioTool.entries
            else AiStudioTool.entries.filter { it.category == selectedCategory }
        }
        Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("AI Creative Studio", style = MaterialTheme.typography.headlineMedium)
                }
                Text(
                    "19 studio-grade image & vision tools powered by Gemini via Firebase AI Logic",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AiToolCategory.entries) { cat ->
                    FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.label) })
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(tools, key = { it.name }) { tool ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { activeTool = tool }
                            .testTag("ai_tool_${tool.name.lowercase()}")
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tool.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(8.dp)) {
                                Text(tool.category.label.uppercase(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Active AI Tool Workspace
    val tool = activeTool!!
    var sourceBitmap by remember(targetProjectId) { mutableStateOf<Bitmap?>(null) }
    var sourceKey by remember { mutableStateOf<String?>(SampleAssets.PORTRAIT) }
    var prompt by remember(tool) { mutableStateOf("") }
    var paintMask by remember(tool) { mutableStateOf(false) }
    var maskPaths by remember(tool) { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var currentPath by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var variantCount by remember { mutableIntStateOf(1) }

    var isLoading by remember { mutableStateOf(false) }
    var loadingLabel by remember { mutableStateOf("Synthesizing...") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var results by remember(tool) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var selectedResultIdx by remember { mutableIntStateOf(0) }
    var suggestion by remember(tool) { mutableStateOf<CompositionSuggestion?>(null) }

    // Load active project or default sample photo
    LaunchedEffect(targetProjectId, sourceKey) {
        if (targetProjectId != null && sourceBitmap == null) {
            val doc = repository.getDocument(targetProjectId)
            if (doc != null) {
                sourceBitmap = withContext(Dispatchers.Default) { repository.renderer.render(doc, maxDim = 960) }
                return@LaunchedEffect
            }
        }
        if (sourceKey != null) {
            sourceBitmap = withContext(Dispatchers.IO) { repository.storage.loadBitmap(sourceKey, maxDim = 960) }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = repository.storage.importImageUri(uri)
                if (path != null) {
                    sourceKey = path
                    sourceBitmap = withContext(Dispatchers.IO) { repository.storage.loadBitmap(path, maxDim = 960) }
                    results = emptyList(); suggestion = null; maskPaths = emptyList()
                }
            }
        }
    }

    fun runTool() {
        val src = sourceBitmap ?: return
        if (tool.needsPrompt && prompt.isBlank()) {
            errorMessage = "Please enter a short prompt describing your edit."
            return
        }
        scope.launch {
            isLoading = true; errorMessage = null; suggestion = null
            if (tool.isTextAnalysis) {
                loadingLabel = "Analyzing composition & lighting..."
                aiRepository.analyzeComposition(src, prompt).fold(
                    onSuccess = { suggestion = it },
                    onFailure = { errorMessage = it.localizedMessage ?: "Analysis failed." }
                )
            } else {
                val maskOverlay = if (tool.supportsMask && maskPaths.isNotEmpty()) {
                    withContext(Dispatchers.Default) { buildMaskOverlay(src, maskPaths) }
                } else null
                val generated = mutableListOf<Bitmap>()
                for (i in 1..variantCount) {
                    loadingLabel = if (variantCount > 1) "Generating result $i of $variantCount (30–60s)..." else "Generating AI edit (may take 30–60s)..."
                    val r = aiRepository.runImageTool(tool, src, maskOverlay, prompt)
                    r.onSuccess { generated.add(it) }
                        .onFailure { errorMessage = it.localizedMessage ?: "AI generation failed." }
                }
                maskOverlay?.recycle()
                if (generated.isNotEmpty()) {
                    results = generated
                    selectedResultIdx = 0
                }
            }
            isLoading = false
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activeTool = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "All AI tools")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(tool.title, style = MaterialTheme.typography.titleLarge)
                    Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Image preview / Before-After comparison / Mask painter
        item {
            val activeResult = results.getOrNull(selectedResultIdx)
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF12141A))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    activeResult != null && sourceBitmap != null -> {
                        BeforeAfterSlider(before = sourceBitmap!!, after = activeResult, modifier = Modifier.fillMaxSize())
                    }
                    sourceBitmap != null -> {
                        val img = remember(sourceBitmap) { sourceBitmap!!.asImageBitmap() }
                        Image(
                            bitmap = img,
                            contentDescription = "Source photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (tool.supportsMask) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(paintMask) {
                                        if (!paintMask) return@pointerInput
                                        detectDragGestures(
                                            onDragStart = { off ->
                                                currentPath = listOf(Offset(off.x / size.width, off.y / size.height))
                                            },
                                            onDragEnd = {
                                                if (currentPath.size >= 2) maskPaths = maskPaths + listOf(currentPath)
                                                currentPath = emptyList()
                                            }
                                        ) { change, _ ->
                                            currentPath = currentPath + Offset(
                                                (change.position.x / size.width).coerceIn(0f, 1f),
                                                (change.position.y / size.height).coerceIn(0f, 1f)
                                            )
                                            change.consume()
                                        }
                                    }
                            ) {
                                val allPaths = if (currentPath.size >= 2) maskPaths + listOf(currentPath) else maskPaths
                                allPaths.forEach { pts ->
                                    if (pts.size >= 2) {
                                        val p = Path().apply {
                                            moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                            pts.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                                        }
                                        drawPath(p, Color(0x88EC4899), style = Stroke(28.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.height(14.dp))
                            Text(loadingLabel, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        }
                    }
                }
            }
        }

        // Source photo picker strip & mask toggle
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilledTonalButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Rounded.PhotoLibrary, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }
                if (tool.supportsMask) {
                    item {
                        FilterChip(
                            selected = paintMask,
                            onClick = { paintMask = !paintMask },
                            label = { Text(if (paintMask) "Painting Area" else "Select Area") },
                            leadingIcon = { Icon(Icons.Rounded.Brush, null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    if (maskPaths.isNotEmpty()) {
                        item {
                            FilterChip(selected = false, onClick = { maskPaths = emptyList() }, label = { Text("Clear Mask") }, leadingIcon = { Icon(Icons.Rounded.Clear, null, modifier = Modifier.size(14.dp)) })
                        }
                    }
                }
                items(SampleAssets.all) { sample ->
                    Image(
                        painter = painterResource(sample.resId),
                        contentDescription = sample.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(if (sourceKey == sample.key) 2.5.dp else 1.dp, if (sourceKey == sample.key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                            .clickable {
                                sourceKey = sample.key; results = emptyList(); suggestion = null; maskPaths = emptyList()
                            }
                    )
                }
            }
        }

        // Variant picker if multiple results returned
        if (results.size > 1) {
            item {
                Row(modifier = Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    results.forEachIndexed { idx, bmp ->
                        val img = remember(bmp) { bmp.asImageBitmap() }
                        Image(
                            bitmap = img,
                            contentDescription = "Variant ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(if (idx == selectedResultIdx) 3.dp else 1.dp, if (idx == selectedResultIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                .clickable { selectedResultIdx = idx }
                        )
                    }
                }
            }
        }

        // Prompt & generate CTA
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(if (tool.needsPrompt) "Describe your edit" else "Optional direction") },
                    placeholder = { Text(tool.promptHint) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input")
                )
                if (!tool.isTextAnalysis) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Results:", style = MaterialTheme.typography.labelLarge)
                        FilterChip(selected = variantCount == 1, onClick = { variantCount = 1 }, label = { Text("1 Result") })
                        FilterChip(selected = variantCount == 2, onClick = { variantCount = 2 }, label = { Text("2 Variants") })
                    }
                }

                errorMessage?.let { err ->
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }

                Button(
                    enabled = !isLoading && sourceBitmap != null,
                    onClick = ::runTool,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("ai_generate_button")
                ) {
                    Icon(if (results.isEmpty()) Icons.Rounded.AutoAwesome else Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (tool.isTextAnalysis) "Analyze Photo" else if (results.isEmpty()) "Generate ${tool.title}" else "Regenerate")
                }

                // Apply result buttons
                results.getOrNull(selectedResultIdx)?.let { chosen ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { onApplyResultToProject(targetProjectId, chosen, tool.title) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Layers, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (targetProjectId != null) "Apply as Layer" else "Open in Editor")
                        }
                        if (targetProjectId != null) {
                            FilledTonalButton(
                                onClick = { onApplyResultToProject(null, chosen, tool.title) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("New Project")
                            }
                        }
                    }
                }
            }
        }

        // Structured Composition Suggestion Result
        suggestion?.let { s ->
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(s.headline, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("${s.scoreOutOf10}/10", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                        }
                        if (s.strengths.isNotEmpty()) {
                            Text("What Works", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            s.strengths.forEach { line ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(line, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        if (s.tips.isNotEmpty()) {
                            Text("Actionable Tips", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            s.tips.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Button(
                            onClick = { onApplyAdjustmentsToProject(targetProjectId, sourceKey, sourceBitmap, s.recommendedAdjustments) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Apply Suggested Recipe in Editor")
                        }
                    }
                }
            }
        }
    }
}

private fun buildMaskOverlay(source: Bitmap, paths: List<List<Offset>>): Bitmap {
    val out = source.copy(Bitmap.Config.ARGB_8888, true)
    val c = AndroidCanvas(out)
    val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(180, 255, 0, 220)
        style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
        strokeWidth = maxOf(out.width, out.height) * 0.06f
    }
    paths.forEach { pts ->
        if (pts.size >= 2) {
            val ap = AndroidPath().apply {
                moveTo(pts.first().x * out.width, pts.first().y * out.height)
                pts.drop(1).forEach { lineTo(it.x * out.width, it.y * out.height) }
            }
            c.drawPath(ap, p)
        }
    }
    return out
}
