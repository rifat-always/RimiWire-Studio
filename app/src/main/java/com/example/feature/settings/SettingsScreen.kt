package com.example.feature.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.VideoResolutionPreset
import com.example.domain.model.formatFileSize
import com.example.feature.studio.StudioViewModel
import com.example.ui.components.BroadcastCard
import com.example.ui.components.ConfirmStopDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioBadgeTone
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.studioColors

@Composable
fun SettingsScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val studio = MaterialTheme.studioColors
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val caps by viewModel.capabilities.collectAsStateWithLifecycle()

    var showResetConfirm by remember { mutableStateOf(false) }
    var showClearKeysConfirm by remember { mutableStateOf(false) }

    val treePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            val label = uri.lastPathSegment?.substringAfterLast(":") ?: "Custom Folder"
            viewModel.updatePreferences { it.copy(saveTreeUri = uri.toString(), saveFolderLabel = label) }
        }
    }

    val hasCameraPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val hasMicPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val canOverlay = Settings.canDrawOverlays(context)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Settings", style = MaterialTheme.typography.titleLarge)
            IconButton(
                onClick = { viewModel.refreshCapabilities() },
                modifier = Modifier.testTag("settings_refresh_caps_button"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh device capabilities")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Video Encoding Settings
            item {
                BroadcastCard {
                    SectionHeader(title = "Video Encoding")
                    Spacer(Modifier.height(8.dp))
                    Text("Output Resolution", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoResolutionPreset.entries.forEach { preset ->
                            val supported = preset in caps.supportedResolutions
                            FilterChip(
                                selected = prefs.resolution == preset,
                                enabled = supported,
                                onClick = {
                                    viewModel.updatePreferences {
                                        it.copy(
                                            resolution = preset,
                                            videoBitrateKbps = preset.recommendedBitrateKbps,
                                        )
                                    }
                                },
                                label = { Text(preset.label.substringBefore(" ")) },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Frame Rate (FPS)", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(24, 30, 60).forEach { fps ->
                            FilterChip(
                                selected = prefs.fps == fps,
                                enabled = fps in caps.supportedFps,
                                onClick = { viewModel.updatePreferences { it.copy(fps = fps) } },
                                label = { Text("${fps}fps") },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Video Bitrate", style = MaterialTheme.typography.labelMedium)
                        Text("${prefs.videoBitrateKbps} kbps", style = TelemetryTextStyle, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = prefs.videoBitrateKbps.toFloat(),
                        onValueChange = { kbps -> viewModel.updatePreferences { it.copy(videoBitrateKbps = kbps.toInt()) } },
                        valueRange = 1500f..16000f,
                    )
                }
            }

            // Audio Settings
            item {
                BroadcastCard {
                    SectionHeader(title = "Audio Quality")
                    Spacer(Modifier.height(8.dp))
                    Text("Sample Rate", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(44100, 48000).forEach { sr ->
                            FilterChip(
                                selected = prefs.audioSampleRateHz == sr,
                                onClick = { viewModel.updatePreferences { it.copy(audioSampleRateHz = sr) } },
                                label = { Text(if (sr == 48000) "48 kHz" else "44.1 kHz") },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("AAC Bitrate", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(96, 128, 192).forEach { br ->
                            FilterChip(
                                selected = prefs.audioBitrateKbps == br,
                                onClick = { viewModel.updatePreferences { it.copy(audioBitrateKbps = br) } },
                                label = { Text("${br}k") },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                }
            }

            // Storage & Recording Preferences
            item {
                BroadcastCard {
                    SectionHeader(title = "Storage & Controls")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Save Location", style = MaterialTheme.typography.titleSmall)
                            Text(prefs.saveFolderLabel, style = TelemetryTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(
                            onClick = { treePicker.launch(null) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Choose")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "Keep Screen Awake in Studio",
                        subtitle = "Prevents display sleep while broadcasting",
                        checked = prefs.keepScreenAwake,
                        onCheckedChange = { v -> viewModel.updatePreferences { it.copy(keepScreenAwake = v) } },
                    )
                    Spacer(Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = "Optional Floating Controls",
                        subtitle = stringResource(R.string.msg_floating_control_note),
                        checked = prefs.floatingControlsOptIn && canOverlay,
                        onCheckedChange = { enable ->
                            if (enable && !canOverlay) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                context.startActivity(intent)
                            } else {
                                viewModel.updatePreferences { it.copy(floatingControlsOptIn = enable) }
                            }
                        },
                    )
                }
            }

            // Appearance
            item {
                BroadcastCard {
                    SectionHeader(title = "Appearance")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.updatePreferences { it.copy(themeMode = mode) } },
                                label = { Text(mode.label.substringBefore(" ")) },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = "Auto-Reconnect RTMP Streams",
                        subtitle = "Retries with exponential backoff on drop",
                        checked = prefs.autoReconnectEnabled,
                        onCheckedChange = { v -> viewModel.updatePreferences { it.copy(autoReconnectEnabled = v) } },
                    )
                }
            }

            // Hardware Capabilities & Permissions
            item {
                BroadcastCard {
                    SectionHeader(title = "Device Diagnostics & Permissions")
                    Spacer(Modifier.height(8.dp))
                    CapabilityRow("OS Version", caps.androidVersionLabel, StudioBadgeTone.INFO)
                    CapabilityRow("Camera Permission", if (hasCameraPerm) "Granted" else "Needed", if (hasCameraPerm) StudioBadgeTone.LIVE else StudioBadgeTone.WARNING)
                    CapabilityRow("Microphone Permission", if (hasMicPerm) "Granted" else "Needed", if (hasMicPerm) StudioBadgeTone.LIVE else StudioBadgeTone.WARNING)
                    CapabilityRow(
                        "System Audio (API 29+)",
                        if (caps.supportsSystemAudioCapture) "Supported" else "Unavailable",
                        if (caps.supportsSystemAudioCapture) StudioBadgeTone.LIVE else StudioBadgeTone.ERROR,
                    )
                    CapabilityRow(
                        "HW H.264 Encoder",
                        if (caps.supportsHardwareH264) "Ready" else "Software",
                        if (caps.supportsHardwareH264) StudioBadgeTone.LIVE else StudioBadgeTone.WARNING,
                    )
                    CapabilityRow(
                        "HW HEVC (H.265)",
                        if (caps.supportsHardwareHevc) "Ready" else "No HW",
                        if (caps.supportsHardwareHevc) StudioBadgeTone.INFO else StudioBadgeTone.STANDBY,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.BatteryStd, contentDescription = null, modifier = Modifier.size(16.dp), tint = studio.cyan)
                            Text(if (caps.batteryPercent >= 0) "${caps.batteryPercent}%" else "--", style = TelemetryTextStyle)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                Icons.Rounded.Thermostat,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (caps.isThermalWarning) studio.warning else studio.live,
                            )
                            Text(caps.thermalStatusLabel, style = TelemetryTextStyle)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(16.dp), tint = studio.cyan)
                            Text(formatFileSize(caps.availableStorageBytes), style = TelemetryTextStyle)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Codec: ${caps.encoderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Security & Reset
            item {
                BroadcastCard {
                    SectionHeader(title = "Security & Reset")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showClearKeysConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = studio.warning),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_clear_keys_button"),
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Keys", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = studio.danger),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_reset_button"),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset All", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showClearKeysConfirm) {
        ConfirmStopDialog(
            title = "Clear All Stream Keys?",
            message = "This permanently deletes every Tink-encrypted RTMP stream key stored on this device.",
            confirmLabel = "Clear Keys",
            onConfirm = {
                viewModel.clearAllStreamKeys()
                showClearKeysConfirm = false
            },
            onDismiss = { showClearKeysConfirm = false },
        )
    }

    if (showResetConfirm) {
        ConfirmStopDialog(
            title = "Reset Studio Settings?",
            message = "Restores resolution, FPS, bitrate, audio, theme, and overlay preferences to defaults. Scenes and recordings remain safe.",
            confirmLabel = "Reset",
            onConfirm = {
                viewModel.resetPreferences()
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false },
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CapabilityRow(label: String, value: String, tone: StudioBadgeTone) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StatusPill(label = value, tone = tone)
    }
}
