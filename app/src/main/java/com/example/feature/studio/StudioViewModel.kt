package com.example.feature.studio

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.di.AppContainer
import com.example.domain.model.AudioChannelState
import com.example.domain.model.CameraLensFacing
import com.example.domain.model.DeviceCapabilities
import com.example.domain.model.LogSeverity
import com.example.domain.model.RecordingEntry
import com.example.domain.model.SceneCollection
import com.example.domain.model.SceneItem
import com.example.domain.model.SessionLogEntry
import com.example.domain.model.SourceItem
import com.example.domain.model.SourceType
import com.example.domain.model.StreamProfile
import com.example.domain.model.StudioPreferences
import com.example.domain.model.StudioSessionState
import com.example.domain.model.TextAlignmentOption
import com.example.domain.model.TransitionType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(private val container: AppContainer) : ViewModel() {

    private val _selectedCollectionId = MutableStateFlow<Long?>(null)
    private val _selectedSceneId = MutableStateFlow<Long?>(null)
    private val _capabilities = MutableStateFlow(container.capabilityProbe.probe())
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities.asStateFlow()

    val collections: StateFlow<List<SceneCollection>> = container.sceneRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeCollectionId: StateFlow<Long?> = combine(collections, _selectedCollectionId) { list, chosen ->
        chosen?.takeIf { id -> list.any { it.id == id } } ?: list.firstOrNull()?.id
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val scenes: StateFlow<List<SceneItem>> = activeCollectionId
        .flatMapLatest { id -> if (id != null) container.sceneRepository.observeScenes(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sourceCounts: StateFlow<Map<Long, Int>> = container.sceneRepository.observeSourceCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val activeScene: StateFlow<SceneItem?> = combine(scenes, _selectedSceneId) { list, chosen ->
        list.find { it.id == chosen } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeSources: StateFlow<List<SourceItem>> = activeScene
        .flatMapLatest { scene ->
            if (scene != null) container.sceneRepository.observeSources(scene.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioChannels: StateFlow<List<AudioChannelState>> = container.audioMixerEngine.channels
    val sessionState: StateFlow<StudioSessionState> = container.engineController.sessionState
    val preferences: StateFlow<StudioPreferences> = container.preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    val recordings: StateFlow<List<RecordingEntry>> = container.recordingRepository.recordingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val streamProfiles: StateFlow<List<StreamProfile>> = container.streamRepository.profilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessionLogs: StateFlow<List<SessionLogEntry>> = container.sessionLogRepository.recentLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _allMuted = MutableStateFlow(false)
    val allMuted: StateFlow<Boolean> = _allMuted.asStateFlow()

    fun refreshCapabilities() {
        _capabilities.value = container.capabilityProbe.probe()
        container.audioMixerEngine.refreshMicAvailability()
    }

    fun startMicMetering() {
        container.audioMixerEngine.startMicMetering(preferences.value.audioSampleRateHz)
    }

    fun stopMicMetering() {
        if (!sessionState.value.isRecording && !sessionState.value.isLive) {
            container.audioMixerEngine.stopMicMetering()
        }
    }

    fun selectCollection(collectionId: Long) {
        _selectedCollectionId.value = collectionId
        _selectedSceneId.value = null
    }

    fun createCollection(name: String) {
        viewModelScope.launch {
            val id = container.sceneRepository.createCollection(name)
            container.sceneRepository.createScene(id, "Main Scene", 0)
            _selectedCollectionId.value = id
            container.sessionLogRepository.log(LogSeverity.INFO, "Scenes", "Created collection \"$name\".")
        }
    }

    fun selectScene(sceneId: Long) {
        _selectedSceneId.value = sceneId
        container.engineController.selectActiveScene(sceneId)
    }

    fun createScene(name: String, transition: TransitionType = TransitionType.FADE) {
        val collectionId = activeCollectionId.value ?: return
        viewModelScope.launch {
            val id = container.sceneRepository.createScene(
                collectionId = collectionId,
                name = name,
                sortOrder = scenes.value.size,
                transitionType = transition,
            )
            _selectedSceneId.value = id
            container.sessionLogRepository.log(LogSeverity.INFO, "Scenes", "Created scene \"$name\".")
        }
    }

    fun renameScene(sceneId: Long, newName: String) {
        viewModelScope.launch { container.sceneRepository.renameScene(sceneId, newName) }
    }

    fun updateSceneTransition(sceneId: Long, transition: TransitionType) {
        viewModelScope.launch { container.sceneRepository.updateSceneTransition(sceneId, transition) }
    }

    fun updateSceneBackground(sceneId: Long, colorHex: String, drawableName: String? = null) {
        viewModelScope.launch { container.sceneRepository.updateSceneBackground(sceneId, colorHex, drawableName) }
    }

    fun duplicateScene(sceneId: Long) {
        viewModelScope.launch {
            val newId = container.sceneRepository.duplicateScene(sceneId, scenes.value.size)
            if (newId != null) _selectedSceneId.value = newId
        }
    }

    fun deleteScene(sceneId: Long) {
        viewModelScope.launch {
            if (scenes.value.size <= 1) {
                container.engineController.reportError("At least one scene must remain in the collection.")
                return@launch
            }
            container.sceneRepository.deleteScene(sceneId)
            if (_selectedSceneId.value == sceneId) _selectedSceneId.value = null
        }
    }

    fun addSource(
        type: SourceType,
        label: String,
        mediaUri: String? = null,
        textContent: String? = null,
        lensFacing: CameraLensFacing = CameraLensFacing.FRONT,
    ) {
        val scene = activeScene.value ?: return
        val nextZ = (activeSources.value.maxOfOrNull { it.zIndex } ?: -1) + 1
        val (w, h, px, py) = when (type) {
            SourceType.SCREEN_CAPTURE, SourceType.BACKGROUND -> arrayOf(1f, 1f, 0f, 0f)
            SourceType.CAMERA -> arrayOf(0.28f, 0.34f, 0.68f, 0.60f)
            SourceType.LOGO -> arrayOf(0.18f, 0.18f, 0.04f, 0.05f)
            SourceType.TEXT -> arrayOf(0.55f, 0.16f, 0.22f, 0.12f)
            SourceType.IMAGE, SourceType.VIDEO -> arrayOf(0.42f, 0.36f, 0.29f, 0.32f)
            SourceType.MICROPHONE -> arrayOf(0.25f, 0.12f, 0.04f, 0.82f)
        }
        viewModelScope.launch {
            container.sceneRepository.addSource(
                SourceItem(
                    id = 0,
                    sceneId = scene.id,
                    type = type,
                    label = label.ifBlank { type.displayName },
                    visible = true,
                    zIndex = nextZ,
                    posX = px,
                    posY = py,
                    widthFraction = w,
                    heightFraction = h,
                    mediaUri = mediaUri,
                    textContent = textContent ?: if (type == SourceType.TEXT) "LIVE TEXT" else null,
                    lensFacing = lensFacing,
                ),
            )
            container.sessionLogRepository.log(LogSeverity.INFO, "Sources", "Added ${type.displayName} to ${scene.name}.")
        }
    }

    fun updateSource(source: SourceItem) {
        viewModelScope.launch { container.sceneRepository.updateSource(source) }
    }

    fun toggleSourceVisibility(source: SourceItem) {
        updateSource(source.copy(visible = !source.visible))
    }

    fun moveSourceLayer(source: SourceItem, moveUp: Boolean) {
        val current = activeSources.value.toMutableList()
        val idx = current.indexOfFirst { it.id == source.id }
        if (idx < 0) return
        val targetIdx = if (moveUp) idx + 1 else idx - 1
        if (targetIdx !in current.indices) return
        val item = current.removeAt(idx)
        current.add(targetIdx, item)
        viewModelScope.launch { container.sceneRepository.reorderSources(current) }
    }

    fun deleteSource(sourceId: Long) {
        viewModelScope.launch { container.sceneRepository.deleteSource(sourceId) }
    }

    fun updateSourceTransform(sourceId: Long, posX: Float, posY: Float, width: Float, height: Float) {
        val item = activeSources.value.find { it.id == sourceId } ?: return
        if (item.locked) return
        updateSource(
            item.copy(
                posX = posX.coerceIn(0f, (1f - width).coerceAtLeast(0f)),
                posY = posY.coerceIn(0f, (1f - height).coerceAtLeast(0f)),
                widthFraction = width.coerceIn(0.10f, 1f),
                heightFraction = height.coerceIn(0.08f, 1f),
            ),
        )
    }

    fun updateSourceTextStyle(
        source: SourceItem,
        text: String,
        colorHex: String,
        sizeSp: Float,
        align: TextAlignmentOption,
    ) {
        updateSource(
            source.copy(
                textContent = text,
                textColorHex = colorHex,
                textSizeSp = sizeSp.coerceIn(10f, 44f),
                textAlign = align,
            ),
        )
    }

    fun setChannelVolume(channelId: String, volume: Float) =
        container.audioMixerEngine.setChannelVolume(channelId, volume)

    fun setChannelMuted(channelId: String, muted: Boolean) =
        container.audioMixerEngine.setChannelMuted(channelId, muted)

    fun setChannelSyncOffset(channelId: String, offsetMs: Int) =
        container.audioMixerEngine.setChannelSyncOffset(channelId, offsetMs)

    fun toggleMuteAll() {
        val next = !_allMuted.value
        _allMuted.value = next
        container.audioMixerEngine.setGlobalMuted(next)
    }

    fun startRecordingWithProjection(resultCode: Int, data: Intent, alsoStream: Boolean) {
        val prefs = preferences.value
        if (alsoStream) {
            prepareAndConnectRtmp(prefs)
        }
        container.engineController.startScreenRecordingService(
            resultCode = resultCode,
            dataIntent = data,
            preferences = prefs,
            enableStream = alsoStream,
        )
    }

    private fun prepareAndConnectRtmp(prefs: StudioPreferences) {
        val activeProfile = streamProfiles.value.find { it.isActive } ?: streamProfiles.value.firstOrNull()
        if (activeProfile == null) {
            container.engineController.reportError("No RTMP stream profile configured. Add one in the Streams tab.")
            return
        }
        viewModelScope.launch {
            val key = container.streamRepository.getDecryptedKey(activeProfile.id)
            if (key.isNullOrBlank()) {
                container.engineController.reportError("Missing stream key for \"${activeProfile.name}\".")
                return@launch
            }
            container.rtmpStreamClient.start(
                baseRtmpUrl = activeProfile.rtmpUrl,
                streamKey = key,
                width = prefs.resolution.width,
                height = prefs.resolution.height,
                fps = activeProfile.fps,
                bitrateKbps = activeProfile.bitrateKbps,
                sampleRateHz = prefs.audioSampleRateHz,
                isStereo = false,
                autoReconnect = activeProfile.autoReconnect && prefs.autoReconnectEnabled,
                maxReconnectAttempts = prefs.maxReconnectAttempts,
            )
        }
    }

    fun togglePauseOrBrb() {
        val state = sessionState.value
        if (state.isRecording) {
            container.engineController.togglePauseRecording()
        } else if (state.isLive) {
            container.engineController.toggleHoldBrb()
        }
    }

    fun stopBroadcastSession() = container.engineController.stopBroadcastSession()

    fun clearError() = container.engineController.clearError()

    fun toggleSafeAreas() {
        viewModelScope.launch {
            container.preferencesStore.update { it.copy(showSafeAreas = !it.showSafeAreas) }
        }
    }

    fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        viewModelScope.launch { container.preferencesStore.update(transform) }
    }

    fun resetPreferences() {
        viewModelScope.launch {
            container.preferencesStore.resetDefaults()
            container.sessionLogRepository.log(LogSeverity.INFO, "Settings", "Studio preferences reset to defaults.")
        }
    }

    fun renameRecording(id: Long, title: String) {
        viewModelScope.launch { container.recordingRepository.rename(id, title) }
    }

    fun deleteRecording(entry: RecordingEntry) {
        viewModelScope.launch {
            container.recordingRepository.delete(entry)
            container.sessionLogRepository.log(LogSeverity.INFO, "Recordings", "Deleted \"${entry.title}\".")
        }
    }

    fun saveStreamProfile(
        id: Long?,
        name: String,
        platformLabel: String,
        rtmpUrl: String,
        streamKeyPlain: String?,
        bitrateKbps: Int,
        fps: Int,
        autoReconnect: Boolean,
        setActive: Boolean,
    ): String? {
        val urlErr = container.streamRepository.validateRtmpUrl(rtmpUrl)
        if (urlErr != null) return urlErr
        viewModelScope.launch {
            container.streamRepository.saveProfile(
                id = id,
                name = name,
                platformLabel = platformLabel,
                rtmpUrl = rtmpUrl,
                streamKeyPlain = streamKeyPlain,
                bitrateKbps = bitrateKbps,
                fps = fps,
                autoReconnect = autoReconnect,
                setActive = setActive,
            )
            container.sessionLogRepository.log(LogSeverity.INFO, "Streams", "Saved RTMP profile \"$name\" (key encrypted).")
        }
        return null
    }

    fun setActiveStreamProfile(profileId: Long) {
        viewModelScope.launch { container.streamRepository.setActive(profileId) }
    }

    fun clearStreamKey(profileId: Long) {
        viewModelScope.launch { container.streamRepository.clearKey(profileId) }
    }

    fun clearAllStreamKeys() {
        viewModelScope.launch {
            container.streamRepository.clearAllKeys()
            container.sessionLogRepository.log(LogSeverity.WARNING, "Security", "All saved RTMP stream keys cleared.")
        }
    }

    fun deleteStreamProfile(profileId: Long) {
        viewModelScope.launch { container.streamRepository.deleteProfile(profileId) }
    }

    fun clearLogs() {
        viewModelScope.launch { container.sessionLogRepository.clear() }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StudioViewModel(container) as T
                }
            }
    }
}
