package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SceneDao {
    @Query("SELECT * FROM scene_collections ORDER BY createdAt ASC")
    fun observeCollections(): Flow<List<SceneCollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: SceneCollectionEntity): Long

    @Query("SELECT COUNT(*) FROM scene_collections")
    suspend fun countCollections(): Int

    @Query("SELECT * FROM scenes WHERE collectionId = :collectionId ORDER BY sortOrder ASC, id ASC")
    fun observeScenes(collectionId: Long): Flow<List<SceneEntity>>

    @Query("SELECT * FROM scenes WHERE id = :sceneId LIMIT 1")
    suspend fun getSceneById(sceneId: Long): SceneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScene(scene: SceneEntity): Long

    @Update
    suspend fun updateScene(scene: SceneEntity)

    @Query("DELETE FROM scenes WHERE id = :sceneId")
    suspend fun deleteScene(sceneId: Long)

    @Query("SELECT * FROM sources WHERE sceneId = :sceneId ORDER BY zIndex ASC, id ASC")
    fun observeSourcesForScene(sceneId: Long): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources WHERE sceneId = :sceneId ORDER BY zIndex ASC, id ASC")
    suspend fun getSourcesForScene(sceneId: Long): List<SourceEntity>

    @Query("SELECT sceneId, COUNT(*) as cnt FROM sources GROUP BY sceneId")
    fun observeSourceCounts(): Flow<List<SceneSourceCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: SourceEntity): Long

    @Update
    suspend fun updateSource(source: SourceEntity)

    @Update
    suspend fun updateSources(sources: List<SourceEntity>)

    @Query("DELETE FROM sources WHERE id = :sourceId")
    suspend fun deleteSource(sourceId: Long)
}

data class SceneSourceCount(
    val sceneId: Long,
    val cnt: Int,
)

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun observeRecordings(): Flow<List<RecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecording(entry: RecordingEntity): Long

    @Query("UPDATE recordings SET title = :title WHERE id = :id")
    suspend fun renameRecording(id: Long, title: String)

    @Query("UPDATE recordings SET status = :status, durationMs = :durationMs, fileSizeBytes = :fileSizeBytes WHERE id = :id")
    suspend fun updateRecordingCompletion(id: Long, status: String, durationMs: Long, fileSizeBytes: Long)

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun deleteRecording(id: Long)
}

@Dao
interface StreamProfileDao {
    @Query("SELECT * FROM stream_profiles ORDER BY id ASC")
    fun observeProfiles(): Flow<List<StreamProfileEntity>>

    @Query("SELECT * FROM stream_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): StreamProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: StreamProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: StreamProfileEntity)

    @Query("UPDATE stream_profiles SET isActive = (id = :activeId)")
    suspend fun setActiveProfile(activeId: Long)

    @Query("DELETE FROM stream_profiles WHERE id = :id")
    suspend fun deleteProfile(id: Long)
}

@Dao
interface SessionLogDao {
    @Query("SELECT * FROM session_logs ORDER BY timestampMs DESC LIMIT 100")
    fun observeRecentLogs(): Flow<List<SessionLogEntity>>

    @Insert
    suspend fun insertLog(entry: SessionLogEntity)

    @Query("DELETE FROM session_logs")
    suspend fun clearLogs()
}
