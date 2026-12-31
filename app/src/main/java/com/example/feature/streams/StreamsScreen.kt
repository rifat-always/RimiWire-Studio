package com.example.feature.streams

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.LogSeverity
import com.example.domain.model.StreamHealth
import com.example.domain.model.StreamProfile
import com.example.feature.studio.StudioViewModel
import com.example.ui.components.BroadcastCard
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.SparklineChart
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioBadgeTone
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.studioColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StreamsScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier,
) {
    val studio = MaterialTheme.studioColors
    val profiles by viewModel.streamProfiles.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val logs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val telemetry = sessionState.streamTelemetry

    var editingProfile by remember { mutableStateOf<StreamProfile?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val healthTone = when (telemetry.health) {
        StreamHealth.STANDBY -> StudioBadgeTone.STANDBY
        StreamHealth.GOOD -> StudioBadgeTone.LIVE
        StreamHealth.FAIR -> StudioBadgeTone.WARNING
        StreamHealth.POOR -> StudioBadgeTone.ERROR
    }
    val lineColor = when (telemetry.health) {
        StreamHealth.GOOD -> studio.live
        StreamHealth.FAIR -> studio.warning
        StreamHealth.POOR -> studio.danger
        StreamHealth.STANDBY -> MaterialTheme.colorScheme.primary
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
            Text("Streams", style = MaterialTheme.typography.titleLarge)
            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("streams_add_profile_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Profile")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Stream Health & Telemetry
            item {
                BroadcastCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Stream Health", style = MaterialTheme.typography.titleSmall)
                        StatusPill(label = telemetry.health.label.uppercase(), tone = healthTone, pulsing = sessionState.isLive)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TelemetryStat("Bitrate", if (telemetry.currentBitrateKbps > 0) "${telemetry.currentBitrateKbps} kbps" else "--")
                        TelemetryStat("FPS", if (telemetry.currentFps > 0f) String.format("%.1f", telemetry.currentFps) else "--")
                        TelemetryStat("Drop", String.format("%.1f%%", telemetry.dropPercent))
                        TelemetryStat("Retry", "${telemetry.reconnectAttempt}")
                    }
                    Spacer(Modifier.height(10.dp))
                    SparklineChart(
                        values = telemetry.bitrateHistory,
                        lineColor = lineColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                    )
                    if (!telemetry.lastError.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = telemetry.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = studio.danger,
                        )
                    }
                }
            }

            // Saved RTMP Destinations
            item {
                SectionHeader(title = "RTMP / RTMPS Destinations")
            }

            if (profiles.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.Podcasts,
                        title = "No RTMP destinations configured",
                        description = "Add your YouTube, Twitch, or custom RTMP/RTMPS ingest URL and stream key to broadcast live.",
                        actionLabel = "Add RTMP Profile",
                        onAction = { showCreateDialog = true },
                    )
                }
            } else {
                items(profiles, key = { it.id }) { profile ->
                    BroadcastCard(
                        highlightedBorder = if (profile.isActive) MaterialTheme.colorScheme.primary else null,
                        modifier = Modifier.clickable { viewModel.setActiveStreamProfile(profile.id) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (profile.isActive) {
                                        StatusPill(label = "ACTIVE", tone = StudioBadgeTone.INFO)
                                    }
                                }
                                Text(
                                    text = profile.rtmpUrl,
                                    style = TelemetryTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { editingProfile = profile },
                                modifier = Modifier.testTag("edit_profile_${profile.id}"),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${profile.name}")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = if (profile.hasEncryptedKey) studio.live else studio.warning,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (profile.hasEncryptedKey) "Key encrypted (••••••••)" else "No stream key saved",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (profile.hasEncryptedKey) studio.live else studio.warning,
                                )
                            }
                            Text(
                                text = "${profile.bitrateKbps} kbps • ${profile.fps}fps",
                                style = TelemetryTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Security & OAuth honesty notice
            item {
                BroadcastCard {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = studio.live, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.msg_stream_key_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = studio.cyan, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.msg_oauth_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Session & Error Log History
            item {
                SectionHeader(
                    title = "Session & Error History",
                    trailing = {
                        if (logs.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearLogs() }, modifier = Modifier.height(48.dp)) {
                                Text("Clear")
                            }
                        }
                    },
                )
            }
            if (logs.isEmpty()) {
                item {
                    Text(
                        text = "No session events recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(logs.take(15), key = { it.id }) { entry ->
                    val timeStr = remember(entry.timestampMs) {
                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestampMs))
                    }
                    val color = when (entry.severity) {
                        LogSeverity.ERROR -> studio.danger
                        LogSeverity.WARNING -> studio.warning
                        LogSeverity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(timeStr, style = TelemetryTextStyle, color = studio.textTertiary)
                        Text("[${entry.category}]", style = TelemetryTextStyle, color = color)
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingProfile != null) {
        SecureStreamProfileDialog(
            existing = editingProfile,
            onSave = { id, name, platform, url, key, bitrate, fps, autoRec ->
                viewModel.saveStreamProfile(
                    id = id,
                    name = name,
                    platformLabel = platform,
                    rtmpUrl = url,
                    streamKeyPlain = key,
                    bitrateKbps = bitrate,
                    fps = fps,
                    autoReconnect = autoRec,
                    setActive = true,
                )
            },
            onDelete = { id -> viewModel.deleteStreamProfile(id) },
            onDismiss = {
                showCreateDialog = false
                editingProfile = null
            },
        )
    }
}

@Composable
private fun TelemetryStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = TelemetryTextStyle, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SecureStreamProfileDialog(
    existing: StreamProfile?,
    onSave: (
        id: Long?,
        name: String,
        platform: String,
        url: String,
        streamKey: String?,
        bitrateKbps: Int,
        fps: Int,
        autoReconnect: Boolean,
    ) -> String?,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    // Prevent screenshots and recents thumbnails while editing sensitive RTMP stream keys
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val presets = listOf(
        "YouTube" to "rtmps://a.rtmp.youtube.com/live2",
        "Twitch" to "rtmp://live.twitch.tv/app",
        "Custom" to "",
    )

    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var platform by remember(existing?.id) { mutableStateOf(existing?.platformLabel ?: "YouTube") }
    var rtmpUrl by remember(existing?.id) { mutableStateOf(existing?.rtmpUrl ?: presets.first().second) }
    var streamKey by remember(existing?.id) { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var bitrateKbps by remember(existing?.id) { mutableIntStateOf(existing?.bitrateKbps ?: 4500) }
    var fps by remember(existing?.id) { mutableIntStateOf(existing?.fps ?: 30) }
    var autoReconnect by remember(existing?.id) { mutableStateOf(existing?.autoReconnect ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(if (existing == null) "Add RTMP Profile" else "Edit RTMP Profile")
                if (existing != null) {
                    IconButton(onClick = {
                        onDelete(existing.id)
                        onDismiss()
                    }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete profile", tint = MaterialTheme.studioColors.danger)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (label, url) ->
                        FilterChip(
                            selected = platform == label,
                            onClick = {
                                platform = label
                                if (url.isNotEmpty()) rtmpUrl = url
                                if (name.isBlank()) name = "$label Live"
                            },
                            label = { Text(label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = rtmpUrl,
                    onValueChange = {
                        rtmpUrl = it
                        errorMsg = null
                    },
                    label = { Text("RTMP / RTMPS Server URL") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_url_input"),
                )
                OutlinedTextField(
                    value = streamKey,
                    onValueChange = { streamKey = it },
                    label = {
                        Text(
                            if (existing?.hasEncryptedKey == true) "New Stream Key (blank keeps saved)"
                            else "Stream Key (encrypted locally)",
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKey) "Hide stream key" else "Show stream key",
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_key_input"),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bitrate", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = bitrateKbps.toFloat(),
                        onValueChange = { bitrateKbps = it.toInt() },
                        valueRange = 1500f..12000f,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${bitrateKbps}k", style = TelemetryTextStyle)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { opt ->
                        FilterChip(selected = fps == opt, onClick = { fps = opt }, label = { Text("${opt}fps") })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Auto-Reconnect (Backoff)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = autoReconnect, onCheckedChange = { autoReconnect = it })
                }
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.studioColors.danger)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = onSave(
                        existing?.id,
                        name.ifBlank { "$platform Live" },
                        platform,
                        rtmpUrl,
                        streamKey.ifBlank { null },
                        bitrateKbps,
                        fps,
                        autoReconnect,
                    )
                    if (err != null) {
                        errorMsg = err
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_stream_profile_button"),
            ) { Text("Save Securely") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        },
    )
}
