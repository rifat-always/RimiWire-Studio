package com.example.media.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.domain.model.AudioChannelState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Manages real-time microphone AudioRecord capture, optional Android 10+ AudioPlaybackCapture
 * for internal/system audio, Float32 soft-clipped mixing, per-channel gain/mute/sync controls,
 * and throttled dBFS peak metering for the Studio mixer UI.
 */
class AudioMixerEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var micJob: Job? = null
    private var sysJob: Job? = null

    private val systemAudioSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private val _channels = MutableStateFlow(
        listOf(
            AudioChannelState(
                channelId = CHANNEL_MIC,
                label = "Microphone",
                isSystemAudio = false,
                available = hasMicPermission(),
                unavailableReason = if (hasMicPermission()) null else "Grant Microphone permission to meter & record audio.",
            ),
            AudioChannelState(
                channelId = CHANNEL_SYSTEM,
                label = "System Audio",
                isSystemAudio = true,
                available = false,
                unavailableReason = if (systemAudioSupported) {
                    "Requires active screen capture consent. DRM apps & VoIP calls are blocked by Android."
                } else {
                    "Requires Android 10 (API 29) or higher."
                },
            ),
        ),
    )
    val channels: StateFlow<List<AudioChannelState>> = _channels.asStateFlow()

    @Volatile private var micGain: Float = 1f
    @Volatile private var micMuted: Boolean = false
    @Volatile private var sysGain: Float = 1f
    @Volatile private var sysMuted: Boolean = false
    @Volatile private var globalMuted: Boolean = false

    @Volatile private var latestMicPcm: FloatArray? = null
    @Volatile private var latestSysPcm: FloatArray? = null

    fun refreshMicAvailability() {
        val granted = hasMicPermission()
        _channels.update { list ->
            list.map { ch ->
                if (ch.channelId == CHANNEL_MIC) {
                    ch.copy(
                        available = granted,
                        unavailableReason = if (granted) null else "Grant Microphone permission to meter & record audio.",
                        levelNormalized = if (granted) ch.levelNormalized else 0f,
                        dbLevel = if (granted) ch.dbLevel else -60f,
                    )
                } else {
                    ch
                }
            }
        }
    }

    fun setChannelVolume(channelId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1.5f)
        if (channelId == CHANNEL_MIC) micGain = clamped else if (channelId == CHANNEL_SYSTEM) sysGain = clamped
        _channels.update { list ->
            list.map { if (it.channelId == channelId) it.copy(volume = clamped) else it }
        }
    }

    fun setChannelMuted(channelId: String, muted: Boolean) {
        if (channelId == CHANNEL_MIC) micMuted = muted else if (channelId == CHANNEL_SYSTEM) sysMuted = muted
        _channels.update { list ->
            list.map {
                if (it.channelId == channelId) {
                    it.copy(
                        muted = muted,
                        levelNormalized = if (muted) 0f else it.levelNormalized,
                        dbLevel = if (muted) -60f else it.dbLevel,
                    )
                } else {
                    it
                }
            }
        }
    }

    fun setChannelSyncOffset(channelId: String, offsetMs: Int) {
        val clamped = offsetMs.coerceIn(-200, 200)
        _channels.update { list ->
            list.map { if (it.channelId == channelId) it.copy(syncOffsetMs = clamped) else it }
        }
    }

    fun setGlobalMuted(muted: Boolean) {
        globalMuted = muted
        _channels.update { list ->
            list.map {
                it.copy(
                    muted = muted,
                    levelNormalized = if (muted) 0f else it.levelNormalized,
                    dbLevel = if (muted) -60f else it.dbLevel,
                )
            }
        }
        micMuted = muted
        sysMuted = muted
    }

    fun startMicMetering(sampleRateHz: Int = 48000) {
        refreshMicAvailability()
        if (!hasMicPermission() || micJob?.isActive == true) return
        micJob = scope.launch {
            runMicCaptureLoop(sampleRateHz)
        }
    }

    fun stopMicMetering() {
        micJob?.cancel()
        micJob = null
        latestMicPcm = null
        updateLevel(CHANNEL_MIC, -60f)
    }

    fun startSystemAudioCapture(mediaProjection: MediaProjection, sampleRateHz: Int = 48000) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !hasMicPermission()) return
        stopSystemAudioCapture()
        _channels.update { list ->
            list.map {
                if (it.channelId == CHANNEL_SYSTEM) {
                    it.copy(
                        available = true,
                        unavailableReason = "DRM apps (e.g. Netflix/Spotify) and VoIP calls remain silent by Android policy.",
                    )
                } else {
                    it
                }
            }
        }
        sysJob = scope.launch {
            runSystemCaptureLoop(mediaProjection, sampleRateHz)
        }
    }

    fun stopSystemAudioCapture() {
        sysJob?.cancel()
        sysJob = null
        latestSysPcm = null
        _channels.update { list ->
            list.map {
                if (it.channelId == CHANNEL_SYSTEM) {
                    it.copy(
                        available = false,
                        levelNormalized = 0f,
                        dbLevel = -60f,
                        unavailableReason = if (systemAudioSupported) {
                            "Requires active screen capture consent. DRM apps & VoIP calls are blocked by Android."
                        } else {
                            "Requires Android 10 (API 29) or higher."
                        },
                    )
                } else {
                    it
                }
            }
        }
    }

    /**
     * Reads the current soft-clipped mono PCM mix block as 16-bit little-endian bytes.
     * Used by the encoding pipeline when recording/streaming.
     */
    fun mixCurrentPcm16(targetSamples: Int): ByteArray {
        val mic = latestMicPcm
        val sys = latestSysPcm
        val out = ByteArray(targetSamples * 2)
        for (i in 0 until targetSamples) {
            val m = if (mic != null && !micMuted && !globalMuted && i < mic.size) mic[i] * micGain else 0f
            val s = if (sys != null && !sysMuted && !globalMuted && i < sys.size) sys[i] * sysGain else 0f
            val limited = tanh((m + s).toDouble()).toFloat()
            val pcm = (limited * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i * 2] = (pcm and 0xFF).toByte()
            out[i * 2 + 1] = ((pcm shr 8) and 0xFF).toByte()
        }
        return out
    }

    @SuppressLint("MissingPermission")
    private suspend fun runMicCaptureLoop(sampleRateHz: Int) {
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) return

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                max(minBuf * 2, 4096),
            )
        }.getOrNull() ?: return

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return
        }

        val buffer = ShortArray(1024)
        val floatBuf = FloatArray(1024)
        var lastUiPush = 0L

        try {
            record.startRecording()
            while (scope.isActive && micJob?.isActive == true) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    var sumSq = 0.0
                    val gain = if (micMuted || globalMuted) 0f else micGain
                    for (i in 0 until read) {
                        val sample = (buffer[i] / 32768f) * gain
                        floatBuf[i] = sample
                        sumSq += (sample * sample).toDouble()
                    }
                    latestMicPcm = floatBuf.copyOf(read)
                    val now = System.currentTimeMillis()
                    if (now - lastUiPush >= 40L) {
                        lastUiPush = now
                        val rms = sqrt(sumSq / read).toFloat()
                        val db = if (rms <= 0.0001f) -60f else (20f * log10(rms)).coerceIn(-60f, 0f)
                        updateLevel(CHANNEL_MIC, db)
                    }
                }
            }
        } catch (_: Exception) {
            // Safely stopped or interrupted by OS
        } finally {
            runCatching { record.stop() }
            record.release()
            updateLevel(CHANNEL_MIC, -60f)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun runSystemCaptureLoop(mediaProjection: MediaProjection, sampleRateHz: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) return

        val config = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRateHz)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val record = runCatching {
            AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(max(minBuf * 2, 4096))
                .setAudioPlaybackCaptureConfig(config)
                .build()
        }.getOrNull() ?: return

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return
        }

        val buffer = ShortArray(1024)
        val floatBuf = FloatArray(1024)
        var lastUiPush = 0L

        try {
            record.startRecording()
            while (scope.isActive && sysJob?.isActive == true) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    var peak = 0f
                    val gain = if (sysMuted || globalMuted) 0f else sysGain
                    for (i in 0 until read) {
                        val sample = (buffer[i] / 32768f) * gain
                        floatBuf[i] = sample
                        val a = abs(sample)
                        if (a > peak) peak = a
                    }
                    latestSysPcm = floatBuf.copyOf(read)
                    val now = System.currentTimeMillis()
                    if (now - lastUiPush >= 40L) {
                        lastUiPush = now
                        val db = if (peak <= 0.0001f) -60f else (20f * log10(peak)).coerceIn(-60f, 0f)
                        updateLevel(CHANNEL_SYSTEM, db)
                    }
                }
            }
        } catch (_: Exception) {
            // Safely stopped or projection revoked
        } finally {
            runCatching { record.stop() }
            record.release()
            updateLevel(CHANNEL_SYSTEM, -60f)
        }
    }

    private fun updateLevel(channelId: String, db: Float) {
        val norm = ((db + 60f) / 60f).coerceIn(0f, 1f)
        _channels.update { list ->
            list.map {
                if (it.channelId == channelId) it.copy(dbLevel = db, levelNormalized = norm) else it
            }
        }
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val CHANNEL_MIC = "mic_primary"
        const val CHANNEL_SYSTEM = "sys_playback"
    }
}
