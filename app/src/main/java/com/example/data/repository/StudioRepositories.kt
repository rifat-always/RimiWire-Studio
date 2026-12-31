package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.RecordingDao
import com.example.data.local.RecordingEntity
import com.example.data.local.SceneCollectionEntity
import com.example.data.local.SceneDao
import com.example.data.local.SceneEntity
import com.example.data.local.SessionLogDao
import com.example.data.local.SessionLogEntity
import com.example.data.local.SourceEntity
import com.example.data.local.StreamProfileDao
import com.example.data.local.StreamProfileEntity
import com.example.data.security.StreamCredentialStore
import com.example.domain.model.CameraLensFacing
import com.example.domain.model.LogSeverity
import com.example.domain.model.RecordingEntry
import com.example.domain.model.RecordingStatus
import com.example.domain.model.SceneCollection
import com.example.domain.model.SceneItem
import com.example.domain.model.SessionLogEntry
import com.example.domain.model.SourceItem
import com.example.domain.model.SourceType
import com.example.domain.model.StreamProfile
import com.example.domain.model.TextAlignmentOption
import com.example.domain.model.TransitionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class SceneRepository(private val sceneDao: SceneDao) {

    fun observeCollections(): Flow<List<SceneCollection>> =
        sceneDao.observeCollections().map { list ->
            list.map { SceneCollection(id = it.id, name = it.name, createdAt = it.createdAt) }
        }

    fun observeScenes(collectionId: Long): Flow<List<SceneItem>> =
        sceneDao.observeScenes(collectionId).map { list -> list.map { it.toDomain() } }

    fun observeSourceCounts(): Flow<Map<Long, Int>> =
        sceneDao.observeSourceCounts().map { list -> list.associate { it.sceneId to it.cnt } }

    fun observeSources(sceneId: Long): Flow<List<SourceItem>> =
        sceneDao.observeSourcesForScene(sceneId).map { list -> list.map { it.toDomain() } }

    suspend fun createCollection(name: String): Long =
        sceneDao.insertCollection(SceneCollectionEntity(name = name.trim().ifEmpty { "Studio Collection" }))

    suspend fun createScene(
        collectionId: Long,
        name: String,
        sortOrder: Int,
        backgroundColorHex: String = "#0B0D12",
        backgroundDrawable: String? = null,
        transitionType: TransitionType = TransitionType.FADE,
    ): Long {
        return sceneDao.insertScene(
            SceneEntity(
                collectionId = collectionId,
                name = name.trim().ifEmpty { "New Scene" },
                sortOrder = sortOrder,
                backgroundColorHex = backgroundColorHex,
                backgroundDrawable = backgroundDrawable,
                transitionType = transitionType.name,
            ),
        )
    }

    suspend fun renameScene(sceneId: Long, newName: String) {
        val existing = sceneDao.getSceneById(sceneId) ?: return
        sceneDao.updateScene(existing.copy(name = newName.trim().ifEmpty { existing.name }))
    }

    suspend fun updateSceneTransition(sceneId: Long, transition: TransitionType) {
        val existing = sceneDao.getSceneById(sceneId) ?: return
        sceneDao.updateScene(existing.copy(transitionType = transition.name))
    }

    suspend fun updateSceneBackground(sceneId: Long, colorHex: String, drawableName: String? = null) {
        val existing = sceneDao.getSceneById(sceneId) ?: return
        sceneDao.updateScene(
            existing.copy(backgroundColorHex = colorHex, backgroundDrawable = drawableName),
        )
    }

    suspend fun duplicateScene(sceneId: Long, nextOrder: Int): Long? {
        val existing = sceneDao.getSceneById(sceneId) ?: return null
        val newSceneId = sceneDao.insertScene(
            existing.copy(
                id = 0,
                name = "${existing.name} Copy",
                sortOrder = nextOrder,
            ),
        )
        val sources = sceneDao.getSourcesForScene(sceneId)
        sources.forEach { src ->
            sceneDao.insertSource(src.copy(id = 0, sceneId = newSceneId))
        }
        return newSceneId
    }

    suspend fun deleteScene(sceneId: Long) = sceneDao.deleteScene(sceneId)

    suspend fun addSource(source: SourceItem): Long = sceneDao.insertSource(source.toEntity())

    suspend fun updateSource(source: SourceItem) = sceneDao.updateSource(source.toEntity())

    suspend fun reorderSources(sources: List<SourceItem>) {
        val reindexed = sources.mapIndexed { idx, item -> item.copy(zIndex = idx).toEntity() }
        sceneDao.updateSources(reindexed)
    }

    suspend fun deleteSource(sourceId: Long) = sceneDao.deleteSource(sourceId)
}

