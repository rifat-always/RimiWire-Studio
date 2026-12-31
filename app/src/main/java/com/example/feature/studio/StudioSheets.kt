package com.example.feature.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AudioChannelState
import com.example.domain.model.CameraLensFacing
import com.example.domain.model.DeviceCapabilities
import com.example.domain.model.SourceItem
import com.example.domain.model.SourceType
import com.example.domain.model.TextAlignmentOption
import com.example.ui.components.AudioLevelMeter
import com.example.ui.components.BroadcastCard
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.studioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioMixerSheet(
    channels: List<AudioChannelState>,
    capabilities: DeviceCapabilities,
    monitoringEnabled: Boolean,
    onVolumeChange: (String, Float) -> Unit,
    onToggleMute: (String, Boolean) -> Unit,
    onSyncOffsetChange: (String, Int) -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val studio = MaterialTheme.studioColors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Audio Mixer",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            channels.forEach { ch ->
                BroadcastCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ch.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (ch.available) "Active input" else "Unavailable",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ch.available) studio.live else studio.warning,
                            )
                        }
                        IconButton(
                            onClick = { onToggleMute(ch.channelId, !ch.muted) },
                            modifier = Modifier.testTag("mixer_mute_${ch.channelId}"),
                        ) {
                            Icon(
                                imageVector = if (ch.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = if (ch.muted) "Unmute ${ch.label}" else "Mute ${ch.label}",
                                tint = if (ch.muted) studio.danger else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    AudioLevelMeter(
                        levelNormalized = ch.levelNormalized,
                        dbReadout = ch.dbFormatted,
                        muted = ch.muted,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Gain", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(
                            value = ch.volume,
                            onValueChange = { onVolumeChange(ch.channelId, it) },
                            valueRange = 0f..1.5f,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${(ch.volume * 100).toInt()}%",
                            style = TelemetryTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.width(44.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Sync", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(
                            value = ch.syncOffsetMs.toFloat(),
                            onValueChange = { onSyncOffsetChange(ch.channelId, it.toInt()) },
                            valueRange = -200f..200f,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${ch.syncOffsetMs}ms",
                            style = TelemetryTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(52.dp),
                        )
                    }
                    if (!ch.unavailableReason.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = studio.warning, modifier = Modifier.size(14.dp))
                            Text(
                                text = ch.unavailableReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Headphone-only monitoring safeguard
            BroadcastCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = if (capabilities.isHeadsetConnected) studio.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column {
                            Text("Audio Monitoring", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (capabilities.isHeadsetConnected) {
                                    "Headset detected — safe to monitor"
                                } else {
                                    "Connect wired/BT headset to avoid feedback"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = monitoringEnabled && capabilities.isHeadsetConnected,
                        onCheckedChange = onToggleMonitoring,
                        enabled = capabilities.isHeadsetConnected,
                    )
                }
            }

            Text(
                text = stringResource(R.string.msg_system_audio_limit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSourceSheet(
    capabilities: DeviceCapabilities,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    onAddSource: (type: SourceType, label: String, mediaUri: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var pendingPickerType by remember { mutableStateOf<SourceType?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val type = pendingPickerType
        pendingPickerType = null
        if (uri != null && type != null) {
            onAddSource(type, type.displayName, uri.toString())
            onDismiss()
        }
    }

    val options = listOf(
        SourceOption(SourceType.SCREEN_CAPTURE, Icons.Rounded.ScreenShare, "Available (prompts per session)", true),
        SourceOption(
            SourceType.CAMERA,
            Icons.Rounded.CameraAlt,
            when {
                !capabilities.hasCamera -> "No camera hardware"
                !hasCameraPermission -> "Camera permission needed"
                else -> "Front / Rear PiP ready"
            },
            capabilities.hasCamera,
        ),
        SourceOption(
            SourceType.MICROPHONE,
            Icons.Rounded.Mic,
            when {
                !capabilities.hasMicrophone -> "No mic hardware"
                !hasMicPermission -> "Mic permission needed"
                else -> "Audio input overlay badge"
            },
            capabilities.hasMicrophone,
        ),
        SourceOption(SourceType.IMAGE, Icons.Rounded.Image, "Pick photo or PNG (Photo Picker)", true),
        SourceOption(SourceType.LOGO, Icons.Rounded.Badge, "Pick transparent PNG watermark", true),
        SourceOption(SourceType.VIDEO, Icons.Rounded.Movie, "Pick clip (Photo Picker)", true),
        SourceOption(SourceType.TEXT, Icons.Rounded.TextFields, "Custom title, lower-third or label", true),
        SourceOption(SourceType.BACKGROUND, Icons.Rounded.Wallpaper, "Solid slate or custom backdrop", true),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Add Source", style = MaterialTheme.typography.titleLarge)
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(options, key = { it.type.name }) { opt ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = opt.available) {
                                when (opt.type) {
                                    SourceType.IMAGE, SourceType.LOGO, SourceType.BACKGROUND -> {
                                        pendingPickerType = opt.type
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    }
                                    SourceType.VIDEO -> {
                                        pendingPickerType = opt.type
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                        )
                                    }
                                    else -> {
                                        onAddSource(opt.type, opt.type.displayName, null)
                                        onDismiss()
                                    }
                                }
                            }
                            .testTag("add_source_${opt.type.name.lowercase()}"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.studioColors.border),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = opt.icon,
                                contentDescription = null,
                                tint = if (opt.available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = opt.type.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = opt.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class SourceOption(
    val type: SourceType,
    val icon: ImageVector,
    val subtitle: String,
    val available: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceInspectorSheet(
    source: SourceItem,
    onSave: (SourceItem) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var label by remember(source.id) { mutableStateOf(source.label) }
    var textContent by remember(source.id) { mutableStateOf(source.textContent ?: "") }
    var textSize by remember(source.id) { mutableFloatStateOf(source.textSizeSp) }
    var textColorHex by remember(source.id) { mutableStateOf(source.textColorHex) }
    var textAlign by remember(source.id) { mutableStateOf(source.textAlign) }
    var opacity by remember(source.id) { mutableFloatStateOf(source.opacity) }
    var widthFrac by remember(source.id) { mutableFloatStateOf(source.widthFraction) }
    var heightFrac by remember(source.id) { mutableFloatStateOf(source.heightFraction) }
    var lens by remember(source.id) { mutableStateOf(source.lensFacing) }
    var locked by remember(source.id) { mutableStateOf(source.locked) }

    val colorSwatches = listOf("#F5F7FA", "#7C5CFC", "#29B6F6", "#22C55E", "#F59E0B", "#EF4444")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = source.type.displayName,
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(
                    onClick = {
                        onDelete(source.id)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("delete_source_button"),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete source", tint = MaterialTheme.studioColors.danger)
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Source Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (source.type == SourceType.TEXT) {
                OutlinedTextField(
                    value = textContent,
                    onValueChange = { textContent = it },
                    label = { Text("Overlay Text") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Color", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    colorSwatches.forEach { hex ->
                        val c = parseHexColor(hex, Color.White)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .clickable { textColorHex = hex },
                        ) {
                            if (textColorHex.equals(hex, ignoreCase = true)) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .align(Alignment.Center),
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextAlignmentOption.entries.forEach { option ->
                        FilterChip(
                            selected = textAlign == option,
                            onClick = { textAlign = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Size", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(value = textSize, onValueChange = { textSize = it }, valueRange = 12f..36f, modifier = Modifier.weight(1f))
                    Text("${textSize.toInt()}sp", style = TelemetryTextStyle)
                }
            }

            if (source.type == SourceType.CAMERA) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CameraLensFacing.entries.forEach { option ->
                        FilterChip(
                            selected = lens == option,
                            onClick = { lens = option },
                            label = { Text(option.label) },
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Width", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(value = widthFrac, onValueChange = { widthFrac = it }, valueRange = 0.12f..1f, modifier = Modifier.weight(1f))
                Text("${(widthFrac * 100).toInt()}%", style = TelemetryTextStyle)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Height", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(value = heightFrac, onValueChange = { heightFrac = it }, valueRange = 0.10f..1f, modifier = Modifier.weight(1f))
                Text("${(heightFrac * 100).toInt()}%", style = TelemetryTextStyle)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Opacity", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.15f..1f, modifier = Modifier.weight(1f))
                Text("${(opacity * 100).toInt()}%", style = TelemetryTextStyle)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Lock Layer Position", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = locked, onCheckedChange = { locked = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            source.copy(
                                label = label.trim().ifEmpty { source.type.displayName },
                                textContent = if (source.type == SourceType.TEXT) textContent else source.textContent,
                                textSizeSp = textSize,
                                textColorHex = textColorHex,
                                textAlign = textAlign,
                                opacity = opacity,
                                widthFraction = widthFrac,
                                heightFraction = heightFrac,
                                lensFacing = lens,
                                locked = locked,
                                posX = source.posX.coerceIn(0f, (1f - widthFrac).coerceAtLeast(0f)),
                                posY = source.posY.coerceIn(0f, (1f - heightFrac).coerceAtLeast(0f)),
                            ),
                        )
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("save_source_button"),
                ) {
                    Text("Save Layer", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
