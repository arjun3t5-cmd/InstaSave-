package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.reelVaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reelvault_preferences"
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autoDetectClipboard: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val customResolverUrl: String = ""
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_DETECT_CLIPBOARD = booleanPreferencesKey("auto_detect_clipboard")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val CUSTOM_RESOLVER_URL = stringPreferencesKey("custom_resolver_url")
    }

    val preferences: Flow<UserPreferences> = context.reelVaultDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val theme = runCatching { ThemeMode.valueOf(rawTheme) }.getOrDefault(ThemeMode.DARK)
        UserPreferences(
            themeMode = theme,
            autoDetectClipboard = prefs[Keys.AUTO_DETECT_CLIPBOARD] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: false,
            customResolverUrl = prefs[Keys.CUSTOM_RESOLVER_URL] ?: ""
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.reelVaultDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoDetectClipboard(enabled: Boolean) {
        context.reelVaultDataStore.edit { it[Keys.AUTO_DETECT_CLIPBOARD] = enabled }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.reelVaultDataStore.edit { it[Keys.WIFI_ONLY_DOWNLOADS] = enabled }
    }

    suspend fun setCustomResolverUrl(url: String) {
        context.reelVaultDataStore.edit { it[Keys.CUSTOM_RESOLVER_URL] = url.trim() }
    }
}