class RecordingRepository(
    private val context: Context,
    private val recordingDao: RecordingDao,
) {
    val recordingsFlow: Flow<List<RecordingEntry>> =
        recordingDao.observeRecordings().map { list -> list.map { it.toDomain() } }

    suspend fun insertRecording(entry: RecordingEntry): Long =
        recordingDao.insertRecording(entry.toEntity())

    suspend fun updateCompletion(id: Long, status: RecordingStatus, durationMs: Long, sizeBytes: Long) =
        recordingDao.updateRecordingCompletion(id, status.name, durationMs, sizeBytes)

    suspend fun rename(id: Long, newTitle: String) =
        recordingDao.renameRecording(id, newTitle.trim().ifEmpty { "Recording" })

    suspend fun delete(entry: RecordingEntry) {
        runCatching {
            val uri = Uri.parse(entry.contentUri)
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null)
            }
        }
        recordingDao.deleteRecording(entry.id)
    }
}

class StreamRepository(
    private val profileDao: StreamProfileDao,
    private val credentialStore: StreamCredentialStore,
) {
    val profilesFlow: Flow<List<StreamProfile>> =
        combine(
            profileDao.observeProfiles(),
            credentialStore.storedProfileIdsFlow,
        ) { profiles, secretIds ->
            profiles.map { entity ->
                StreamProfile(
                    id = entity.id,
                    name = entity.name,
                    platformLabel = entity.platformLabel,
                    rtmpUrl = entity.rtmpUrl,
                    hasEncryptedKey = entity.id in secretIds,
                    bitrateKbps = entity.bitrateKbps,
                    fps = entity.fps,
                    autoReconnect = entity.autoReconnect,
                    isActive = entity.isActive,
                )
            }
        }

    suspend fun saveProfile(
        id: Long?,
        name: String,
        platformLabel: String,
        rtmpUrl: String,
        streamKeyPlain: String?,
        bitrateKbps: Int,
        fps: Int,
        autoReconnect: Boolean,
        setActive: Boolean,
    ): Long {
        val cleanUrl = rtmpUrl.trim()
        val entity = StreamProfileEntity(
            id = id ?: 0L,
            name = name.trim().ifEmpty { platformLabel },
            platformLabel = platformLabel,
            rtmpUrl = cleanUrl,
            bitrateKbps = bitrateKbps,
            fps = fps,
            autoReconnect = autoReconnect,
            isActive = setActive,
        )
        val savedId = profileDao.insertProfile(entity)
        if (streamKeyPlain != null) {
            if (streamKeyPlain.isNotBlank()) {
                credentialStore.saveStreamKey(savedId, streamKeyPlain.trim())
            }
        }
        if (setActive) {
            profileDao.setActiveProfile(savedId)
        }
        return savedId
    }

    suspend fun setActive(profileId: Long) = profileDao.setActiveProfile(profileId)

    suspend fun getDecryptedKey(profileId: Long): String? = credentialStore.getStreamKey(profileId)

    suspend fun clearKey(profileId: Long) = credentialStore.deleteStreamKey(profileId)

    suspend fun clearAllKeys() = credentialStore.clearAllKeys()

    suspend fun deleteProfile(profileId: Long) {
        credentialStore.deleteStreamKey(profileId)
        profileDao.deleteProfile(profileId)
    }

    fun validateRtmpUrl(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return "RTMP server URL is required."
        if (!trimmed.startsWith("rtmp://") && !trimmed.startsWith("rtmps://")) {
            return "URL must start with rtmp:// or rtmps://"
        }
        if (trimmed.length < 12) return "Enter a valid ingest server address."
        return null
    }
}

