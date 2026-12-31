package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore by preferencesDataStore(name = "nextgen_smart_qr_prefs")

class PreferencesManager(private val context: Context) {
    private val keyLang = stringPreferencesKey("app_language")
    private val keyTheme = stringPreferencesKey("app_theme_mode")
    private val keyKitchenMode = booleanPreferencesKey("kitchen_display_mode")

    val languageFlow: Flow<String> = context.appDataStore.data.map { prefs ->
        prefs[keyLang] ?: "en"
    }

    val themeModeFlow: Flow<AppThemeMode> = context.appDataStore.data.map { prefs ->
        val raw = prefs[keyTheme] ?: AppThemeMode.SYSTEM.name
        AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.SYSTEM
    }

    val kitchenModeFlow: Flow<Boolean> = context.appDataStore.data.map { prefs ->
        prefs[keyKitchenMode] ?: false
    }

    suspend fun setLanguage(langCode: String) {
        context.appDataStore.edit { prefs ->
            prefs[keyLang] = if (langCode == "mr") "mr" else "en"
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.appDataStore.edit { prefs ->
            prefs[keyTheme] = mode.name
        }
    }

    suspend fun setKitchenMode(enabled: Boolean) {
        context.appDataStore.edit { prefs ->
            prefs[keyKitchenMode] = enabled
        }
    }
}
