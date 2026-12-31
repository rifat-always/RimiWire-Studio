package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "scene_collections")
data class SceneCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "scenes",
    foreignKeys = [
        ForeignKey(
            entity = SceneCollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("collectionId")],
)
data class SceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionId: Long,
    val name: String,
    val sortOrder: Int,
    val backgroundColorHex: String = "#0B0D12",
    val backgroundDrawable: String? = null,
    val transitionType: String = "FADE",
)

@Entity(
    tableName = "sources",
    foreignKeys = [
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["sceneId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sceneId")],
)
data class SourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sceneId: Long,
    val type: String,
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
    val textAlign: String = "START",
    val lensFacing: String = "FRONT",
    val volume: Float = 1f,
    val muted: Boolean = false,
    val syncOffsetMs: Int = 0,
)

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateKbps: Int,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "COMPLETED",
    val containerFormat: String = "MP4",
)

@Entity(tableName = "stream_profiles")
data class StreamProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val platformLabel: String,
    val rtmpUrl: String,
    val bitrateKbps: Int = 4500,
    val fps: Int = 30,
    val autoReconnect: Boolean = true,
    val isActive: Boolean = false,
)

@Entity(tableName = "session_logs")
data class SessionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val severity: String,
    val category: String,
    val message: String,
)
