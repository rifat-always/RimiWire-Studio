package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SceneCollectionEntity::class,
        SceneEntity::class,
        SourceEntity::class,
        RecordingEntity::class,
        StreamProfileEntity::class,
        SessionLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CueCastDatabase : RoomDatabase() {
    abstract fun sceneDao(): SceneDao
    abstract fun recordingDao(): RecordingDao
    abstract fun streamProfileDao(): StreamProfileDao
    abstract fun sessionLogDao(): SessionLogDao

    companion object {
        private const val DB_NAME = "cuecast_studio.db"

        fun create(context: Context): CueCastDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                CueCastDatabase::class.java,
                DB_NAME,
            ).fallbackToDestructiveMigration(dropAllTables = false)
                .build()
        }
    }
}

/**
 * Seeds structural OBS-style starter scenes on first launch so the studio workspace
 * is immediately usable. Contains zero fake recordings and zero stream keys.
 */
suspend fun seedDefaultStudioIfEmpty(db: CueCastDatabase) {
    val sceneDao = db.sceneDao()
    if (sceneDao.countCollections() > 0) return

    val collectionId = sceneDao.insertCollection(SceneCollectionEntity(name = "Default Studio"))

    val startingId = sceneDao.insertScene(
        SceneEntity(
            collectionId = collectionId,
            name = "Starting Soon",
            sortOrder = 0,
            backgroundColorHex = "#0B0D12",
            backgroundDrawable = "img_scene_starting_soon",
            transitionType = "FADE",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = startingId,
            type = "BACKGROUND",
            label = "Studio Grid Slate",
            zIndex = 0,
            posX = 0f,
            posY = 0f,
            widthFraction = 1f,
            heightFraction = 1f,
            mediaUri = "drawable://img_scene_starting_soon",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = startingId,
            type = "TEXT",
            label = "Stream Title Banner",
            zIndex = 1,
            posX = 0.14f,
            posY = 0.36f,
            widthFraction = 0.72f,
            heightFraction = 0.24f,
            textContent = "STARTING SOON",
            textColorHex = "#F5F7FA",
            textSizeSp = 28f,
            textAlign = "CENTER",
        ),
    )

    val gameplayId = sceneDao.insertScene(
        SceneEntity(
            collectionId = collectionId,
            name = "Gameplay",
            sortOrder = 1,
            backgroundColorHex = "#0B0D12",
            transitionType = "CUT",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = gameplayId,
            type = "SCREEN_CAPTURE",
            label = "Phone Screen Capture",
            zIndex = 0,
            posX = 0f,
            posY = 0f,
            widthFraction = 1f,
            heightFraction = 1f,
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = gameplayId,
            type = "CAMERA",
            label = "Facecam PiP",
            zIndex = 1,
            posX = 0.69f,
            posY = 0.62f,
            widthFraction = 0.27f,
            heightFraction = 0.32f,
            lensFacing = "FRONT",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = gameplayId,
            type = "TEXT",
            label = "Live Label",
            visible = true,
            zIndex = 2,
            posX = 0.04f,
            posY = 0.05f,
            widthFraction = 0.28f,
            heightFraction = 0.11f,
            textContent = "CUECAST LIVE",
            textColorHex = "#F5F7FA",
            textSizeSp = 13f,
            textAlign = "START",
        ),
    )

    val facecamId = sceneDao.insertScene(
        SceneEntity(
            collectionId = collectionId,
            name = "Facecam",
            sortOrder = 2,
            backgroundColorHex = "#0B0D12",
            transitionType = "FADE",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = facecamId,
            type = "CAMERA",
            label = "Primary Camera",
            zIndex = 0,
            posX = 0f,
            posY = 0f,
            widthFraction = 1f,
            heightFraction = 1f,
            lensFacing = "FRONT",
        ),
    )

    val chattingId = sceneDao.insertScene(
        SceneEntity(
            collectionId = collectionId,
            name = "Just Chatting",
            sortOrder = 3,
            backgroundColorHex = "#12151D",
            backgroundDrawable = "img_scene_just_chatting",
            transitionType = "SLIDE",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = chattingId,
            type = "BACKGROUND",
            label = "Acoustic Studio Wall",
            zIndex = 0,
            posX = 0f,
            posY = 0f,
            widthFraction = 1f,
            heightFraction = 1f,
            mediaUri = "drawable://img_scene_just_chatting",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = chattingId,
            type = "CAMERA",
            label = "Host Camera",
            zIndex = 1,
            posX = 0.14f,
            posY = 0.12f,
            widthFraction = 0.72f,
            heightFraction = 0.76f,
            lensFacing = "FRONT",
        ),
    )

    val endingId = sceneDao.insertScene(
        SceneEntity(
            collectionId = collectionId,
            name = "Ending Screen",
            sortOrder = 4,
            backgroundColorHex = "#0B0D12",
            backgroundDrawable = "img_scene_ending_screen",
            transitionType = "FADE",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = endingId,
            type = "BACKGROUND",
            label = "Outro Rings Slate",
            zIndex = 0,
            posX = 0f,
            posY = 0f,
            widthFraction = 1f,
            heightFraction = 1f,
            mediaUri = "drawable://img_scene_ending_screen",
        ),
    )
    sceneDao.insertSource(
        SourceEntity(
            sceneId = endingId,
            type = "TEXT",
            label = "Outro Message",
            zIndex = 1,
            posX = 0.12f,
            posY = 0.40f,
            widthFraction = 0.76f,
            heightFraction = 0.20f,
            textContent = "THANKS FOR WATCHING",
            textColorHex = "#F5F7FA",
            textSizeSp = 24f,
            textAlign = "CENTER",
        ),
    )

    db.sessionLogDao().insertLog(
        SessionLogEntity(
            severity = "INFO",
            category = "Studio",
            message = "Initialized Default Studio collection with 5 starter scenes.",
        ),
    )
}
