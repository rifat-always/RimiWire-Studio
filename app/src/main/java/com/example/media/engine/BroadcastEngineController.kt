package com.example.media.engine

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.repository.SessionLogRepository
import com.example.domain.model.LogSeverity
import com.example.domain.model.StreamTelemetry
import com.example.domain.model.StudioPreferences
import com.example.domain.model.StudioSessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BroadcastEngineController(
    private val context: Context,
    private val rtmpStreamClient: RtmpStreamClient,
    private val sessionLogRepository: SessionLogRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _sessionState = MutableStateFlow(StudioSessionState())
    val sessionState: StateFlow<StudioSessionState> = _sessionState.asStateFlow()

    init {
        scope.launch {
            rtmpStreamClient.telemetry.collect { telemetry: StreamTelemetry ->
                _sessionState.update { it.copy(streamTelemetry = telemetry) }
            }
        }
    }

    fun selectActiveScene(sceneId: Long) {
        _sessionState.update { it.copy(activeSceneId = sceneId) }
    }

    fun selectPreviewScene(sceneId: Long) {
        _sessionState.update { it.copy(previewSceneId = sceneId) }
    }

    fun startScreenRecordingService(
        resultCode: Int,
        dataIntent: Intent,
        preferences: StudioPreferences,
        enableStream: Boolean,
    ) {
        val intent = Intent(context, BroadcastForegroundService::class.java).apply {
            action = BroadcastForegroundService.ACTION_START_RECORDING
            putExtra(BroadcastForegroundService.EXTRA_RESULT_CODE, resultCode)
            putExtra(BroadcastForegroundService.EXTRA_DATA_INTENT, dataIntent)
            putExtra(BroadcastForegroundService.EXTRA_WIDTH, preferences.resolution.width)
            putExtra(BroadcastForegroundService.EXTRA_HEIGHT, preferences.resolution.height)
            putExtra(BroadcastForegroundService.EXTRA_FPS, preferences.fps)
            putExtra(BroadcastForegroundService.EXTRA_BITRATE_KBPS, preferences.videoBitrateKbps)
            putExtra(BroadcastForegroundService.EXTRA_SAMPLE_RATE, preferences.audioSampleRateHz)
            putExtra(BroadcastForegroundService.EXTRA_AUDIO_BITRATE_KBPS, preferences.audioBitrateKbps)
            putExtra(BroadcastForegroundService.EXTRA_PREFIX, preferences.filenamePrefix)
            putExtra(BroadcastForegroundService.EXTRA_SHOW_FLOATING, preferences.floatingControlsOptIn)
            putExtra(BroadcastForegroundService.EXTRA_ENABLE_STREAM, enableStream)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun togglePauseRecording() {
        if (!_sessionState.value.isRecording) return
        BroadcastForegroundService.sendCommand(context, BroadcastForegroundService.ACTION_PAUSE_TOGGLE)
    }

    fun stopBroadcastSession() {
        if (_sessionState.value.isRecording || _sessionState.value.isScreenCaptureActive) {
            BroadcastForegroundService.sendCommand(context, BroadcastForegroundService.ACTION_STOP_ALL)
        } else {
            rtmpStreamClient.stop()
        }
    }

    fun toggleHoldBrb() {
        val current = _sessionState.value.streamTelemetry.state
        rtmpStreamClient.setHoldBrb(current == com.example.domain.model.StreamState.LIVE)
    }

    fun onCaptureStarted(isRecording: Boolean, isLive: Boolean) {
        _sessionState.update {
            it.copy(
                isRecording = isRecording,
                isPaused = false,
                isScreenCaptureActive = true,
                recordingElapsedMs = 0L,
                streamElapsedMs = if (isLive) 0L else it.streamElapsedMs,
                lastError = null,
            )
        }
    }

    fun onCaptureStopped(savedUri: String?) {
        _sessionState.update {
            it.copy(
                isRecording = false,
                isPaused = false,
                isScreenCaptureActive = false,
                isFloatingOverlayShown = false,
                lastRecordingUri = savedUri ?: it.lastRecordingUri,
            )
        }
    }

    fun onProjectionRevoked() {
        reportError("Screen capture permission was revoked by the system.")
    }

    fun setPaused(paused: Boolean) {
        _sessionState.update { it.copy(isPaused = paused) }
    }

    fun setFloatingOverlayShown(shown: Boolean) {
        _sessionState.update { it.copy(isFloatingOverlayShown = shown) }
    }

    fun updateElapsed(elapsedMs: Long) {
        _sessionState.update { state ->
            state.copy(
                recordingElapsedMs = if (state.isRecording) elapsedMs else state.recordingElapsedMs,
                streamElapsedMs = if (state.isLive) elapsedMs else state.streamElapsedMs,
            )
        }
    }

    fun reportError(message: String) {
        _sessionState.update { it.copy(lastError = message) }
        scope.launch {
            sessionLogRepository.log(LogSeverity.ERROR, "Studio", message)
        }
    }

    fun clearError() {
        _sessionState.update { it.copy(lastError = null) }
    }
}
