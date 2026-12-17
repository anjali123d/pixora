package com.example.features.projects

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ui.ColorSwatchRow
import com.example.core.ui.EmptyStudioState
import com.example.core.ui.ProjectThumbImage
import com.example.core.ui.formatRelativeTime
import com.example.data.local.FolderEntity
import com.example.data.local.ProjectEntity

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    folders: List<FolderEntity>,
    onOpenProject: (String) -> Unit,
    onCreateNew: () -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onMoveToFolder: (String, String?) -> Unit,
    onCreateFolder: (String, Long) -> Unit,
    onDeleteFolder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("all") } // all, favorites, or folder:<id>
    var showNewFolder by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var moveTarget by remember { mutableStateOf<ProjectEntity?>(null) }

    val filtered = remember(projects, query, filterTab) {
        projects.filter { p ->
            val matchQuery = query.isBlank() || p.name.contains(query, ignoreCase = true)
            val matchTab = when {
                filterTab == "favorites" -> p.isFavorite
                filterTab.startsWith("folder:") -> p.folderId == filterTab.removePrefix("folder:")
                else -> true
            }
            matchQuery && matchTab
        }
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Projects", style = MaterialTheme.typography.headlineMedium)
                Text("${projects.size} saved locally", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row {
                IconButton(onClick = { showNewFolder = true }, modifier = Modifier.testTag("projects_new_folder")) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Create folder")
                }
                IconButton(onClick = onCreateNew, modifier = Modifier.testTag("projects_add_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = "New project")
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search projects...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(selected = filterTab == "all", onClick = { filterTab = "all" }, label = { Text("All (${projects.size})") })
            }
            item {
                FilterChip(
                    selected = filterTab == "favorites",
                    onClick = { filterTab = "favorites" },
                    label = { Text("Favorites") },
                    leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            items(folders, key = { it.id }) { folder ->
                val selected = filterTab == "folder:${folder.id}"
                FilterChip(
                    selected = selected,
                    onClick = { filterTab = "folder:${folder.id}" },
                    label = { Text(folder.name) },
                    leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color(folder.colorHex.toInt()), modifier = Modifier.size(16.dp)) },
                    trailingIcon = if (selected) {
                        {
                            IconButton(onClick = { onDeleteFolder(folder.id); filterTab = "all" }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete folder", modifier = Modifier.size(14.dp))
                            }
                        }
                    } else null
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStudioState(
                icon = Icons.Rounded.PhotoLibrary,
                title = "No projects here yet",
                subtitle = "Create a blank canvas, pick a template, or import a photo to start editing.",
                action = { Button(onClick = onCreateNew) { Text("Create Project") } },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { project ->
                    ProjectCard(
                        project = project,
                        onOpen = { onOpenProject(project.id) },
                        onToggleFav = { onToggleFavorite(project.id, !project.isFavorite) },
                        onRename = { renameTarget = project },
                        onDuplicate = { onDuplicateProject(project.id) },
                        onMove = { moveTarget = project },
                        onDelete = { onDeleteProject(project.id) }
                    )
                }
            }
        }
    }

    if (showNewFolder) {
        var folderName by remember { mutableStateOf("") }
        var folderColor by remember { mutableLongStateOf(0xFF2F6BFF) }
        AlertDialog(
            onDismissRequest = { showNewFolder = false },
            title = { Text("New Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Folder name") }, singleLine = true)
                    ColorSwatchRow(selectedColor = folderColor, onSelect = { folderColor = it })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (folderName.isNotBlank()) onCreateFolder(folderName, folderColor)
                    showNewFolder = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolder = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) onRenameProject(target.id, newName.trim())
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    moveTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { onMoveToFolder(target.id, null); moveTarget = null }, modifier = Modifier.fillMaxWidth()) {
                        Text("No Folder (Root)")
                    }
                    folders.forEach { f ->
                        TextButton(onClick = { onMoveToFolder(target.id, f.id); moveTarget = null }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color(f.colorHex.toInt()))
                            Spacer(Modifier.width(8.dp))
                            Text(f.name)
                        }
                    }
                    if (folders.isEmpty()) {
                        Text("Create a folder first using the folder icon above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moveTarget = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun ProjectCard(
    project: ProjectEntity,
    onOpen: () -> Unit,
    onToggleFav: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(0.95f)) {
                ProjectThumbImage(
                    thumbnailPath = project.thumbnailPath,
                    contentDescription = project.name,
                    modifier = Modifier.fillMaxSize()
                )
                if (project.isFavorite) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Favorite, contentDescription = "Favorite", tint = Color(0xFFF43F5E), modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuOpen = true }) {
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f), modifier = Modifier.size(30.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Project options", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (project.isFavorite) "Unfavorite" else "Favorite") },
                            leadingIcon = { Icon(if (project.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null) },
                            onClick = { menuOpen = false; onToggleFav() }
                        )
                        DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menuOpen = false; onRename() })
                        DropdownMenuItem(text = { Text("Duplicate") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menuOpen = false; onDuplicate() })
                        DropdownMenuItem(text = { Text("Move to Folder") }, leadingIcon = { Icon(Icons.Rounded.DriveFileMove, null) }, onClick = { menuOpen = false; onMove() })
                        DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(project.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    "${project.width}×${project.height} • ${formatRelativeTime(project.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
