package com.example.media.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.Settings
import android.view.Gravity
import android.view.Surface
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.CueCastApplication
import com.example.MainActivity
import com.example.R
import com.example.domain.model.LogSeverity
import com.example.domain.model.RecordingEntry
import com.example.domain.model.RecordingStatus
import com.example.domain.model.formatDurationMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Android 14+ compliant foreground service driving MediaProjection screen capture,
 * hardware MediaCodec H.264/AAC encoding, local MediaMuxer MP4 recording to MediaStore,
 * shared RTMP frame dispatch, persistent notification actions, and optional user opt-in
 * floating control pill.
 */
class BroadcastForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var inputSurface: Surface? = null
    private var muxer: MediaMuxer? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var currentOutputUri: Uri? = null
    private var currentRecordingDbId: Long? = null

    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var muxerStarted = false

    private var drainJob: Job? = null
    private var audioFeedJob: Job? = null
    private var timerJob: Job? = null

    @Volatile private var isRecordingActive = false
    @Volatile private var isStreamActive = false
    @Volatile private var isPaused = false
    @Volatile private var sessionStartMs = 0L
    @Volatile private var accumulatedPausedMs = 0L
    @Volatile private var pauseStartedMs = 0L
    @Volatile private var recordedWidth = 1280
    @Volatile private var recordedHeight = 720
    @Volatile private var recordedFps = 30
    @Volatile private var recordedBitrateKbps = 4500

    private var floatingView: LinearLayout? = null
    private var floatingTimerText: TextView? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            val app = application as CueCastApplication
            app.container.engineController.onProjectionRevoked()
            stopAllAndFinalize(RecordingStatus.INTERRUPTED)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY
        val app = application as CueCastApplication
        val controller = app.container.engineController

        when (action) {
            ACTION_START_RECORDING -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
                val dataIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_DATA_INTENT)
                }
                val width = intent.getIntExtra(EXTRA_WIDTH, 1280)
                val height = intent.getIntExtra(EXTRA_HEIGHT, 720)
                val fps = intent.getIntExtra(EXTRA_FPS, 30)
                val bitrateKbps = intent.getIntExtra(EXTRA_BITRATE_KBPS, 4500)
                val sampleRate = intent.getIntExtra(EXTRA_SAMPLE_RATE, 48000)
                val audioBitrateKbps = intent.getIntExtra(EXTRA_AUDIO_BITRATE_KBPS, 128)
                val prefix = intent.getStringExtra(EXTRA_PREFIX) ?: "CueCast"
                val showFloating = intent.getBooleanExtra(EXTRA_SHOW_FLOATING, false)
                val enableStream = intent.getBooleanExtra(EXTRA_ENABLE_STREAM, false)

                promoteToForeground(isRecording = true, isLive = enableStream, paused = false)

                if (dataIntent != null && resultCode != -1) {
                    startCaptureSession(
                        resultCode = resultCode,
                        dataIntent = dataIntent,
                        width = width,
                        height = height,
                        fps = fps,
                        bitrateKbps = bitrateKbps,
                        sampleRateHz = sampleRate,
                        audioBitrateKbps = audioBitrateKbps,
                        filenamePrefix = prefix,
                        recordToFile = true,
                        streamToRtmp = enableStream,
                        showFloating = showFloating,
                    )
                } else {
                    controller.reportError("Screen capture permission token missing. Please try again.")
                    stopSelf()
                }
            }

            ACTION_PAUSE_TOGGLE -> {
                togglePause()
            }

            ACTION_STOP_ALL -> {
                stopAllAndFinalize(RecordingStatus.COMPLETED)
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteToForeground(isRecording: Boolean, isLive: Boolean, paused: Boolean) {
        val notification = buildNotification(isRecording, isLive, paused, 0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startCaptureSession(
        resultCode: Int,
        dataIntent: Intent,
        width: Int,
        height: Int,
        fps: Int,
        bitrateKbps: Int,
        sampleRateHz: Int,
        audioBitrateKbps: Int,
        filenamePrefix: String,
        recordToFile: Boolean,
        streamToRtmp: Boolean,
        showFloating: Boolean,
    ) {
        val app = application as CueCastApplication
        val controller = app.container.engineController
        val audioEngine = app.container.audioMixerEngine

        val projMgr = getSystemService(MediaProjectionManager::class.java)
        val projection = runCatching { projMgr.getMediaProjection(resultCode, dataIntent) }.getOrNull()
        if (projection == null) {
            controller.reportError("Android denied screen capture session.")
            stopSelf()
            return
        }

        // Normalize dimensions to even numbers for H.264 encoder compatibility
        recordedWidth = (width / 2) * 2
        recordedHeight = (height / 2) * 2
        recordedFps = fps.coerceIn(15, 60)
        recordedBitrateKbps = bitrateKbps.coerceIn(800, 20000)

        mediaProjection = projection
        projection.registerCallback(projectionCallback, mainHandler)

        val encoderReady = setupEncoders(
            width = recordedWidth,
            height = recordedHeight,
            fps = recordedFps,
            bitrateKbps = recordedBitrateKbps,
            sampleRateHz = sampleRateHz,
            audioBitrateKbps = audioBitrateKbps,
        )
        if (!encoderReady) {
            controller.reportError("Unable to initialize hardware H.264/AAC encoder on this device.")
            stopAllAndFinalize(RecordingStatus.FAILED)
            return
        }

        if (recordToFile) {
            if (!setupMediaStoreMuxer(filenamePrefix)) {
                controller.reportError("Unable to create MP4 file in Movies/CueCast storage.")
                stopAllAndFinalize(RecordingStatus.FAILED)
                return
            }
        }

        val densityDpi = resources.displayMetrics.densityDpi
        virtualDisplay = projection.createVirtualDisplay(
            "CueCastVirtualDisplay",
            recordedWidth,
            recordedHeight,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            inputSurface,
            null,
            mainHandler,
        )

        audioEngine.startMicMetering(sampleRateHz)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            audioEngine.startSystemAudioCapture(projection, sampleRateHz)
        }

        isRecordingActive = recordToFile
        isStreamActive = streamToRtmp
        isPaused = false
        sessionStartMs = System.currentTimeMillis()
        accumulatedPausedMs = 0L
        pauseStartedMs = 0L

        controller.onCaptureStarted(isRecording = recordToFile, isLive = streamToRtmp)
        serviceScope.launch {
            app.container.sessionLogRepository.log(
                LogSeverity.INFO,
                "Capture",
                "Started ${recordedWidth}x$recordedHeight @ ${recordedFps}fps (${recordedBitrateKbps} kbps).",
            )
        }

        startEncoderDrainLoop(sampleRateHz)
        startTimerLoop()

        if (showFloating && Settings.canDrawOverlays(this)) {
            showFloatingBubble()
            controller.setFloatingOverlayShown(true)
        }
    }

    private fun setupEncoders(
        width: Int,
        height: Int,
        fps: Int,
        bitrateKbps: Int,
        sampleRateHz: Int,
        audioBitrateKbps: Int,
    ): Boolean {
        return runCatching {
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps * 1000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            val vCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            vCodec.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = vCodec.createInputSurface()
            vCodec.start()
            videoEncoder = vCodec

            val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRateHz, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, audioBitrateKbps * 1000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            val aCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            aCodec.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            aCodec.start()
            audioEncoder = aCodec
            true
        }.getOrDefault(false)
    }

    private fun setupMediaStoreMuxer(prefix: String): Boolean {
        return runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val title = "${prefix}_${stamp}"
            val fileName = "$title.mp4"

            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.TITLE, title)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CueCast")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            val pfd = contentResolver.openFileDescriptor(uri, "rw") ?: return false

            currentOutputUri = uri
            outputPfd = pfd
            muxer = MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            videoTrackIndex = -1
            audioTrackIndex = -1
            muxerStarted = false

            val app = application as CueCastApplication
            serviceScope.launch {
                val id = app.container.recordingRepository.insertRecording(
                    RecordingEntry(
                        id = 0,
                        title = title,
                        contentUri = uri.toString(),
                        width = recordedWidth,
                        height = recordedHeight,
                        fps = recordedFps,
                        bitrateKbps = recordedBitrateKbps,
                        durationMs = 0L,
                        fileSizeBytes = 0L,
                        createdAt = System.currentTimeMillis(),
                        status = RecordingStatus.SAVING,
                    ),
                )
                currentRecordingDbId = id
            }
            true
        }.getOrDefault(false)
    }

    private fun startEncoderDrainLoop(sampleRateHz: Int) {
        val app = application as CueCastApplication
        val audioEngine = app.container.audioMixerEngine
        val rtmpClient = app.container.rtmpStreamClient

        // Feed mixed PCM frames into AAC encoder
        audioFeedJob = serviceScope.launch {
            val samplesPerChunk = 1024
            var audioPtsUs = 0L
            val chunkDurationUs = (samplesPerChunk * 1_000_000L) / sampleRateHz
            while (isActive && (isRecordingActive || isStreamActive)) {
                val aCodec = audioEncoder ?: break
                if (!isPaused) {
                    val pcm = audioEngine.mixCurrentPcm16(samplesPerChunk)
                    val inIdx = runCatching { aCodec.dequeueInputBuffer(5000) }.getOrDefault(-1)
                    if (inIdx >= 0) {
                        val buf = aCodec.getInputBuffer(inIdx)
                        if (buf != null) {
                            buf.clear()
                            buf.put(pcm, 0, minOf(pcm.size, buf.remaining()))
                            aCodec.queueInputBuffer(inIdx, 0, pcm.size, audioPtsUs, 0)
                            audioPtsUs += chunkDurationUs
                        }
                    }
                }
                delay((chunkDurationUs / 1000L).coerceAtLeast(10L))
            }
        }

        // Drain encoded H.264 & AAC frames to MediaMuxer and/or RTMP
        drainJob = serviceScope.launch {
            val vInfo = MediaCodec.BufferInfo()
            val aInfo = MediaCodec.BufferInfo()
            while (isActive && (isRecordingActive || isStreamActive)) {
                videoEncoder?.let { vCodec ->
                    val outIdx = runCatching { vCodec.dequeueOutputBuffer(vInfo, 10_000) }.getOrDefault(-1)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val format = vCodec.outputFormat
                            muxer?.let { m ->
                                if (!muxerStarted) {
                                    videoTrackIndex = m.addTrack(format)
                                    maybeStartMuxer(m)
                                }
                            }
                            val sps = format.getByteBuffer("csd-0")
                            val pps = format.getByteBuffer("csd-1")
                            if (isStreamActive && sps != null && pps != null) {
                                rtmpClient.sendVideoConfig(sps.duplicate(), pps.duplicate())
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = vCodec.getOutputBuffer(outIdx)
                            if (encoded != null && vInfo.size > 0 && (vInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                val adjustedPts = (vInfo.presentationTimeUs - accumulatedPausedMs * 1000L).coerceAtLeast(0L)
                                if (!isPaused && isRecordingActive && muxerStarted && videoTrackIndex >= 0) {
                                    val copyInfo = MediaCodec.BufferInfo().apply {
                                        set(vInfo.offset, vInfo.size, adjustedPts, vInfo.flags)
                                    }
                                    encoded.position(vInfo.offset)
                                    encoded.limit(vInfo.offset + vInfo.size)
                                    runCatching { muxer?.writeSampleData(videoTrackIndex, encoded, copyInfo) }
                                }
                                if (isStreamActive) {
                                    encoded.position(vInfo.offset)
                                    encoded.limit(vInfo.offset + vInfo.size)
                                    rtmpClient.sendVideoFrame(encoded.duplicate(), vInfo)
                                }
                            }
                            runCatching { vCodec.releaseOutputBuffer(outIdx, false) }
                        }
                    }
                }

                audioEncoder?.let { aCodec ->
                    val outIdx = runCatching { aCodec.dequeueOutputBuffer(aInfo, 0) }.getOrDefault(-1)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            muxer?.let { m ->
                                if (!muxerStarted) {
                                    audioTrackIndex = m.addTrack(aCodec.outputFormat)
                                    maybeStartMuxer(m)
                                }
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = aCodec.getOutputBuffer(outIdx)
                            if (encoded != null && aInfo.size > 0 && (aInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                if (!isPaused && isRecordingActive && muxerStarted && audioTrackIndex >= 0) {
                                    encoded.position(aInfo.offset)
                                    encoded.limit(aInfo.offset + aInfo.size)
                                    runCatching { muxer?.writeSampleData(audioTrackIndex, encoded, aInfo) }
                                }
                                if (isStreamActive) {
                                    encoded.position(aInfo.offset)
                                    encoded.limit(aInfo.offset + aInfo.size)
                                    rtmpClient.sendAudioFrame(encoded.duplicate(), aInfo)
                                }
                            }
                            runCatching { aCodec.releaseOutputBuffer(outIdx, false) }
                        }
                    }
                }
            }
        }
    }

    private fun maybeStartMuxer(m: MediaMuxer) {
        if (!muxerStarted && videoTrackIndex >= 0 && audioTrackIndex >= 0) {
            runCatching {
                m.start()
                muxerStarted = true
            }
        }
    }

    private fun togglePause() {
        if (!isRecordingActive) return
        val now = System.currentTimeMillis()
        isPaused = !isPaused
        if (isPaused) {
            pauseStartedMs = now
        } else {
            accumulatedPausedMs += (now - pauseStartedMs).coerceAtLeast(0L)
            pauseStartedMs = 0L
        }
        val app = application as CueCastApplication
        app.container.engineController.setPaused(isPaused)
        updateNotification(currentElapsedMs())
    }

    private fun startTimerLoop() {
        val app = application as CueCastApplication
        timerJob = serviceScope.launch {
            while (isActive && (isRecordingActive || isStreamActive)) {
                val elapsed = currentElapsedMs()
                app.container.engineController.updateElapsed(elapsed)
                updateNotification(elapsed)
                mainHandler.post {
                    floatingTimerText?.text = formatDurationMs(elapsed)
                }
                delay(1000L)
            }
        }
    }

    private fun currentElapsedMs(): Long {
        if (sessionStartMs == 0L) return 0L
        val now = if (isPaused && pauseStartedMs > 0L) pauseStartedMs else System.currentTimeMillis()
        return (now - sessionStartMs - accumulatedPausedMs).coerceAtLeast(0L)
    }

    private fun stopAllAndFinalize(finalStatus: RecordingStatus) {
        val elapsedMs = currentElapsedMs()
        val wasRecording = isRecordingActive
        isRecordingActive = false
        isStreamActive = false
        isPaused = false

        drainJob?.cancel()
        audioFeedJob?.cancel()
        timerJob?.cancel()
        removeFloatingBubble()

        val app = application as CueCastApplication
        app.container.audioMixerEngine.stopSystemAudioCapture()
        app.container.rtmpStreamClient.stop()

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching {
            videoEncoder?.stop()
            videoEncoder?.release()
        }
        videoEncoder = null

        runCatching {
            audioEncoder?.stop()
            audioEncoder?.release()
        }
        audioEncoder = null

        runCatching { inputSurface?.release() }
        inputSurface = null

        if (muxerStarted) {
            runCatching { muxer?.stop() }
        }
        runCatching { muxer?.release() }
        muxer = null
        muxerStarted = false

        val fileSize = runCatching { outputPfd?.statSize ?: 0L }.getOrDefault(0L)
        runCatching { outputPfd?.close() }
        outputPfd = null

        val uri = currentOutputUri
        if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                    put(MediaStore.Video.Media.DURATION, elapsedMs)
                }
                contentResolver.update(uri, values, null, null)
            }
        }

        val dbId = currentRecordingDbId
        if (wasRecording && dbId != null) {
            serviceScope.launch {
                app.container.recordingRepository.updateCompletion(
                    id = dbId,
                    status = finalStatus,
                    durationMs = elapsedMs,
                    sizeBytes = fileSize,
                )
                app.container.sessionLogRepository.log(
                    if (finalStatus == RecordingStatus.COMPLETED) LogSeverity.INFO else LogSeverity.WARNING,
                    "Recording",
                    "Recording ${finalStatus.name.lowercase()} (${formatDurationMs(elapsedMs)}).",
                )
            }
        }

        runCatching {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        }
        mediaProjection = null

        app.container.engineController.onCaptureStopped(uri?.toString())
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun showFloatingBubble() {
        mainHandler.post {
            if (floatingView != null) return@post
            val wm = getSystemService(WindowManager::class.java) ?: return@post
            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = 24
                y = 180
            }

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#E6191D27"))
                setPadding(24, 14, 16, 14)
            }
            val timer = TextView(this).apply {
                text = "00:00"
                setTextColor(Color.parseColor("#EF4444"))
                textSize = 13f
                setPadding(0, 0, 16, 0)
            }
            floatingTimerText = timer

            val stopBtn = ImageButton(this).apply {
                setImageResource(android.R.drawable.ic_media_pause)
                setColorFilter(Color.WHITE)
                setBackgroundColor(Color.TRANSPARENT)
                contentDescription = "Pause or resume recording"
                setOnClickListener { togglePause() }
            }
            container.addView(timer)
            container.addView(stopBtn)
            runCatching {
                wm.addView(container, params)
                floatingView = container
            }
        }
    }

    private fun removeFloatingBubble() {
        mainHandler.post {
            floatingView?.let { v ->
                runCatching {
                    getSystemService(WindowManager::class.java)?.removeView(v)
                }
            }
            floatingView = null
            floatingTimerText = null
        }
    }

    private fun updateNotification(elapsedMs: Long) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(isRecordingActive, isStreamActive, isPaused, elapsedMs))
    }

    private fun buildNotification(
        isRecording: Boolean,
        isLive: Boolean,
        paused: Boolean,
        elapsedMs: Long,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BroadcastForegroundService::class.java).apply { action = ACTION_PAUSE_TOGGLE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BroadcastForegroundService::class.java).apply { action = ACTION_STOP_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when {
            isLive && isRecording -> getString(R.string.notification_title_both)
            isLive -> getString(R.string.notification_title_live)
            paused -> getString(R.string.notification_title_paused)
            else -> getString(R.string.notification_title_recording)
        }
        val contentText = "${formatDurationMs(elapsedMs)} • ${recordedWidth}x$recordedHeight @ ${recordedFps}fps"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(
                0,
                if (paused) getString(R.string.action_resume) else getString(R.string.action_pause),
                pauseIntent,
            )
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_broadcast),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_broadcast_desc)
        }
        nm.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        removeFloatingBubble()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "cuecast_broadcast_session"
        const val NOTIFICATION_ID = 4102

        const val ACTION_START_RECORDING = "com.example.action.START_RECORDING"
        const val ACTION_PAUSE_TOGGLE = "com.example.action.PAUSE_TOGGLE"
        const val ACTION_STOP_ALL = "com.example.action.STOP_ALL"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA_INTENT = "extra_data_intent"
        const val EXTRA_WIDTH = "extra_width"
        const val EXTRA_HEIGHT = "extra_height"
        const val EXTRA_FPS = "extra_fps"
        const val EXTRA_BITRATE_KBPS = "extra_bitrate_kbps"
        const val EXTRA_SAMPLE_RATE = "extra_sample_rate"
        const val EXTRA_AUDIO_BITRATE_KBPS = "extra_audio_bitrate_kbps"
        const val EXTRA_PREFIX = "extra_prefix"
        const val EXTRA_SHOW_FLOATING = "extra_show_floating"
        const val EXTRA_ENABLE_STREAM = "extra_enable_stream"

        fun sendCommand(context: Context, action: String) {
            val intent = Intent(context, BroadcastForegroundService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }
}
