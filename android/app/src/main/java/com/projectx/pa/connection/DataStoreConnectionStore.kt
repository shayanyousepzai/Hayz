package com.projectx.pa.connection

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

// One DataStore for the app's settings. It lives in the app's private storage.
private val Context.settings by preferencesDataStore(name = "settings")

private val ADDRESS = stringPreferencesKey("server_address")
private val SEALED_TOKEN = stringPreferencesKey("sealed_token")
private val WELCOMED = booleanPreferencesKey("welcomed")
private val HAS_CONNECTED = booleanPreferencesKey("has_connected")
private val AI_ON = booleanPreferencesKey("ai_on")
private val AI_NOTICE_SEEN = booleanPreferencesKey("ai_notice_seen")
private val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
private val READ_ALOUD = booleanPreferencesKey("read_aloud")

/** Keeps [SavedConnection] on the phone. */
class DataStoreConnectionStore(private val context: Context) : ConnectionStore {
    // A settings file that cannot be read is treated as empty, so the app opens and offers Setup.
    override suspend fun read(): SavedConnection = context.settings.data
        .catch { problem -> if (problem is IOException) emit(emptyPreferences()) else throw problem }
        .first()
        .toSaved()

    override suspend fun update(change: (SavedConnection) -> SavedConnection) {
        context.settings.edit { preferences ->
            val next = change(preferences.toSaved())
            preferences[ADDRESS] = next.address
            val sealed = next.sealedToken
            if (sealed == null) preferences.remove(SEALED_TOKEN) else preferences[SEALED_TOKEN] = sealed
            preferences[WELCOMED] = next.welcomed
            preferences[HAS_CONNECTED] = next.hasConnected
            preferences[AI_ON] = next.aiOn
            preferences[AI_NOTICE_SEEN] = next.aiNoticeSeen
            val language = next.voiceLanguage
            if (language == null) preferences.remove(VOICE_LANGUAGE) else preferences[VOICE_LANGUAGE] = language
            preferences[READ_ALOUD] = next.readAloud
        }
    }

    private fun Preferences.toSaved() = SavedConnection(
        address = this[ADDRESS] ?: DEFAULT_SERVER_ADDRESS,
        sealedToken = this[SEALED_TOKEN],
        welcomed = this[WELCOMED] ?: false,
        hasConnected = this[HAS_CONNECTED] ?: false,
        aiOn = this[AI_ON] ?: true,
        aiNoticeSeen = this[AI_NOTICE_SEEN] ?: false,
        voiceLanguage = this[VOICE_LANGUAGE],
        readAloud = this[READ_ALOUD] ?: true,
    )
}
