package com.example.media.engine

import android.media.MediaCodec
import com.example.domain.model.StreamHealth
import com.example.domain.model.StreamState
import com.example.domain.model.StreamTelemetry
import com.pedro.common.ConnectChecker
import com.pedro.rtmp.rtmp.RtmpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.ByteBuffer

/**
 * Wraps pedroSG94 RootEncoder RtmpClient to packetize shared H.264/AAC encoded buffers
 * to custom RTMP/RTMPS ingest endpoints with exponential backoff reconnection and
 * redacted error reporting (stream keys are never logged or surfaced in error strings).
 */
class RtmpStreamClient(
    private val onEvent: (category: String, message: String, isError: Boolean) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var reconnectJob: Job? = null

    private val _telemetry = MutableStateFlow(StreamTelemetry())
    val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

    @Volatile private var activeEndpointUrl: String? = null
    @Volatile private var targetBitrateKbps: Int = 4500
    @Volatile private var autoReconnectEnabled: Boolean = true
    @Volatile private var maxRetries: Int = 4
    @Volatile private var userRequestedStop: Boolean = false

    private val connectChecker = object : ConnectChecker {
        override fun onConnectionStarted(url: String) {
            _telemetry.update { it.copy(state = StreamState.CONNECTING, lastError = null) }
            onEvent("RTMP", "Connecting to ingest server...", false)
        }

        override fun onConnectionSuccess() {
            _telemetry.update {
                it.copy(
                    state = StreamState.LIVE,
                    health = StreamHealth.GOOD,
                    reconnectAttempt = 0,
                    lastError = null,
                )
            }
            onEvent("RTMP", "Connected and streaming live.", false)
        }

        override fun onConnectionFailed(reason: String) {
            val safeReason = redactUrlSecrets(reason)
            _telemetry.update {
                it.copy(
                    state = if (autoReconnectEnabled && !userRequestedStop) StreamState.RECONNECTING else StreamState.ERROR,
                    health = StreamHealth.POOR,
                    lastError = "Connection failed: $safeReason",
                )
            }
            onEvent("RTMP", "Connection failed: $safeReason", true)
            scheduleReconnectIfAllowed()
        }

        override fun onNewBitrate(bitrate: Long) {
            val kbps = (bitrate / 1000L).toInt().coerceAtLeast(0)
            _telemetry.update { current ->
                val history = (current.bitrateHistory + kbps.toFloat()).takeLast(30)
                val ratio = if (targetBitrateKbps > 0) kbps.toFloat() / targetBitrateKbps else 1f
                val health = when {
                    current.state != StreamState.LIVE && current.state != StreamState.HOLD_BRB -> StreamHealth.STANDBY
                    ratio >= 0.72f -> StreamHealth.GOOD
                    ratio >= 0.42f -> StreamHealth.FAIR
                    else -> StreamHealth.POOR
                }
                current.copy(
                    currentBitrateKbps = kbps,
                    health = health,
                    bitrateHistory = history,
                )
            }
        }

        override fun onDisconnect() {
            if (userRequestedStop) {
                _telemetry.update {
                    StreamTelemetry(state = StreamState.IDLE, health = StreamHealth.STANDBY)
                }
                onEvent("RTMP", "Stream ended cleanly.", false)
            } else {
                _telemetry.update {
                    it.copy(
                        state = if (autoReconnectEnabled) StreamState.RECONNECTING else StreamState.ERROR,
                        health = StreamHealth.POOR,
                    )
                }
                scheduleReconnectIfAllowed()
            }
        }

        override fun onAuthError() {
            userRequestedStop = true
            _telemetry.update {
                it.copy(
                    state = StreamState.ERROR,
                    health = StreamHealth.POOR,
                    lastError = "Stream key rejected by server (Auth Error).",
                )
            }
            onEvent("RTMP", "Authentication failed — verify your stream key.", true)
        }

        override fun onAuthSuccess() {
            onEvent("RTMP", "Stream authentication accepted.", false)
        }
    }

    private val client: RtmpClient = RtmpClient(connectChecker).apply {
        setLogs(false)
    }

    fun start(
        baseRtmpUrl: String,
        streamKey: String,
        width: Int,
        height: Int,
        fps: Int,
        bitrateKbps: Int,
        sampleRateHz: Int,
        isStereo: Boolean,
        autoReconnect: Boolean,
        maxReconnectAttempts: Int,
    ) {
        reconnectJob?.cancel()
        userRequestedStop = false
        autoReconnectEnabled = autoReconnect
        maxRetries = maxReconnectAttempts.coerceIn(0, 10)
        targetBitrateKbps = bitrateKbps.coerceAtLeast(300)

        val normalizedBase = baseRtmpUrl.trim().trimEnd('/')
        val fullUrl = "$normalizedBase/${streamKey.trim()}"
        activeEndpointUrl = fullUrl

        _telemetry.value = StreamTelemetry(
            state = StreamState.CONNECTING,
            health = StreamHealth.STANDBY,
            currentFps = fps.toFloat(),
        )

        runCatching {
            client.setVideoResolution(width, height)
            client.setFps(fps)
            client.setAudioInfo(sampleRateHz, isStereo)
            client.connect(fullUrl)
        }.onFailure { err ->
            val safeMsg = redactUrlSecrets(err.message ?: "Unable to initialize RTMP socket.")
            _telemetry.update {
                it.copy(
                    state = StreamState.ERROR,
                    health = StreamHealth.POOR,
                    lastError = safeMsg,
                )
            }
            onEvent("RTMP", safeMsg, true)
        }
    }

    fun setHoldBrb(hold: Boolean) {
        _telemetry.update { current ->
            if (current.state == StreamState.LIVE && hold) {
                current.copy(state = StreamState.HOLD_BRB)
            } else if (current.state == StreamState.HOLD_BRB && !hold) {
                current.copy(state = StreamState.LIVE)
            } else {
                current
            }
        }
    }

    fun sendVideoConfig(sps: ByteBuffer, pps: ByteBuffer) {
        if (!client.isStreaming) return
        runCatching { client.setVideoInfo(sps, pps, null) }
    }

    fun sendVideoFrame(buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (!client.isStreaming) {
            _telemetry.update { it.copy(droppedFrames = it.droppedFrames + 1, totalFrames = it.totalFrames + 1) }
            return
        }
        runCatching {
            client.sendVideo(buffer, info)
            _telemetry.update { it.copy(totalFrames = it.totalFrames + 1) }
        }.onFailure {
            _telemetry.update { it.copy(droppedFrames = it.droppedFrames + 1, totalFrames = it.totalFrames + 1) }
        }
    }

    fun sendAudioFrame(buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (!client.isStreaming) return
        runCatching { client.sendAudio(buffer, info) }
    }

    fun updateMeasuredFps(fps: Float) {
        _telemetry.update { it.copy(currentFps = fps) }
    }

    fun stop() {
        userRequestedStop = true
        reconnectJob?.cancel()
        reconnectJob = null
        activeEndpointUrl = null
        runCatching { client.disconnect() }
        _telemetry.value = StreamTelemetry(state = StreamState.IDLE, health = StreamHealth.STANDBY)
    }

    private fun scheduleReconnectIfAllowed() {
        if (userRequestedStop || !autoReconnectEnabled) return
        val url = activeEndpointUrl ?: return
        val nextAttempt = _telemetry.value.reconnectAttempt + 1
        if (nextAttempt > maxRetries) {
            _telemetry.update {
                it.copy(
                    state = StreamState.ERROR,
                    health = StreamHealth.POOR,
                    lastError = "Reconnection limit reached ($maxRetries attempts).",
                )
            }
            onEvent("RTMP", "Gave up after $maxRetries reconnect attempts.", true)
            return
        }
        val backoffMs = when (nextAttempt) {
            1 -> 2_000L
            2 -> 4_000L
            3 -> 8_000L
            else -> 15_000L
        }
        _telemetry.update { it.copy(reconnectAttempt = nextAttempt, state = StreamState.RECONNECTING) }
        onEvent("RTMP", "Reconnecting in ${backoffMs / 1000}s (attempt $nextAttempt/$maxRetries)...", false)
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(backoffMs)
            if (!userRequestedStop) {
                runCatching { client.connect(url) }
            }
        }
    }

    private fun redactUrlSecrets(input: String): String {
        return input.replace(Regex("(?i)(rtmps?://[^\\s]+/)([^\\s/]{5,})"), "$1[REDACTED]")
    }
}
