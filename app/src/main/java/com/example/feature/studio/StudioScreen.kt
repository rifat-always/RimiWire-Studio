package com.example.feature.studio

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.SourceItem
import com.example.domain.model.SourceType
import com.example.domain.model.StreamState
import com.example.ui.components.AudioLevelMeter
import com.example.ui.components.BroadcastCard
import com.example.ui.components.ConfirmStopDialog
import com.example.ui.components.CueCastBrandMark
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioBadgeTone
import com.example.ui.theme.studioColors

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    isWideLayout: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val studio = MaterialTheme.studioColors

    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val activeScene by viewModel.activeScene.collectAsStateWithLifecycle()
    val sources by viewModel.activeSources.collectAsStateWithLifecycle()
    val audioChannels by viewModel.audioChannels.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val allMuted by viewModel.allMuted.collectAsStateWithLifecycle()

    var editMode by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showMixerSheet by remember { mutableStateOf(false) }
    var showAddSourceSheet by remember { mutableStateOf(false) }
    var inspectingSource by remember { mutableStateOf<SourceItem?>(null) }
    var showConfirmStop by remember { mutableStateOf(false) }
    var showNewSceneDialog by remember { mutableStateOf(false) }
    var pendingStreamStart by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val mediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasMicPermission = result[Manifest.permission.RECORD_AUDIO] ?: hasMicPermission
        viewModel.refreshCapabilities()
        if (hasMicPermission) viewModel.startMicMetering()
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        val data = activityResult.data
        if (activityResult.resultCode == Activity.RESULT_OK && data != null) {
            viewModel.startRecordingWithProjection(
                resultCode = activityResult.resultCode,
                data = data,
                alsoStream = pendingStreamStart,
            )
        }
        pendingStreamStart = false
    }

    LaunchedEffect(hasMicPermission) {
        if (hasMicPermission) viewModel.startMicMetering()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.stopMicMetering() }
    }

    BackHandler(enabled = isFullscreen) { isFullscreen = false }

    val requestCaptureLaunch = { alsoStream: Boolean ->
        pendingStreamStart = alsoStream
        val mgr = context.getSystemService(MediaProjectionManager::class.java)
        if (mgr != null) {
            projectionLauncher.launch(mgr.createScreenCaptureIntent())
        }
    }

    val statusBadge = when {
        sessionState.isRecording && sessionState.isLive -> "LIVE • REC" to StudioBadgeTone.RECORDING
        sessionState.streamTelemetry.state == StreamState.RECONNECTING -> "RECONNECTING" to StudioBadgeTone.WARNING
        sessionState.streamTelemetry.state == StreamState.HOLD_BRB -> "HOLD • BRB" to StudioBadgeTone.WARNING
        sessionState.isLive -> "LIVE" to StudioBadgeTone.LIVE
        sessionState.isPaused -> "PAUSED" to StudioBadgeTone.WARNING
        sessionState.isRecording -> "REC" to StudioBadgeTone.RECORDING
        sessionState.streamTelemetry.state == StreamState.ERROR -> "ERROR" to StudioBadgeTone.ERROR
        else -> "STANDBY" to StudioBadgeTone.STANDBY
    }

    if (isFullscreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(studio.surfaceDeep)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            StudioPreviewCanvas(
                scene = activeScene,
                sources = sources,
                sessionState = sessionState,
                resolutionLabel = preferences.resolution.label.substringBefore(" "),
                fps = preferences.fps,
                editMode = editMode,
                showSafeAreas = preferences.showSafeAreas,
                isFullscreen = true,
                onToggleFullscreen = { isFullscreen = false },
                onSelectAndMoveSource = viewModel::updateSourceTransform,
            )
            StatusPill(
                label = statusBadge.first,
                tone = statusBadge.second,
                pulsing = sessionState.isRecording || sessionState.isLive,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
            )
        }
        return
    }

    val previewBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioPreviewCanvas(
                scene = activeScene,
                sources = sources,
                sessionState = sessionState,
                resolutionLabel = preferences.resolution.label.substringBefore(" "),
                fps = preferences.fps,
                editMode = editMode,
                showSafeAreas = preferences.showSafeAreas,
                isFullscreen = false,
                onToggleFullscreen = { isFullscreen = true },
                onSelectAndMoveSource = viewModel::updateSourceTransform,
            )

            // Transport Production Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        if (sessionState.isRecording) {
                            showConfirmStop = true
                        } else {
                            requestCaptureLaunch(false)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sessionState.isRecording) studio.danger else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (sessionState.isRecording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurface,
                    ),
                    border = if (!sessionState.isRecording) BorderStroke(1.dp, studio.border) else null,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("studio_record_button"),
                ) {
                    Icon(
                        imageVector = if (sessionState.isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = if (sessionState.isRecording) MaterialTheme.colorScheme.onError else studio.danger,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (sessionState.isRecording) "Stop Rec" else "Record",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = {
                        if (sessionState.isLive) {
                            showConfirmStop = true
                        } else {
                            requestCaptureLaunch(true)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sessionState.isLive) studio.live else MaterialTheme.colorScheme.primary,
                        contentColor = if (sessionState.isLive) studio.surfaceDeep else MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("studio_go_live_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Podcasts,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (sessionState.isLive) "End Live" else "Go Live",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FilledTonalIconButton(
                    onClick = { viewModel.togglePauseOrBrb() },
                    enabled = sessionState.isRecording || sessionState.isLive,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.testTag("studio_pause_button"),
                ) {
                    Icon(
                        imageVector = if (sessionState.isPaused || sessionState.streamTelemetry.state == StreamState.HOLD_BRB) {
                            Icons.Rounded.PlayArrow
                        } else {
                            Icons.Rounded.Pause
                        },
                        contentDescription = if (sessionState.isLive && !sessionState.isRecording) "Hold BRB" else "Pause or Resume",
                    )
                }

                FilledTonalIconButton(
                    onClick = { viewModel.toggleMuteAll() },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (allMuted) studio.dangerContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.testTag("studio_mute_all_button"),
                ) {
                    Icon(
                        imageVector = if (allMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (allMuted) "Unmute all audio" else "Mute all audio",
                        tint = if (allMuted) studio.danger else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Quick utility bar: Edit layers, Safe area, Audio Mixer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { editMode = !editMode },
                    border = BorderStroke(1.dp, if (editMode) studio.cyan else studio.border),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("studio_edit_layout_button"),
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = if (editMode) studio.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (editMode) "Done" else "Edit Canvas",
                        color = if (editMode) studio.cyan else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.toggleSafeAreas() },
                    border = BorderStroke(1.dp, if (preferences.showSafeAreas) studio.cyan else studio.border),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("studio_safe_area_button"),
                ) {
                    Icon(
                        Icons.Rounded.GridOn,
                        contentDescription = "Toggle safe-area guides",
                        tint = if (preferences.showSafeAreas) studio.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                OutlinedButton(
                    onClick = { showMixerSheet = true },
                    border = BorderStroke(1.dp, studio.border),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("studio_mixer_sheet_button"),
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = "Open full audio mixer",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    val controlsBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!sessionState.lastError.isNullOrBlank()) {
                BroadcastCard(highlightedBorder = studio.danger.copy(alpha = 0.65f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = sessionState.lastError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = studio.danger,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { viewModel.clearError() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = studio.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (!hasCameraPermission || !hasMicPermission) {
                PermissionGateCard(
                    title = "Camera & Microphone Access",
                    rationale = "Needed for live facecam preview and real-time audio mixing. Screen capture prompts separately per session.",
                    onGrantClick = {
                        val perms = buildList {
                            if (!hasCameraPermission) add(Manifest.permission.CAMERA)
                            if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        mediaPermissionsLauncher.launch(perms.toTypedArray())
                    },
                )
            }

            // Horizontal Scene Selector
            BroadcastCard {
                SectionHeader(
                    title = "Scenes",
                    trailing = {
                        TextButton(
                            onClick = { showNewSceneDialog = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("studio_new_scene_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(scenes, key = { it.id }) { sceneItem ->
                        val selected = sceneItem.id == activeScene?.id
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { viewModel.selectScene(sceneItem.id) }
                                .testTag("scene_chip_${sceneItem.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else studio.border,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(99.dp)),
                                    )
                                }
                                Text(
                                    text = sceneItem.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Compact Audio Mixer
            BroadcastCard {
                SectionHeader(
                    title = "Audio Mixer",
                    trailing = {
                        TextButton(
                            onClick = { showMixerSheet = true },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Expand")
                        }
                    },
                )
                Spacer(Modifier.height(4.dp))
                audioChannels.forEach { ch ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ch.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (ch.available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(3.dp))
                            AudioLevelMeter(
                                levelNormalized = ch.levelNormalized,
                                dbReadout = ch.dbFormatted,
                                muted = ch.muted,
                            )
                        }
                        IconButton(
                            onClick = { viewModel.setChannelMuted(ch.channelId, !ch.muted) },
                            modifier = Modifier.testTag("studio_mute_${ch.channelId}"),
                        ) {
                            Icon(
                                imageVector = if (ch.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = if (ch.muted) "Unmute ${ch.label}" else "Mute ${ch.label}",
                                tint = if (ch.muted) studio.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Source Layer Panel
            BroadcastCard {
                SectionHeader(
                    title = "Sources (${sources.size})",
                    trailing = {
                        TextButton(
                            onClick = { showAddSourceSheet = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("studio_add_source_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Source")
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                val ordered = sources.sortedByDescending { it.zIndex }
                if (ordered.isEmpty()) {
                    Text(
                        text = "No sources in this scene yet. Tap Add Source to add camera, screen, or overlays.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ordered.forEach { src ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, studio.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { inspectingSource = src },
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = sourceTypeIcon(src.type),
                                        contentDescription = null,
                                        tint = if (src.visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = src.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (src.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = src.type.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.moveSourceLayer(src, moveUp = true) },
                                        modifier = Modifier.testTag("source_up_${src.id}"),
                                    ) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move layer up", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { viewModel.moveSourceLayer(src, moveUp = false) },
                                        modifier = Modifier.testTag("source_down_${src.id}"),
                                    ) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move layer down", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleSourceVisibility(src) },
                                        modifier = Modifier.testTag("source_visibility_${src.id}"),
                                    ) {
                                        Icon(
                                            imageVector = if (src.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            contentDescription = if (src.visible) "Hide ${src.label}" else "Show ${src.label}",
                                            tint = if (src.visible) studio.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CueCastBrandMark(size = 26.dp)
                Text(
                    text = "CueCast Studio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StatusPill(
                    label = statusBadge.first,
                    tone = statusBadge.second,
                    pulsing = sessionState.isRecording || sessionState.isLive,
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("studio_settings_shortcut"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Open Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (isWideLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(modifier = Modifier.weight(1.35f)) {
                    previewBlock()
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item { controlsBlock() }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { previewBlock() }
                item { controlsBlock() }
            }
        }
    }

    if (showMixerSheet) {
        AudioMixerSheet(
            channels = audioChannels,
            capabilities = capabilities,
            monitoringEnabled = preferences.headphoneMonitoringEnabled,
            onVolumeChange = viewModel::setChannelVolume,
            onToggleMute = viewModel::setChannelMuted,
            onSyncOffsetChange = viewModel::setChannelSyncOffset,
            onToggleMonitoring = { enabled ->
                viewModel.updatePreferences { it.copy(headphoneMonitoringEnabled = enabled) }
            },
            onDismiss = { showMixerSheet = false },
        )
    }

    if (showAddSourceSheet) {
        AddSourceSheet(
            capabilities = capabilities,
            hasCameraPermission = hasCameraPermission,
            hasMicPermission = hasMicPermission,
            onAddSource = { type, label, uri ->
                viewModel.addSource(type = type, label = label, mediaUri = uri)
            },
            onDismiss = { showAddSourceSheet = false },
        )
    }

    inspectingSource?.let { src ->
        SourceInspectorSheet(
            source = src,
            onSave = viewModel::updateSource,
            onDelete = viewModel::deleteSource,
            onDismiss = { inspectingSource = null },
        )
    }

    if (showConfirmStop) {
        ConfirmStopDialog(
            title = if (sessionState.isLive) "End Broadcast Session?" else "Stop Recording?",
            message = "This will stop active capture and finalize any local MP4 recording in Movies/CueCast.",
            confirmLabel = if (sessionState.isLive) "End Live" else "Stop Rec",
            onConfirm = {
                showConfirmStop = false
                viewModel.stopBroadcastSession()
            },
            onDismiss = { showConfirmStop = false },
        )
    }

    if (showNewSceneDialog) {
        var sceneName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewSceneDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Create Scene") },
            text = {
                OutlinedTextField(
                    value = sceneName,
                    onValueChange = { sceneName = it },
                    label = { Text("Scene Name") },
                    placeholder = { Text("e.g. Reaction, BRB, Tutorial") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createScene(sceneName.ifBlank { "Scene ${scenes.size + 1}" })
                        showNewSceneDialog = false
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showNewSceneDialog = false },
                    modifier = Modifier.height(48.dp),
                ) { Text("Cancel") }
            },
        )
    }
}

fun sourceTypeIcon(type: SourceType) = when (type) {
    SourceType.SCREEN_CAPTURE -> Icons.Rounded.ScreenShare
    SourceType.CAMERA -> Icons.Rounded.CameraAlt
    SourceType.MICROPHONE -> Icons.Rounded.Mic
    SourceType.IMAGE -> Icons.Rounded.Image
    SourceType.VIDEO -> Icons.Rounded.Movie
    SourceType.TEXT -> Icons.Rounded.TextFields
    SourceType.BACKGROUND -> Icons.Rounded.Wallpaper
    SourceType.LOGO -> Icons.Rounded.Image
}