class SessionLogRepository(private val dao: SessionLogDao) {
    val recentLogsFlow: Flow<List<SessionLogEntry>> =
        dao.observeRecentLogs().map { list ->
            list.map {
                SessionLogEntry(
                    id = it.id,
                    timestampMs = it.timestampMs,
                    severity = LogSeverity.entries.find { s -> s.name == it.severity } ?: LogSeverity.INFO,
                    category = it.category,
                    message = it.message,
                )
            }
        }

    suspend fun log(severity: LogSeverity, category: String, message: String) {
        // Basic safeguard against accidental key leakage in logs
        val sanitized = message.replace(Regex("(?i)(rtmps?://[^\\s]+/)([^\\s/]{6,})"), "$1[REDACTED]")
        dao.insertLog(
            SessionLogEntity(
                severity = severity.name,
                category = category,
                message = sanitized,
            ),
        )
    }

    suspend fun clear() = dao.clearLogs()
}

private fun SceneEntity.toDomain() = SceneItem(
    id = id,
    collectionId = collectionId,
    name = name,
    sortOrder = sortOrder,
    backgroundColorHex = backgroundColorHex,
    backgroundDrawable = backgroundDrawable,
    transitionType = TransitionType.entries.find { it.name == transitionType } ?: TransitionType.FADE,
)

private fun SourceEntity.toDomain() = SourceItem(
    id = id,
    sceneId = sceneId,
    type = SourceType.entries.find { it.name == type } ?: SourceType.TEXT,
    label = label,
    visible = visible,
    zIndex = zIndex,
    posX = posX,
    posY = posY,
    widthFraction = widthFraction,
    heightFraction = heightFraction,
    opacity = opacity,
    locked = locked,
    mediaUri = mediaUri,
    textContent = textContent,
    textColorHex = textColorHex,
    textSizeSp = textSizeSp,
    textAlign = TextAlignmentOption.entries.find { it.name == textAlign } ?: TextAlignmentOption.START,
    lensFacing = CameraLensFacing.entries.find { it.name == lensFacing } ?: CameraLensFacing.FRONT,
    volume = volume,
    muted = muted,
    syncOffsetMs = syncOffsetMs,
)

private fun SourceItem.toEntity() = SourceEntity(
    id = id,
    sceneId = sceneId,
    type = type.name,
    label = label,
    visible = visible,
    zIndex = zIndex,
    posX = posX.coerceIn(0f, 0.95f),
    posY = posY.coerceIn(0f, 0.95f),
    widthFraction = widthFraction.coerceIn(0.08f, 1f),
    heightFraction = heightFraction.coerceIn(0.08f, 1f),
    opacity = opacity.coerceIn(0.1f, 1f),
    locked = locked,
    mediaUri = mediaUri,
    textContent = textContent,
    textColorHex = textColorHex,
    textSizeSp = textSizeSp,
    textAlign = textAlign.name,
    lensFacing = lensFacing.name,
    volume = volume.coerceIn(0f, 1.5f),
    muted = muted,
    syncOffsetMs = syncOffsetMs.coerceIn(-200, 200),
)

private fun RecordingEntity.toDomain() = RecordingEntry(
    id = id,
    title = title,
    contentUri = contentUri,
    width = width,
    height = height,
    fps = fps,
    bitrateKbps = bitrateKbps,
    durationMs = durationMs,
    fileSizeBytes = fileSizeBytes,
    createdAt = createdAt,
    status = RecordingStatus.entries.find { it.name == status } ?: RecordingStatus.COMPLETED,
    containerFormat = containerFormat,
)

private fun RecordingEntry.toEntity() = RecordingEntity(
    id = id,
    title = title,
    contentUri = contentUri,
    width = width,
    height = height,
    fps = fps,
    bitrateKbps = bitrateKbps,
    durationMs = durationMs,
    fileSizeBytes = fileSizeBytes,
    createdAt = createdAt,
    status = status.name,
    containerFormat = containerFormat,
)
