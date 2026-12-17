package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pdroidf_settings")

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val defaultZoom: Float = 1.0f,
    val openInReadingMode: Boolean = false,
    val internalTreeUri: String? = null,
    val externalTreeUri: String? = null,
    val externalTreeName: String? = null
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_ZOOM = floatPreferencesKey("default_zoom")
        val OPEN_IN_READING_MODE = booleanPreferencesKey("open_in_reading_mode")
        val INTERNAL_TREE_URI = stringPreferencesKey("internal_tree_uri")
        val EXTERNAL_TREE_URI = stringPreferencesKey("external_tree_uri")
        val EXTERNAL_TREE_NAME = stringPreferencesKey("external_tree_name")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
        AppSettings(
            themeMode = themeMode,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            defaultZoom = (prefs[Keys.DEFAULT_ZOOM] ?: 1.0f).coerceIn(0.5f, 3.0f),
            openInReadingMode = prefs[Keys.OPEN_IN_READING_MODE] ?: false,
            internalTreeUri = prefs[Keys.INTERNAL_TREE_URI],
            externalTreeUri = prefs[Keys.EXTERNAL_TREE_URI],
            externalTreeName = prefs[Keys.EXTERNAL_TREE_NAME]
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDefaultZoom(zoom: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_ZOOM] = zoom.coerceIn(0.5f, 3.0f) }
    }

    suspend fun setOpenInReadingMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OPEN_IN_READING_MODE] = enabled }
    }

    suspend fun setInternalTreeUri(uri: String?) {
        context.dataStore.edit {
            if (uri == null) it.remove(Keys.INTERNAL_TREE_URI)
            else it[Keys.INTERNAL_TREE_URI] = uri
        }
    }

    suspend fun setExternalTree(uri: String?, name: String?) {
        context.dataStore.edit {
            if (uri == null) {
                it.remove(Keys.EXTERNAL_TREE_URI)
                it.remove(Keys.EXTERNAL_TREE_NAME)
            } else {
                it[Keys.EXTERNAL_TREE_URI] = uri
                it[Keys.EXTERNAL_TREE_NAME] = name ?: "Eksternal / SD"
            }
        }
    }
}
