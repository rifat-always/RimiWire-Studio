package com.example.di

import android.content.Context
import com.example.data.local.CueCastDatabase
import com.example.data.preferences.StudioPreferencesStore
import com.example.data.repository.RecordingRepository
import com.example.data.repository.SceneRepository
import com.example.data.repository.SessionLogRepository
import com.example.data.repository.StreamRepository
import com.example.data.security.StreamCredentialStore
import com.example.domain.model.LogSeverity
import com.example.media.engine.AudioMixerEngine
import com.example.media.engine.BroadcastEngineController
import com.example.media.engine.DeviceCapabilityProbe
import com.example.media.engine.RtmpStreamClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: CueCastDatabase = CueCastDatabase.create(appContext)
    val preferencesStore: StudioPreferencesStore = StudioPreferencesStore(appContext)
    val credentialStore: StreamCredentialStore = StreamCredentialStore(appContext)

    val sceneRepository: SceneRepository = SceneRepository(database.sceneDao())
    val recordingRepository: RecordingRepository = RecordingRepository(appContext, database.recordingDao())
    val streamRepository: StreamRepository = StreamRepository(database.streamProfileDao(), credentialStore)
    val sessionLogRepository: SessionLogRepository = SessionLogRepository(database.sessionLogDao())

    val capabilityProbe: DeviceCapabilityProbe = DeviceCapabilityProbe(appContext)
    val audioMixerEngine: AudioMixerEngine = AudioMixerEngine(appContext)

    val rtmpStreamClient: RtmpStreamClient = RtmpStreamClient { category, message, isError ->
        appScope.launch {
            sessionLogRepository.log(
                if (isError) LogSeverity.ERROR else LogSeverity.INFO,
                category,
                message,
            )
        }
    }

    val engineController: BroadcastEngineController = BroadcastEngineController(
        context = appContext,
        rtmpStreamClient = rtmpStreamClient,
        sessionLogRepository = sessionLogRepository,
    )
}
