package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.neetverseDataStore by preferencesDataStore(name = "neetverse_prefs")

class PreferencesStore(private val context: Context) {
    private val keyDarkTheme = booleanPreferencesKey("dark_theme")
    private val keyNotifications = booleanPreferencesKey("notifications_enabled")
    private val keyDefaultLanguage = stringPreferencesKey("default_language")

    val darkThemeFlow: Flow<Boolean> = context.neetverseDataStore.data.map { prefs ->
        prefs[keyDarkTheme] ?: true
    }

    val notificationsFlow: Flow<Boolean> = context.neetverseDataStore.data.map { prefs ->
        prefs[keyNotifications] ?: true
    }

    val languageFlow: Flow<String> = context.neetverseDataStore.data.map { prefs ->
        prefs[keyDefaultLanguage] ?: "hinglish"
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.neetverseDataStore.edit { it[keyDarkTheme] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.neetverseDataStore.edit { it[keyNotifications] = enabled }
    }

    suspend fun setDefaultLanguage(lang: String) {
        context.neetverseDataStore.edit { it[keyDefaultLanguage] = lang }
    }
}
