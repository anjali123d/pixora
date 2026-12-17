package com.example.features.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ai.AiStudioTool
import com.example.core.engine.StudioTemplate
import com.example.core.engine.TemplateCatalog
import com.example.core.ui.ProjectThumbImage
import com.example.core.ui.SectionHeader
import com.example.core.ui.formatRelativeTime
import com.example.data.local.AssetEntity
import com.example.data.local.PresetEntity
import com.example.data.local.ProjectEntity
import java.io.File

private data class QuickTool(val label: String, val icon: ImageVector, val toolKey: String, val tint: Color)

@Composable
fun HomeScreen(
    projects: List<ProjectEntity>,
    presets: List<PresetEntity>,
    assets: List<AssetEntity>,
    onCreateNew: () -> Unit,
    onImportPhoto: () -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenToolOnLatest: (String) -> Unit,
    onOpenAiTool: (AiStudioTool) -> Unit,
    onOpenTemplate: (StudioTemplate) -> Unit,
    onOpenAllProjects: () -> Unit,
    onOpenAllTemplates: () -> Unit,
    onOpenAllAssets: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    onApplyPresetToLatest: (PresetEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = projects.firstOrNull()
    val favoritePresets = presets.filter { it.isFavorite }.ifEmpty { presets.take(4) }
    val popularTools = listOf(
        QuickTool("Layers", Icons.Rounded.Layers, "layers", Color(0xFF2F6BFF)),
        QuickTool("Adjust", Icons.Rounded.Tune, "adjust", Color(0xFFD97706)),
        QuickTool("Filters", Icons.Rounded.FilterVintage, "filter", Color(0xFF0E9F6E)),
        QuickTool("Paint", Icons.Rounded.Brush, "draw", Color(0xFFE11D48)),
        QuickTool("Type", Icons.Rounded.TextFields, "text", Color(0xFF6366F1)),
        QuickTool("Effects", Icons.Rounded.AutoFixHigh, "fx", Color(0xFF0EA5E9)),
        QuickTool("Collage", Icons.Rounded.GridView, "collage", Color(0xFF8B5CF6)),
        QuickTool("Motion", Icons.Rounded.MovieFilter, "animate", Color(0xFFEA580C))
    )
    val aiSuggestions = listOf(
        AiStudioTool.BG_REMOVER to Icons.Rounded.Wallpaper,
        AiStudioTool.ENHANCER to Icons.Rounded.AutoAwesome,
        AiStudioTool.SKY_REPLACEMENT to Icons.Rounded.ColorLens,
        AiStudioTool.COMPOSITION to Icons.Rounded.AutoFixHigh
    )

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        // Editorial Top Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_pixora_mark_1797481197833),
                        contentDescription = "Pixora logo",
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "PIXORA",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.home_welcome_eyebrow),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.nav_settings))
                }
            }
        }

        // Hero Welcome & Primary Actions
        item {
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_hero_studio_1797481201641),
                    contentDescription = "Pixora editorial showcase",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x220E1014), Color(0xBB0E1014), Color(0xEB0E1014))
                            )
                        )
                )
                Column(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("LOCAL-FIRST • AI STUDIO", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.home_welcome_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onCreateNew,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f).testTag("home_create_new_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_create_new), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = onImportPhoto,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.18f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.weight(1f).testTag("home_import_photo_button")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_import_photo), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }

        // Continue Editing Card
        if (latest != null) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_continue_editing),
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenProject(latest.id) }
                        .testTag("home_continue_card")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProjectThumbImage(
                            thumbnailPath = latest.thumbnailPath,
                            contentDescription = latest.name,
                            modifier = Modifier.size(82.dp).clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(latest.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${latest.width}×${latest.height}  •  ${latest.layerCount} layers",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Edited ${formatRelativeTime(latest.updatedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume editing", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }

        // Popular Editing Tools
        item {
            SectionHeader(
                title = stringResource(R.string.home_popular_tools),
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(popularTools) { tool ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenToolOnLatest(tool.toolKey) }
                            .padding(vertical = 4.dp)
                            .testTag("home_tool_${tool.toolKey}")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = tool.tint.copy(alpha = 0.14f),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(tool.icon, contentDescription = tool.label, tint = tool.tint, modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(tool.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }

        // AI Editing Suggestions
        item {
            SectionHeader(
                title = stringResource(R.string.home_ai_suggestions),
                actionLabel = "All 19",
                onAction = onOpenAiStudio,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(aiSuggestions) { (tool, icon) ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .width(204.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenAiTool(tool) }
                            .testTag("home_ai_${tool.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(tool.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(3.dp))
                            Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }

        // Recent Projects
        if (projects.size > 1) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_recent_projects),
                    actionLabel = stringResource(R.string.action_see_all),
                    onAction = onOpenAllProjects,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(projects.take(6), key = { it.id }) { proj ->
                        Column(
                            modifier = Modifier
                                .width(146.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenProject(proj.id) }
                        ) {
                            ProjectThumbImage(
                                thumbnailPath = proj.thumbnailPath,
                                contentDescription = proj.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.9f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(proj.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${proj.width}×${proj.height}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }

        // Creative Templates
        item {
            SectionHeader(
                title = stringResource(R.string.home_creative_templates),
                actionLabel = stringResource(R.string.action_see_all),
                onAction = onOpenAllTemplates,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(TemplateCatalog.all.take(6), key = { it.id }) { tpl ->
                    Box(
                        modifier = Modifier
                            .width(156.dp)
                            .height(206.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenTemplate(tpl) }
                    ) {
                        Image(
                            painter = painterResource(tpl.previewRes),
                            contentDescription = tpl.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0D0F14))))
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        ) {
                            Text(tpl.aspectLabel, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                            Text(tpl.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color(0xFFE2E8F0))
                            Text(tpl.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }

        // Favorite Presets
        if (favoritePresets.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_favorite_presets),
                    actionLabel = stringResource(R.string.action_see_all),
                    onAction = onOpenAllAssets,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(favoritePresets, key = { it.id }) { preset ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onApplyPresetToLatest(preset) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(preset.accentColor.toInt()), Color(preset.accentColor.toInt()).copy(alpha = 0.5f))
                                            )
                                        )
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(preset.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text(preset.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }

        // Recently Used Assets
        item {
            SectionHeader(
                title = stringResource(R.string.home_recent_assets),
                actionLabel = stringResource(R.string.action_see_all),
                onAction = onOpenAllAssets,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
            if (assets.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenAllAssets)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Browse stickers, shapes, presets, or import your own PNGs & fonts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(assets.take(8), key = { it.id }) { asset ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(72.dp).clickable(onClick = onOpenAllAssets)
                        ) {
                            AsyncImage(
                                model = File(asset.filePath),
                                contentDescription = asset.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
