package com.example.data.security

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.streamSecretsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cuecast_stream_secrets",
)

/**
 * Encrypts RTMP stream keys using Google Tink AES-256-GCM wrapped by a hardware-backed
 * Android Keystore master key, stored asynchronously inside Jetpack DataStore.
 * Both the keyset preferences and DataStore file are excluded from cloud backup.
 */
class StreamCredentialStore(private val context: Context) {

    private val aead: Aead by lazy {
        AeadConfig.register()
        val keysetHandle = AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, KEYSET_PREFS_NAME)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
        keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun prefKey(profileId: Long) = stringPreferencesKey("stream_key_$profileId")

    val storedProfileIdsFlow: Flow<Set<Long>> = context.streamSecretsDataStore.data.map { prefs ->
        prefs.asMap().keys
            .mapNotNull { key ->
                key.name.removePrefix("stream_key_").takeIf { it != key.name }?.toLongOrNull()
            }
            .toSet()
    }

    suspend fun saveStreamKey(profileId: Long, plainKey: String) {
        if (plainKey.isBlank()) {
            deleteStreamKey(profileId)
            return
        }
        val aad = associatedData(profileId)
        val encrypted = aead.encrypt(plainKey.encodeToByteArray(), aad)
        val encoded = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        context.streamSecretsDataStore.edit { prefs ->
            prefs[prefKey(profileId)] = encoded
        }
    }

    suspend fun getStreamKey(profileId: Long): String? {
        val encoded = context.streamSecretsDataStore.data.first()[prefKey(profileId)] ?: return null
        return runCatching {
            val cipherBytes = Base64.decode(encoded, Base64.NO_WRAP)
            aead.decrypt(cipherBytes, associatedData(profileId)).decodeToString()
        }.getOrNull()
    }

    suspend fun hasStreamKey(profileId: Long): Boolean {
        return context.streamSecretsDataStore.data.first()[prefKey(profileId)] != null
    }

    suspend fun deleteStreamKey(profileId: Long) {
        context.streamSecretsDataStore.edit { prefs ->
            prefs.remove(prefKey(profileId))
        }
    }

    suspend fun clearAllKeys() {
        context.streamSecretsDataStore.edit { prefs -> prefs.clear() }
    }

    private fun associatedData(profileId: Long): ByteArray {
        return "cuecast_rtmp_key:$profileId".encodeToByteArray()
    }

    private companion object {
        const val KEYSET_NAME = "cuecast_rtmp_master_keyset"
        const val KEYSET_PREFS_NAME = "cuecast_tink_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://cuecast_studio_master_key"
    }
}
