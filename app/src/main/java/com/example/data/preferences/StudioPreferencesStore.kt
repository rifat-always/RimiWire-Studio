package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.CameraLensFacing
import com.example.domain.model.StudioPreferences
import com.example.domain.model.VideoResolutionPreset
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cuecast_studio_prefs",
)

class StudioPreferencesStore(private val context: Context) {

    val preferencesFlow: Flow<StudioPreferences> = context.studioPrefsDataStore.data.map { prefs ->
        StudioPreferences(
            resolution = prefs[KEY_RESOLUTION]
                ?.let { name -> VideoResolutionPreset.entries.find { it.name == name } }
                ?: VideoResolutionPreset.FHD_1080P,
            fps = prefs[KEY_FPS] ?: 30,
            videoBitrateKbps = prefs[KEY_VIDEO_BITRATE] ?: 6000,
            audioSampleRateHz = prefs[KEY_AUDIO_SAMPLE_RATE] ?: 48000,
            audioBitrateKbps = prefs[KEY_AUDIO_BITRATE] ?: 128,
            saveFolderLabel = prefs[KEY_SAVE_FOLDER_LABEL] ?: "Movies/CueCast",
            saveTreeUri = prefs[KEY_SAVE_TREE_URI],
            filenamePrefix = prefs[KEY_FILENAME_PREFIX] ?: "CueCast",
            themeMode = prefs[KEY_THEME_MODE]
                ?.let { name -> AppThemeMode.entries.find { it.name == name } }
                ?: AppThemeMode.DARK,
            showSafeAreas = prefs[KEY_SAFE_AREAS] ?: false,
            keepScreenAwake = prefs[KEY_KEEP_AWAKE] ?: true,
            floatingControlsOptIn = prefs[KEY_FLOATING_CONTROLS] ?: false,
            studioDualPreviewMode = prefs[KEY_DUAL_PREVIEW] ?: false,
            autoReconnectEnabled = prefs[KEY_AUTO_RECONNECT] ?: true,
            maxReconnectAttempts = prefs[KEY_MAX_RECONNECT] ?: 4,
            preferredCamera = prefs[KEY_PREFERRED_CAMERA]
                ?.let { name -> CameraLensFacing.entries.find { it.name == name } }
                ?: CameraLensFacing.FRONT,
            headphoneMonitoringEnabled = prefs[KEY_HEADPHONE_MONITOR] ?: false,
        )
    }

    suspend fun update(transform: (StudioPreferences) -> StudioPreferences) {
        context.studioPrefsDataStore.edit { prefs ->
            val current = StudioPreferences(
                resolution = prefs[KEY_RESOLUTION]
                    ?.let { n -> VideoResolutionPreset.entries.find { it.name == n } }
                    ?: VideoResolutionPreset.FHD_1080P,
                fps = prefs[KEY_FPS] ?: 30,
                videoBitrateKbps = prefs[KEY_VIDEO_BITRATE] ?: 6000,
                audioSampleRateHz = prefs[KEY_AUDIO_SAMPLE_RATE] ?: 48000,
                audioBitrateKbps = prefs[KEY_AUDIO_BITRATE] ?: 128,
                saveFolderLabel = prefs[KEY_SAVE_FOLDER_LABEL] ?: "Movies/CueCast",
                saveTreeUri = prefs[KEY_SAVE_TREE_URI],
                filenamePrefix = prefs[KEY_FILENAME_PREFIX] ?: "CueCast",
                themeMode = prefs[KEY_THEME_MODE]
                    ?.let { n -> AppThemeMode.entries.find { it.name == n } }
                    ?: AppThemeMode.DARK,
                showSafeAreas = prefs[KEY_SAFE_AREAS] ?: false,
                keepScreenAwake = prefs[KEY_KEEP_AWAKE] ?: true,
                floatingControlsOptIn = prefs[KEY_FLOATING_CONTROLS] ?: false,
                studioDualPreviewMode = prefs[KEY_DUAL_PREVIEW] ?: false,
                autoReconnectEnabled = prefs[KEY_AUTO_RECONNECT] ?: true,
                maxReconnectAttempts = prefs[KEY_MAX_RECONNECT] ?: 4,
                preferredCamera = prefs[KEY_PREFERRED_CAMERA]
                    ?.let { n -> CameraLensFacing.entries.find { it.name == n } }
                    ?: CameraLensFacing.FRONT,
                headphoneMonitoringEnabled = prefs[KEY_HEADPHONE_MONITOR] ?: false,
            )
            val next = transform(current)
            prefs[KEY_RESOLUTION] = next.resolution.name
            prefs[KEY_FPS] = next.fps
            prefs[KEY_VIDEO_BITRATE] = next.videoBitrateKbps
            prefs[KEY_AUDIO_SAMPLE_RATE] = next.audioSampleRateHz
            prefs[KEY_AUDIO_BITRATE] = next.audioBitrateKbps
            prefs[KEY_SAVE_FOLDER_LABEL] = next.saveFolderLabel
            if (next.saveTreeUri != null) {
                prefs[KEY_SAVE_TREE_URI] = next.saveTreeUri
            } else {
                prefs.remove(KEY_SAVE_TREE_URI)
            }
            prefs[KEY_FILENAME_PREFIX] = next.filenamePrefix
            prefs[KEY_THEME_MODE] = next.themeMode.name
            prefs[KEY_SAFE_AREAS] = next.showSafeAreas
            prefs[KEY_KEEP_AWAKE] = next.keepScreenAwake
            prefs[KEY_FLOATING_CONTROLS] = next.floatingControlsOptIn
            prefs[KEY_DUAL_PREVIEW] = next.studioDualPreviewMode
            prefs[KEY_AUTO_RECONNECT] = next.autoReconnectEnabled
            prefs[KEY_MAX_RECONNECT] = next.maxReconnectAttempts
            prefs[KEY_PREFERRED_CAMERA] = next.preferredCamera.name
            prefs[KEY_HEADPHONE_MONITOR] = next.headphoneMonitoringEnabled
        }
    }

    suspend fun resetDefaults() {
        context.studioPrefsDataStore.edit { it.clear() }
    }

    private companion object {
        val KEY_RESOLUTION = stringPreferencesKey("resolution")
        val KEY_FPS = intPreferencesKey("fps")
        val KEY_VIDEO_BITRATE = intPreferencesKey("video_bitrate")
        val KEY_AUDIO_SAMPLE_RATE = intPreferencesKey("audio_sample_rate")
        val KEY_AUDIO_BITRATE = intPreferencesKey("audio_bitrate")
        val KEY_SAVE_FOLDER_LABEL = stringPreferencesKey("save_folder_label")
        val KEY_SAVE_TREE_URI = stringPreferencesKey("save_tree_uri")
        val KEY_FILENAME_PREFIX = stringPreferencesKey("filename_prefix")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_SAFE_AREAS = booleanPreferencesKey("safe_areas")
        val KEY_KEEP_AWAKE = booleanPreferencesKey("keep_awake")
        val KEY_FLOATING_CONTROLS = booleanPreferencesKey("floating_controls")
        val KEY_DUAL_PREVIEW = booleanPreferencesKey("dual_preview")
        val KEY_AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val KEY_MAX_RECONNECT = intPreferencesKey("max_reconnect")
        val KEY_PREFERRED_CAMERA = stringPreferencesKey("preferred_camera")
        val KEY_HEADPHONE_MONITOR = booleanPreferencesKey("headphone_monitor")
    }
}
