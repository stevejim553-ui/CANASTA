package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.TextSizeOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "canasta_prefs")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val textSizeOption: TextSizeOption = TextSizeOption.NORMAL,
    val lastAutoBackupAt: Long = 0L,
    val lastManualBackupAt: Long = 0L
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        val LAST_MANUAL_BACKUP_AT = longPreferencesKey("last_manual_backup_at")
        val SEEDED_DEFAULTS = booleanPreferencesKey("seeded_defaults")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            textSizeOption = TextSizeOption.fromKey(prefs[Keys.TEXT_SIZE]),
            lastAutoBackupAt = prefs[Keys.LAST_AUTO_BACKUP_AT] ?: 0L,
            lastManualBackupAt = prefs[Keys.LAST_MANUAL_BACKUP_AT] ?: 0L
        )
    }

    suspend fun hasSeededDefaults(): Boolean {
        return context.dataStore.data.first()[Keys.SEEDED_DEFAULTS] ?: false
    }

    suspend fun markDefaultsSeeded() {
        context.dataStore.edit { prefs ->
            prefs[Keys.SEEDED_DEFAULTS] = true
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.key
        }
    }

    suspend fun setTextSize(option: TextSizeOption) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TEXT_SIZE] = option.key
        }
    }

    suspend fun setLastAutoBackupAt(timestamp: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_BACKUP_AT] = timestamp
        }
    }

    suspend fun setLastManualBackupAt(timestamp: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_MANUAL_BACKUP_AT] = timestamp
        }
    }
}
