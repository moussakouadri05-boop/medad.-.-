package com.medad.reader.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class SortOrder { NAME, IMPORTED, OPENED, SIZE }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val keepScreenOn: Boolean = true,
    val invertByDefault: Boolean = false,
    val gridView: Boolean = true,
    val sort: SortOrder = SortOrder.IMPORTED,
    val textSize: Int = DEFAULT_TEXT_SIZE,
) {
    companion object {
        const val DEFAULT_TEXT_SIZE = 20
        const val MIN_TEXT_SIZE = 14
        const val MAX_TEXT_SIZE = 36
    }
}

private val Context.settingsStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val INVERT_DEFAULT = booleanPreferencesKey("invert_default")
        val GRID = booleanPreferencesKey("grid_view")
        val SORT = stringPreferencesKey("sort")
        val TEXT_SIZE = intPreferencesKey("text_size")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { it.toSettings() }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = this[Keys.THEME]?.let { name -> ThemeMode.values().firstOrNull { it.name == name } }
                ?: defaults.theme,
            keepScreenOn = this[Keys.KEEP_SCREEN_ON] ?: defaults.keepScreenOn,
            invertByDefault = this[Keys.INVERT_DEFAULT] ?: defaults.invertByDefault,
            gridView = this[Keys.GRID] ?: defaults.gridView,
            sort = this[Keys.SORT]?.let { name -> SortOrder.values().firstOrNull { it.name == name } }
                ?: defaults.sort,
            textSize = (this[Keys.TEXT_SIZE] ?: defaults.textSize)
                .coerceIn(AppSettings.MIN_TEXT_SIZE, AppSettings.MAX_TEXT_SIZE),
        )
    }

    suspend fun setTheme(value: ThemeMode) { context.settingsStore.edit { it[Keys.THEME] = value.name } }
    suspend fun setKeepScreenOn(value: Boolean) { context.settingsStore.edit { it[Keys.KEEP_SCREEN_ON] = value } }
    suspend fun setInvertByDefault(value: Boolean) { context.settingsStore.edit { it[Keys.INVERT_DEFAULT] = value } }
    suspend fun setGridView(value: Boolean) { context.settingsStore.edit { it[Keys.GRID] = value } }
    suspend fun setSort(value: SortOrder) { context.settingsStore.edit { it[Keys.SORT] = value.name } }
    suspend fun setTextSize(value: Int) {
        context.settingsStore.edit {
            it[Keys.TEXT_SIZE] = value.coerceIn(AppSettings.MIN_TEXT_SIZE, AppSettings.MAX_TEXT_SIZE)
        }
    }
}
