package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.royalTubeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "royal_tube_prefs"
)

class PreferencesManager(private val context: Context) {

    private val languageKey = stringPreferencesKey("app_language")
    private val darkThemeKey = booleanPreferencesKey("dark_theme")

    val languageFlow: Flow<String> = context.royalTubeDataStore.data.map { prefs ->
        val raw = prefs[languageKey] ?: "en"
        if (raw == "hi") "hi" else "en"
    }

    val darkThemeFlow: Flow<Boolean> = context.royalTubeDataStore.data.map { prefs ->
        prefs[darkThemeKey] ?: true
    }

    suspend fun setLanguage(languageCode: String) {
        val safeCode = if (languageCode == "hi") "hi" else "en"
        context.royalTubeDataStore.edit { prefs ->
            prefs[languageKey] = safeCode
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.royalTubeDataStore.edit { prefs ->
            prefs[darkThemeKey] = enabled
        }
    }
}
