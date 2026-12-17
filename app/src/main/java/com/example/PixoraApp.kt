package com.example

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.ai.AiStudioTool
import com.example.core.ai.PixoraAiRepository
import com.example.core.engine.BitmapRenderer
import com.example.core.engine.DocumentJsonCodec
import com.example.core.engine.ExportManager
import com.example.core.engine.ImageStorageManager
import com.example.core.engine.LayerTransform
import com.example.core.engine.LayerType
import com.example.core.engine.PixoraDocument
import com.example.core.engine.PixoraLayer
import com.example.core.engine.SampleAssets
import com.example.core.engine.TemplateCatalog
import com.example.data.local.PixoraDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.StudioSettings
import com.example.data.repository.PixoraRepository
import com.example.features.ai_studio.AiStudioScreen
import com.example.features.assets.AssetsScreen
import com.example.features.create.CreateNewSheet
import com.example.features.editor.EditorScreen
import com.example.features.editor.EditorViewModel
import com.example.features.home.HomeScreen
import com.example.features.projects.ProjectsScreen
import com.example.features.settings.SettingsScreen
import com.example.features.templates.TemplatesScreen
import com.example.ui.theme.PixoraTheme
import kotlinx.coroutines.launch

object PixoraRoutes {
    const val HOME = "home"
    const val PROJECTS = "projects"
    const val AI_STUDIO = "ai_studio"
    const val TEMPLATES = "templates"
    const val ASSETS = "assets"
    const val SETTINGS = "settings"
    const val EDITOR = "editor/{projectId}?tool={tool}"

    fun editor(projectId: String, tool: String? = null): String =
        if (tool != null) "editor/$projectId?tool=$tool" else "editor/$projectId"
}

private data class NavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class PixoraContainer(context: Context) {
    val db = PixoraDatabase.getInstance(context)
    val storage = ImageStorageManager(context.applicationContext)
    val renderer = BitmapRenderer(storage)
    val settings = SettingsDataStore(context.applicationContext)
    val exportManager = ExportManager(context.applicationContext, renderer, storage)
    val repository = PixoraRepository(db, storage, renderer, settings)
    val aiRepository = PixoraAiRepository()
}

