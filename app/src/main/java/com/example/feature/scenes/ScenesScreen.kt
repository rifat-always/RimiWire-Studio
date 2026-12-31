package com.example.feature.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.SceneItem
import com.example.domain.model.TransitionType
import com.example.feature.studio.StudioViewModel
import com.example.feature.studio.parseHexColor
import com.example.feature.studio.resolveSceneDrawable
import com.example.ui.components.BroadcastCard
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.theme.studioColors

@Composable
fun ScenesScreen(
    viewModel: StudioViewModel,
    isWideLayout: Boolean,
    onJumpToStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val studio = MaterialTheme.studioColors
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val activeCollectionId by viewModel.activeCollectionId.collectAsStateWithLifecycle()
    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val activeScene by viewModel.activeScene.collectAsStateWithLifecycle()
    val sourceCounts by viewModel.sourceCounts.collectAsStateWithLifecycle()

    var showCollectionMenu by remember { mutableStateOf(false) }
    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var showNewSceneDialog by remember { mutableStateOf(false) }
    var renamingScene by remember { mutableStateOf<SceneItem?>(null) }

    val activeCollection = collections.find { it.id == activeCollectionId }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Scenes",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Box {
                OutlinedButton(
                    onClick = { showCollectionMenu = true },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, studio.border),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("scenes_collection_picker"),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(activeCollection?.name ?: "Collection", maxLines = 1)
                }
                DropdownMenu(
                    expanded = showCollectionMenu,
                    onDismissRequest = { showCollectionMenu = false },
                ) {
                    collections.forEach { col ->
                        DropdownMenuItem(
                            text = { Text(col.name) },
                            leadingIcon = {
                                if (col.id == activeCollectionId) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            onClick = {
                                viewModel.selectCollection(col.id)
                                showCollectionMenu = false
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("+ New Collection") },
                        onClick = {
                            showCollectionMenu = false
                            showNewCollectionDialog = true
                        },
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isWideLayout) 3 else 2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showNewSceneDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scenes_create_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Scene")
                    }
                    OutlinedButton(
                        onClick = { showNewCollectionDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, studio.border),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("scenes_new_collection_button"),
                    ) {
                        Text("New Set")
                    }
                }
            }

            if (scenes.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateView(
                        icon = Icons.Rounded.Layers,
                        title = "No scenes yet",
                        description = "Create a scene to organize your screen capture, camera PiP, text, and brand overlays.",
                        actionLabel = "Create Scene",
                        onAction = { showNewSceneDialog = true },
                    )
                }
            } else {
                items(scenes, key = { it.id }) { scene ->
                    val isSelected = scene.id == activeScene?.id
                    val count = sourceCounts[scene.id] ?: 0
                    var menuOpen by remember { mutableStateOf(false) }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.selectScene(scene.id)
                                onJumpToStudio()
                            }
                            .testTag("scene_card_${scene.id}"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else studio.border,
                        ),
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(parseHexColor(scene.backgroundColorHex, studio.surfaceDeep)),
                            ) {
                                val resId = resolveSceneDrawable(scene.backgroundDrawable)
                                if (resId != null) {
                                    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
                                    AsyncImage(
                                        model = resId,
                                        contentDescription = "${scene.name} thumbnail",
                                        placeholder = previewPainter,
                                        error = previewPainter,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Layers,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .size(28.dp)
                                            .align(Alignment.Center),
                                    )
                                }
                                if (isSelected) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp),
                                    ) {
                                        Text(
                                            text = "ACTIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = scene.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$count sources • ${scene.transitionType.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { menuOpen = true },
                                        modifier = Modifier.testTag("scene_menu_${scene.id}"),
                                    ) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Scene options", modifier = Modifier.size(18.dp))
                                    }
                                    DropdownMenu(
                                        expanded = menuOpen,
                                        onDismissRequest = { menuOpen = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                renamingScene = scene
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Duplicate") },
                                            leadingIcon = { Icon(Icons.Rounded.FileCopy, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                viewModel.duplicateScene(scene.id)
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = studio.danger) },
                                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = studio.danger) },
                                            onClick = {
                                                menuOpen = false
                                                viewModel.deleteScene(scene.id)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            activeScene?.let { current ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    BroadcastCard {
                        SectionHeader(title = "Active Scene Transition — ${current.name}")
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TransitionType.entries.forEach { t ->
                                FilterChip(
                                    selected = current.transitionType == t,
                                    onClick = { viewModel.updateSceneTransition(current.id, t) },
                                    label = {
                                        Text(
                                            if (t.durationMs > 0) "${t.label} ${t.durationMs}ms" else t.label,
                                        )
                                    },
                                    modifier = Modifier.height(48.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewSceneDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewSceneDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create Scene") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Scene Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createScene(name.ifBlank { "Scene ${scenes.size + 1}" })
                        showNewSceneDialog = false
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewSceneDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showNewCollectionDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("New Scene Collection") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Collection Name") },
                    placeholder = { Text("e.g. Esports, Podcast") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createCollection(name.ifBlank { "Collection ${collections.size + 1}" })
                        showNewCollectionDialog = false
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollectionDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel")
                }
            },
        )
    }

    renamingScene?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingScene = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename Scene") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameScene(target.id, newName)
                        renamingScene = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.height(48.dp),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingScene = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel")
                }
            },
        )
    }
}
