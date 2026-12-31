package com.example.feature.recordings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.domain.model.RecordingEntry
import com.example.domain.model.RecordingStatus
import com.example.domain.model.formatDurationMs
import com.example.domain.model.formatFileSize
import com.example.feature.studio.StudioViewModel
import com.example.ui.components.BroadcastCard
import com.example.ui.components.ConfirmStopDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioBadgeTone
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.studioColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordingsScreen(
    viewModel: StudioViewModel,
    onJumpToStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val studio = MaterialTheme.studioColors
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()

    var playingEntry by remember { mutableStateOf<RecordingEntry?>(null) }
    var renamingEntry by remember { mutableStateOf<RecordingEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<RecordingEntry?>(null) }

    playingEntry?.let { entry ->
        RecordingPlayerView(
            entry = entry,
            onShare = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "video/mp4"
                    putExtra(Intent.EXTRA_STREAM, Uri.parse(entry.contentUri))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share recording"))
            },
            onBack = { playingEntry = null },
        )
        return
    }

    val usedFraction = if (capabilities.totalStorageBytes > 0L) {
        ((capabilities.totalStorageBytes - capabilities.availableStorageBytes).toFloat() /
            capabilities.totalStorageBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Recordings", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "${recordings.size} clips",
                style = TelemetryTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                BroadcastCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = studio.cyan, modifier = Modifier.size(18.dp))
                            Text("Internal Storage", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = "${formatFileSize(capabilities.availableStorageBytes)} free",
                            style = TelemetryTextStyle,
                            color = if (usedFraction > 0.9f) studio.danger else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { usedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = if (usedFraction > 0.9f) studio.danger else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Saved to Movies/CueCast via Android MediaStore",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (recordings.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.VideoLibrary,
                        title = "No recordings yet",
                        description = "Start a screen capture or composed recording from Studio. Finalized MP4 files will appear here for playback and sharing.",
                        actionLabel = "Go to Studio",
                        onAction = onJumpToStudio,
                    )
                }
            } else {
                items(recordings, key = { it.id }) { entry ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val tone = when (entry.status) {
                        RecordingStatus.COMPLETED -> StudioBadgeTone.LIVE
                        RecordingStatus.SAVING -> StudioBadgeTone.INFO
                        RecordingStatus.INTERRUPTED -> StudioBadgeTone.WARNING
                        RecordingStatus.FAILED -> StudioBadgeTone.ERROR
                    }
                    val dateLabel = remember(entry.createdAt) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entry.createdAt))
                    }

                    BroadcastCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, studio.border),
                                modifier = Modifier
                                    .width(88.dp)
                                    .aspectRatio(16f / 9f),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Movie,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = formatDurationMs(entry.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${entry.height}p • ${entry.fps}fps • ${formatFileSize(entry.fileSizeBytes)}",
                                    style = TelemetryTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatusPill(label = entry.status.name, tone = tone)
                                    Text(
                                        text = dateLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { playingEntry = entry },
                                modifier = Modifier.testTag("play_recording_${entry.id}"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play ${entry.title}")
                            }
                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.testTag("recording_menu_${entry.id}"),
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Recording options")
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            renamingEntry = entry
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share MP4") },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "video/mp4"
                                                putExtra(Intent.EXTRA_STREAM, Uri.parse(entry.contentUri))
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share recording"))
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = studio.danger) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = studio.danger) },
                                        onClick = {
                                            menuOpen = false
                                            deletingEntry = entry
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingEntry?.let { target ->
        var title by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renamingEntry = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename Recording") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameRecording(target.id, title)
                        renamingEntry = null
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingEntry = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel")
                }
            },
        )
    }

    deletingEntry?.let { target ->
        ConfirmStopDialog(
            title = "Delete Recording?",
            message = "This permanently removes \"${target.title}\" from your library and device storage.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteRecording(target)
                deletingEntry = null
            },
            onDismiss = { deletingEntry = null },
        )
    }
}

@Composable
private fun RecordingPlayerView(
    entry: RecordingEntry,
    onShare: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    val player = remember(entry.contentUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(entry.contentUri)))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.studioColors.surfaceDeep),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to recordings")
                }
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.testTag("player_share_button")) {
                Icon(Icons.Rounded.Share, contentDescription = "Share video")
            }
        }
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        )
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BroadcastCard {
                Text("Clip Technical Metadata", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Resolution: ${entry.width} × ${entry.height} @ ${entry.fps} FPS",
                    style = TelemetryTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Bitrate: ${entry.bitrateKbps} kbps • Container: ${entry.containerFormat}",
                    style = TelemetryTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Duration: ${formatDurationMs(entry.durationMs)} • Size: ${formatFileSize(entry.fileSizeBytes)}",
                    style = TelemetryTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