@Composable
fun PixoraApp(container: PixoraContainer) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbar = remember { SnackbarHostState() }

    val settings by container.settings.settingsFlow.collectAsStateWithLifecycle(StudioSettings())
    val projects by container.repository.projects.collectAsStateWithLifecycle(emptyList())
    val userTemplates by container.repository.userTemplates.collectAsStateWithLifecycle(emptyList())
    val folders by container.repository.folders.collectAsStateWithLifecycle(emptyList())
    val presets by container.repository.presets.collectAsStateWithLifecycle(emptyList())
    val assets by container.repository.assets.collectAsStateWithLifecycle(emptyList())

    LaunchedEffect(Unit) {
        container.repository.ensureSeeded()
    }

    var showCreateSheet by remember { mutableStateOf(false) }
    var pendingAiTool by remember { mutableStateOf<AiStudioTool?>(null) }
    var pendingAiProjectId by remember { mutableStateOf<String?>(null) }
    var pendingCollageLayout by remember { mutableStateOf<String?>(null) }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openEditor(projectId: String, tool: String? = null) {
        navController.navigate(PixoraRoutes.editor(projectId, tool))
    }

    val singlePhotoImport = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = container.storage.importImageUri(uri)
            if (path == null) {
                snackbar.showSnackbar("Could not read selected photo")
                return@launch
            }
            val bmp = container.storage.loadBitmap(path, maxDim = 1280)
            val w = bmp?.width?.coerceIn(480, 2048) ?: settings.defaultCanvasWidth
            val h = bmp?.height?.coerceIn(480, 2048) ?: settings.defaultCanvasHeight
            val doc = PixoraDocument(
                name = "Photo Edit",
                width = w,
                height = h,
                backgroundColor = 0xFF111318,
                layers = listOf(PixoraLayer(name = "Background Photo", type = LayerType.IMAGE, imageSource = path, widthRatio = 1f, heightRatio = 1f))
            )
            val saved = container.repository.saveDocument(doc)
            openEditor(saved.id)
        }
    }

    val multiPhotoImport = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val collage = pendingCollageLayout
        pendingCollageLayout = null
        scope.launch {
            val paths = uris.mapNotNull { container.storage.importImageUri(it) }
            if (paths.isEmpty()) return@launch
            val doc = if (collage != null) {
                TemplateCatalog.buildCollage(paths, collage)
            } else {
                PixoraDocument(
                    name = "Composite (${paths.size})",
                    width = settings.defaultCanvasWidth,
                    height = settings.defaultCanvasHeight,
                    backgroundColor = 0xFF14161B,
                    layers = paths.mapIndexed { idx, p ->
                        PixoraLayer(
                            name = "Photo ${idx + 1}",
                            type = LayerType.IMAGE,
                            imageSource = p,
                            widthRatio = if (idx == 0) 1f else 0.65f,
                            heightRatio = if (idx == 0) 1f else 0.65f,
                            transform = LayerTransform(x = 0.5f + idx * 0.03f, y = 0.5f + idx * 0.03f)
                        )
                    }
                )
            }
            val saved = container.repository.saveDocument(doc)
            openEditor(saved.id)
        }
    }

    val importAssetImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = container.repository.importAssetImage(uri)
                snackbar.showSnackbar(if (res != null) "Added to Assets" else "Import failed")
            }
        }
    }

    val importFont = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = container.repository.importAssetFont(uri)
                snackbar.showSnackbar(if (res != null) "Imported font: ${res.name}" else "Invalid font file")
            }
        }
    }

    val importPreset = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
                val ok = if (text != null) container.repository.importPresetJson(uri.lastPathSegment ?: "Imported", text) else false
                snackbar.showSnackbar(if (ok) "Preset imported" else "Invalid preset JSON file")
            }
        }
    }

    val navDests = listOf(
        NavDest(PixoraRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
        NavDest(PixoraRoutes.PROJECTS, "Projects", Icons.Rounded.Folder, Icons.Outlined.Folder),
        NavDest(PixoraRoutes.AI_STUDIO, "AI Studio", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
        NavDest(PixoraRoutes.TEMPLATES, "Templates", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
        NavDest(PixoraRoutes.ASSETS, "Assets", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2)
    )
    val railDests = navDests + NavDest(PixoraRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val isInEditor = currentRoute?.startsWith("editor/") == true

    PixoraTheme(themeMode = settings.themeMode, accentKey = settings.accentKey, fontKey = settings.fontKey) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && !isInEditor) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            FloatingActionButton(
                                onClick = { showCreateSheet = true },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Create new")
                            }
                        },
                        modifier = Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Spacer(Modifier.weight(0.2f))
                        railDests.forEach { d ->
                            val sel = currentRoute == d.route
                            NavigationRailItem(
                                selected = sel,
                                onClick = { navigateTab(d.route) },
                                icon = { Icon(if (sel) d.selectedIcon else d.unselectedIcon, d.label) },
                                label = { Text(d.label) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Scaffold(
                    contentWindowInsets = if (isInEditor) WindowInsets(0) else WindowInsets.statusBars,
                    snackbarHost = { SnackbarHost(snackbar) },
                    floatingActionButton = {
                        if (!useRail && !isInEditor && currentRoute in listOf(PixoraRoutes.HOME, PixoraRoutes.PROJECTS, PixoraRoutes.TEMPLATES)) {
                            FloatingActionButton(
                                onClick = { showCreateSheet = true },
                                shape = RoundedCornerShape(18.dp),
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_create_new")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Create new project")
                            }
                        }
                    },
                    bottomBar = {
                        if (!isInEditor) {
                            Surface(color = MaterialTheme.colorScheme.surface) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (useRail) Modifier.navigationBarsPadding() else Modifier)
                                ) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                    Text(
                                        text = stringResource(R.string.footer_developed_by),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp, bottom = if (useRail) 6.dp else 2.dp)
                                            .testTag("footer_developed_by")
                                    )
                                    if (!useRail) {
                                        NavigationBar(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 0.dp
                                        ) {
                                            navDests.forEach { d ->
                                                val sel = currentRoute == d.route
                                                NavigationBarItem(
                                                    selected = sel,
                                                    onClick = { navigateTab(d.route) },
                                                    icon = { Icon(if (sel) d.selectedIcon else d.unselectedIcon, d.label) },
                                                    label = { Text(d.label, maxLines = 1) },
                                                    modifier = Modifier.testTag("nav_${d.route}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(if (isInEditor) androidx.compose.foundation.layout.PaddingValues(0.dp) else innerPadding)) {
                        NavHost(navController = navController, startDestination = PixoraRoutes.HOME) {
                            composable(PixoraRoutes.HOME) {
                                HomeScreen(
                                    projects = projects,
                                    presets = presets,
                                    assets = assets,
                                    onCreateNew = { showCreateSheet = true },
                                    onImportPhoto = { singlePhotoImport.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    onOpenProject = { openEditor(it) },
                                    onOpenToolOnLatest = { toolKey ->
                                        if (toolKey == "collage") {
                                            navigateTab(PixoraRoutes.TEMPLATES)
                                        } else {
                                            val latest = projects.firstOrNull()
                                            if (latest != null) openEditor(latest.id, toolKey)
                                            else showCreateSheet = true
                                        }
                                    },
                                    onOpenAiTool = { tool ->
                                        pendingAiTool = tool
                                        pendingAiProjectId = null
                                        navigateTab(PixoraRoutes.AI_STUDIO)
                                    },
                                    onOpenTemplate = { tpl ->
                                        scope.launch {
                                            val saved = container.repository.instantiateTemplate(tpl.buildDocument())
                                            openEditor(saved.id)
                                        }
                                    },
                                    onOpenAllProjects = { navigateTab(PixoraRoutes.PROJECTS) },
                                    onOpenAllTemplates = { navigateTab(PixoraRoutes.TEMPLATES) },
                                    onOpenAllAssets = { navigateTab(PixoraRoutes.ASSETS) },
                                    onOpenAiStudio = { pendingAiTool = null; navigateTab(PixoraRoutes.AI_STUDIO) },
                                    onOpenSettings = { navigateTab(PixoraRoutes.SETTINGS) },
                                    onApplyPresetToLatest = { preset ->
                                        scope.launch {
                                            val latest = projects.firstOrNull() ?: return@launch
                                            val doc = container.repository.getDocument(latest.id) ?: return@launch
                                            val (adj, fx) = DocumentJsonCodec.decodePresetPayload(preset.payloadJson)
                                            container.repository.saveDocument(doc.copy(globalAdjustments = adj, globalEffects = fx))
                                            openEditor(latest.id, "filter")
                                        }
                                    }
                                )
                            }

                            composable(PixoraRoutes.PROJECTS) {
                                ProjectsScreen(
                                    projects = projects,
                                    folders = folders,
                                    onOpenProject = { openEditor(it) },
                                    onCreateNew = { showCreateSheet = true },
                                    onToggleFavorite = { id, fav -> scope.launch { container.repository.setProjectFavorite(id, fav) } },
                                    onRenameProject = { id, n -> scope.launch { container.repository.renameProject(id, n) } },
                                    onDuplicateProject = { id -> scope.launch { container.repository.duplicateProject(id); snackbar.showSnackbar("Duplicated") } },
                                    onDeleteProject = { id -> scope.launch { container.repository.deleteProject(id); snackbar.showSnackbar("Deleted") } },
                                    onMoveToFolder = { id, fid -> scope.launch { container.repository.moveProjectToFolder(id, fid) } },
                                    onCreateFolder = { n, c -> scope.launch { container.repository.createFolder(n, c) } },
                                    onDeleteFolder = { id -> scope.launch { container.repository.deleteFolder(id) } }
                                )
                            }

                            composable(PixoraRoutes.AI_STUDIO) {
                                AiStudioScreen(
                                    repository = container.repository,
                                    aiRepository = container.aiRepository,
                                    initialTool = pendingAiTool,
                                    targetProjectId = pendingAiProjectId,
                                    onApplyResultToProject = { targetId, bitmap, label ->
                                        scope.launch {
                                            val path = container.storage.saveBitmapAsMedia(bitmap, "ai")
                                            if (targetId != null) {
                                                val doc = container.repository.getDocument(targetId)
                                                if (doc != null) {
                                                    val layer = PixoraLayer(name = label, type = LayerType.IMAGE, imageSource = path, widthRatio = 1f, heightRatio = 1f)
                                                    container.repository.saveDocument(doc.copy(layers = doc.layers + layer))
                                                    pendingAiProjectId = null
                                                    openEditor(doc.id, "layers")
                                                    return@launch
                                                }
                                            }
                                            val doc = PixoraDocument(
                                                name = label,
                                                width = bitmap.width.coerceIn(512, 2048),
                                                height = bitmap.height.coerceIn(512, 2048),
                                                layers = listOf(PixoraLayer(name = label, type = LayerType.IMAGE, imageSource = path, widthRatio = 1f, heightRatio = 1f))
                                            )
                                            val saved = container.repository.saveDocument(doc)
                                            pendingAiProjectId = null
                                            openEditor(saved.id)
                                        }
                                    },
                                    onApplyAdjustmentsToProject = { targetId, sourceKey, bitmap, adj ->
                                        scope.launch {
                                            if (targetId != null) {
                                                val doc = container.repository.getDocument(targetId)
                                                if (doc != null) {
                                                    container.repository.saveDocument(doc.copy(globalAdjustments = adj))
                                                    pendingAiProjectId = null
                                                    openEditor(doc.id, "adjust")
                                                    return@launch
                                                }
                                            }
                                            val src = sourceKey ?: bitmap?.let { container.storage.saveBitmapAsMedia(it, "ai_src") } ?: SampleAssets.PORTRAIT
                                            val doc = PixoraDocument(
                                                name = "AI Graded Edit",
                                                width = 1080,
                                                height = 1350,
                                                layers = listOf(PixoraLayer(name = "Photo", type = LayerType.IMAGE, imageSource = src, widthRatio = 1f, heightRatio = 1f)),
                                                globalAdjustments = adj
                                            )
                                            val saved = container.repository.saveDocument(doc)
                                            openEditor(saved.id, "adjust")
                                        }
                                    }
                                )
                            }

                            composable(PixoraRoutes.TEMPLATES) {
                                TemplatesScreen(
                                    userTemplates = userTemplates,
                                    onUseTemplate = { tpl ->
                                        scope.launch {
                                            val saved = container.repository.instantiateTemplate(tpl.buildDocument())
                                            openEditor(saved.id)
                                        }
                                    },
                                    onUseUserTemplate = { id ->
                                        scope.launch {
                                            val doc = container.repository.getDocument(id) ?: return@launch
                                            val saved = container.repository.instantiateTemplate(doc)
                                            openEditor(saved.id)
                                        }
                                    },
                                    onDuplicateUserTemplate = { id -> scope.launch { container.repository.duplicateProject(id, asTemplate = true) } },
                                    onDeleteUserTemplate = { id -> scope.launch { container.repository.deleteProject(id) } },
                                    onStartCollage = { layout ->
                                        scope.launch {
                                            val doc = TemplateCatalog.buildCollage(emptyList(), layout)
                                            val saved = container.repository.saveDocument(doc)
                                            openEditor(saved.id)
                                        }
                                    }
                                )
                            }

                            composable(PixoraRoutes.ASSETS) {
                                AssetsScreen(
                                    assets = assets,
                                    presets = presets,
                                    onImportImageAsset = { importAssetImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    onImportFontAsset = { importFont.launch(arrayOf("font/*", "application/octet-stream")) },
                                    onImportPresetJson = { importPreset.launch(arrayOf("application/json", "text/*")) },
                                    onDeleteAsset = { id -> scope.launch { container.repository.deleteAsset(id) } },
                                    onOpenImageInEditor = { path ->
                                        scope.launch {
                                            val doc = PixoraDocument(
                                                name = "Asset Edit",
                                                width = settings.defaultCanvasWidth,
                                                height = settings.defaultCanvasHeight,
                                                layers = listOf(PixoraLayer(name = "Asset", type = LayerType.IMAGE, imageSource = path, widthRatio = 1f, heightRatio = 1f))
                                            )
                                            openEditor(container.repository.saveDocument(doc).id)
                                        }
                                    },
                                    onApplyPreset = { preset ->
                                        scope.launch {
                                            val latest = projects.firstOrNull()
                                            if (latest == null) {
                                                snackbar.showSnackbar("Create a project first to apply this preset")
                                                return@launch
                                            }
                                            val doc = container.repository.getDocument(latest.id) ?: return@launch
                                            val (adj, fx) = DocumentJsonCodec.decodePresetPayload(preset.payloadJson)
                                            container.repository.saveDocument(doc.copy(globalAdjustments = adj, globalEffects = fx))
                                            openEditor(latest.id)
                                        }
                                    },
                                    onTogglePresetFav = { id, fav -> scope.launch { container.repository.togglePresetFavorite(id, fav) } },
                                    onExportPreset = { preset ->
                                        scope.launch {
                                            val file = container.exportManager.exportPresetFile(preset.name, preset.payloadJson)
                                            ctx.startActivity(Intent.createChooser(container.exportManager.buildShareIntent(file, "application/json"), "Export Preset"))
                                        }
                                    },
                                    onDeletePreset = { id -> scope.launch { container.repository.deletePreset(id) } }
                                )
                            }

                            composable(PixoraRoutes.SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    onSetThemeMode = { scope.launch { container.settings.setThemeMode(it) } },
                                    onSetAccent = { scope.launch { container.settings.setAccent(it) } },
                                    onSetBackdrop = { scope.launch { container.settings.setBackdrop(it) } },
                                    onSetFont = { scope.launch { container.settings.setFont(it) } },
                                    onSetCompactToolbar = { scope.launch { container.settings.setCompactToolbar(it) } },
                                    onSetAutoSave = { scope.launch { container.settings.setAutoSave(it) } },
                                    onSetDefaultQuality = { scope.launch { container.settings.setDefaultQuality(it) } },
                                    onSetDefaultCanvasSize = { w, h -> scope.launch { container.settings.setDefaultCanvasSize(w, h) } },
                                    onLoadStorage = { container.storage.computeStorageBytes() },
                                    onClearCache = {
                                        scope.launch {
                                            container.storage.clearMemoryCache()
                                            container.storage.clearDiskCache()
                                            snackbar.showSnackbar("Cache cleared")
                                        }
                                    }
                                )
                            }

                            composable(
                                route = PixoraRoutes.EDITOR,
                                arguments = listOf(
                                    navArgument("projectId") { type = NavType.StringType },
                                    navArgument("tool") { type = NavType.StringType; nullable = true; defaultValue = null }
                                )
                            ) { entry ->
                                val pid = entry.arguments?.getString("projectId") ?: return@composable
                                val tool = entry.arguments?.getString("tool")
                                val vm: EditorViewModel = viewModel(
                                    key = "editor_$pid",
                                    factory = EditorViewModel.factory(pid, tool, container.repository, container.exportManager)
                                )
                                EditorScreen(
                                    viewModel = vm,
                                    settings = settings,
                                    presets = presets,
                                    assets = assets,
                                    onBack = { navController.popBackStack() },
                                    onOpenAiStudioWithProject = { id ->
                                        pendingAiProjectId = id
                                        pendingAiTool = null
                                        navigateTab(PixoraRoutes.AI_STUDIO)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (showCreateSheet) {
                CreateNewSheet(
                    defaultWidth = settings.defaultCanvasWidth,
                    defaultHeight = settings.defaultCanvasHeight,
                    onDismiss = { showCreateSheet = false },
                    onImportSinglePhoto = { singlePhotoImport.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onImportMultiplePhotos = {
                        pendingCollageLayout = null
                        multiPhotoImport.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onCreateBlank = { name, w, h, bg ->
                        scope.launch {
                            val doc = PixoraDocument(name = name, width = w, height = h, backgroundColor = bg)
                            val saved = container.repository.saveDocument(doc)
                            openEditor(saved.id)
                        }
                    },
                    onStartFromSample = { key, title ->
                        scope.launch {
                            val doc = PixoraDocument(
                                name = title,
                                width = 1080,
                                height = if (key == SampleAssets.PORTRAIT) 1440 else if (key == SampleAssets.HERO) 720 else 1080,
                                layers = listOf(PixoraLayer(name = title, type = LayerType.IMAGE, imageSource = key, widthRatio = 1f, heightRatio = 1f))
                            )
                            openEditor(container.repository.saveDocument(doc).id)
                        }
                    },
                    onStartCollage = { layout ->
                        scope.launch {
                            val doc = TemplateCatalog.buildCollage(emptyList(), layout)
                            openEditor(container.repository.saveDocument(doc).id)
                        }
                    }
                )
            }
        }
    }
}
