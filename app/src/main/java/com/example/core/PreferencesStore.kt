package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pulsePrefsDataStore by preferencesDataStore(name = "pulsereel_prefs")

class PreferencesStore(private val context: Context) {
    private val languageKey = stringPreferencesKey("language_code")
    private val reducedMotionKey = booleanPreferencesKey("reduced_motion")

    val languageCodeFlow: Flow<String> = context.pulsePrefsDataStore.data.map { prefs ->
        prefs[languageKey] ?: "en"
    }

    val reducedMotionFlow: Flow<Boolean> = context.pulsePrefsDataStore.data.map { prefs ->
        prefs[reducedMotionKey] ?: false
    }

    suspend fun setLanguageCode(code: String) {
        context.pulsePrefsDataStore.edit { prefs ->
            prefs[languageKey] = code
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.pulsePrefsDataStore.edit { prefs ->
            prefs[reducedMotionKey] = enabled
        }
    }
}
