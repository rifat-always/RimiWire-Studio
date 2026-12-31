package com.example.domain.model

import com.example.ui.theme.AppThemeMode

enum class SourceType(val displayName: String) {
    SCREEN_CAPTURE("Screen Capture"),
    CAMERA("Camera"),
    MICROPHONE("Microphone"),
    IMAGE("Image / PNG"),
    VIDEO("Video Clip"),
    TEXT("Text Overlay"),
    BACKGROUND("Background"),
    LOGO("Brand Logo"),
}

enum class TransitionType(val label: String, val durationMs: Int) {
    CUT("Cut", 0),
    FADE("Fade", 300),
    SLIDE("Slide", 350),
}

enum class RecordingStatus {
    SAVING,
    COMPLETED,
    INTERRUPTED,
    FAILED,
}

enum class StreamState {
    IDLE,
    CONNECTING,
    LIVE,
    RECONNECTING,
    HOLD_BRB,
    ERROR,
}

enum class StreamHealth(val label: String) {
    STANDBY("Standby"),
    GOOD("Good"),
    FAIR("Fair"),
    POOR("Poor"),
}

enum class LogSeverity {
    INFO,
    WARNING,
    ERROR,
}

enum class CameraLensFacing(val label: String) {
    FRONT("Front Camera"),
    BACK("Rear Camera"),
}

enum class VideoResolutionPreset(
    val label: String,
    val width: Int,
    val height: Int,
    val recommendedBitrateKbps: Int,
) {
    HD_720P("720p HD", 1280, 720, 3500),
    FHD_1080P("1080p Full HD", 1920, 1080, 6000),
    QHD_1440P("1440p QHD", 2560, 1440, 10000),
}

enum class TextAlignmentOption(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right"),
}

data class SceneCollection(
    val id: Long,
    val name: String,
    val createdAt: Long,
)

data class SceneItem(
    val id: Long,
    val collectionId: Long,
    val name: String,
    val sortOrder: Int,
    val backgroundColorHex: String,
    val backgroundDrawable: String? = null,
    val transitionType: TransitionType = TransitionType.FADE,
)

data class SourceItem(
    val id: Long,
    val sceneId: Long,
    val type: SourceType,
    val label: String,
    val visible: Boolean = true,
    val zIndex: Int = 0,
    val posX: Float = 0.05f,
    val posY: Float = 0.05f,
    val widthFraction: Float = 0.35f,
    val heightFraction: Float = 0.28f,
    val opacity: Float = 1f,
    val locked: Boolean = false,
    val mediaUri: String? = null,
    val textContent: String? = null,
    val textColorHex: String = "#F5F7FA",
    val textSizeSp: Float = 18f,
    val textAlign: TextAlignmentOption = TextAlignmentOption.START,
    val lensFacing: CameraLensFacing = CameraLensFacing.FRONT,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val syncOffsetMs: Int = 0,
)

data class AudioChannelState(
    val channelId: String,
    val label: String,
    val isSystemAudio: Boolean,
    val available: Boolean,
    val unavailableReason: String? = null,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val syncOffsetMs: Int = 0,
    val levelNormalized: Float = 0f,
    val dbLevel: Float = -60f,
) {
    val dbFormatted: String
        get() = if (dbLevel <= -59.5f) "-∞ dB" else "${dbLevel.toInt()} dB"
}

data class RecordingEntry(
    val id: Long,
    val title: String,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateKbps: Int,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val createdAt: Long,
    val status: RecordingStatus,
    val containerFormat: String = "MP4",
)

data class StreamProfile(
    val id: Long,
    val name: String,
    val platformLabel: String,
    val rtmpUrl: String,
    val hasEncryptedKey: Boolean,
    val bitrateKbps: Int,
    val fps: Int,
    val autoReconnect: Boolean,
    val isActive: Boolean,
)

data class SessionLogEntry(
    val id: Long,
    val timestampMs: Long,
    val severity: LogSeverity,
    val category: String,
    val message: String,
)

data class StudioPreferences(
    val resolution: VideoResolutionPreset = VideoResolutionPreset.FHD_1080P,
    val fps: Int = 30,
    val videoBitrateKbps: Int = 6000,
    val audioSampleRateHz: Int = 48000,
    val audioBitrateKbps: Int = 128,
    val saveFolderLabel: String = "Movies/CueCast",
    val saveTreeUri: String? = null,
    val filenamePrefix: String = "CueCast",
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val showSafeAreas: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val floatingControlsOptIn: Boolean = false,
    val studioDualPreviewMode: Boolean = false,
    val autoReconnectEnabled: Boolean = true,
    val maxReconnectAttempts: Int = 4,
    val preferredCamera: CameraLensFacing = CameraLensFacing.FRONT,
    val headphoneMonitoringEnabled: Boolean = false,
)

data class DeviceCapabilities(
    val androidVersionLabel: String,
    val apiLevel: Int,
    val hasCamera: Boolean,
    val hasFrontCamera: Boolean,
    val hasBackCamera: Boolean,
    val hasMicrophone: Boolean,
    val supportsSystemAudioCapture: Boolean,
    val supportsHardwareH264: Boolean,
    val supportsHardwareHevc: Boolean,
    val supportedResolutions: List<VideoResolutionPreset>,
    val supportedFps: List<Int>,
    val encoderName: String,
    val availableStorageBytes: Long,
    val totalStorageBytes: Long,
    val batteryPercent: Int,
    val thermalStatusLabel: String,
    val isThermalWarning: Boolean,
    val isHeadsetConnected: Boolean,
)

data class StreamTelemetry(
    val state: StreamState = StreamState.IDLE,
    val health: StreamHealth = StreamHealth.STANDBY,
    val currentBitrateKbps: Int = 0,
    val currentFps: Float = 0f,
    val droppedFrames: Int = 0,
    val totalFrames: Int = 0,
    val reconnectAttempt: Int = 0,
    val bitrateHistory: List<Float> = emptyList(),
    val lastError: String? = null,
) {
    val dropPercent: Float
        get() = if (totalFrames <= 0) 0f else (droppedFrames * 100f / totalFrames)
}

data class StudioSessionState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val streamElapsedMs: Long = 0L,
    val isScreenCaptureActive: Boolean = false,
    val activeSceneId: Long? = null,
    val previewSceneId: Long? = null,
    val lastRecordingUri: String? = null,
    val lastError: String? = null,
    val isFloatingOverlayShown: Boolean = false,
    val streamTelemetry: StreamTelemetry = StreamTelemetry(),
) {
    val isLive: Boolean
        get() = streamTelemetry.state == StreamState.LIVE ||
            streamTelemetry.state == StreamState.HOLD_BRB ||
            streamTelemetry.state == StreamState.RECONNECTING
}

fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format("%.1f GB", mb / 1024.0)
    } else {
        String.format("%.1f MB", mb)
    }
}
