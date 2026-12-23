package com.rafyvitto.phoneplus.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rafyvitto.phoneplus.ui.theme.AccentColorOption
import com.rafyvitto.phoneplus.ui.theme.ColorStyleOption
import com.rafyvitto.phoneplus.ui.theme.DarkThemeOption
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.ThemeOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "phoneplus_settings")

data class AppSettings(
    val theme: ThemeOptions = ThemeOptions(),
    val sortByLastName: Boolean = false,
    val dialpadTones: Boolean = true,
    val dialpadHaptics: Boolean = true,
    val showCallerLocation: Boolean = true,
    val grayscaleCallerPhoto: Boolean = true,
    /** Squared corners (instead of pill ends) on the search bar and the bottom navigation bar. */
    val squareBars: Boolean = false,
    val quickResponses: List<String> = DEFAULT_QUICK_RESPONSES,
) {
    companion object {
        val DEFAULT_QUICK_RESPONSES = listOf(
            "Can't talk now. What's up?",
            "I'll call you right back.",
            "I'll call you later.",
            "Can't talk now. Call me later?",
        )
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val darkTheme = stringPreferencesKey("dark_theme")
        val accent = stringPreferencesKey("accent")
        val colorStyle = stringPreferencesKey("color_style")
        val designSystem = stringPreferencesKey("design_system")
        val sortByLastName = booleanPreferencesKey("sort_last_name")
        val dialpadTones = booleanPreferencesKey("dialpad_tones")
        val dialpadHaptics = booleanPreferencesKey("dialpad_haptics")
        val showLocation = booleanPreferencesKey("show_location")
        val grayscalePhoto = booleanPreferencesKey("grayscale_photo")
        val squareBars = booleanPreferencesKey("square_bars")
        val quickResponses = stringPreferencesKey("quick_responses")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { it.toSettings() }

    private fun Preferences.toSettings() = AppSettings(
        theme = ThemeOptions(
            darkTheme = DarkThemeOption.fromKey(this[Keys.darkTheme]),
            accent = AccentColorOption.fromKey(this[Keys.accent]),
            colorStyle = ColorStyleOption.fromKey(this[Keys.colorStyle]),
            designSystem = DesignSystem.fromKey(this[Keys.designSystem]),
        ),
        sortByLastName = this[Keys.sortByLastName] ?: false,
        dialpadTones = this[Keys.dialpadTones] ?: true,
        dialpadHaptics = this[Keys.dialpadHaptics] ?: true,
        showCallerLocation = this[Keys.showLocation] ?: true,
        grayscaleCallerPhoto = this[Keys.grayscalePhoto] ?: true,
        squareBars = this[Keys.squareBars] ?: false,
        quickResponses = this[Keys.quickResponses]
            ?.split(SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
            ?: AppSettings.DEFAULT_QUICK_RESPONSES,
    )

    suspend fun setDarkTheme(option: DarkThemeOption) = context.settingsStore.edit { it[Keys.darkTheme] = option.key }
    suspend fun setAccent(option: AccentColorOption) = context.settingsStore.edit { it[Keys.accent] = option.key }
    suspend fun setColorStyle(option: ColorStyleOption) = context.settingsStore.edit { it[Keys.colorStyle] = option.key }
    suspend fun setDesignSystem(option: DesignSystem) = context.settingsStore.edit { it[Keys.designSystem] = option.key }
    suspend fun setSortByLastName(value: Boolean) = context.settingsStore.edit { it[Keys.sortByLastName] = value }
    suspend fun setDialpadTones(value: Boolean) = context.settingsStore.edit { it[Keys.dialpadTones] = value }
    suspend fun setDialpadHaptics(value: Boolean) = context.settingsStore.edit { it[Keys.dialpadHaptics] = value }
    suspend fun setShowCallerLocation(value: Boolean) = context.settingsStore.edit { it[Keys.showLocation] = value }
    suspend fun setSquareBars(value: Boolean) = context.settingsStore.edit { it[Keys.squareBars] = value }
    suspend fun setGrayscaleCallerPhoto(value: Boolean) = context.settingsStore.edit { it[Keys.grayscalePhoto] = value }
    suspend fun setQuickResponses(values: List<String>) = context.settingsStore.edit {
        it[Keys.quickResponses] = values.map { v -> v.replace(SEPARATOR, " ") }.joinToString(SEPARATOR)
    }

    private companion object {
        const val SEPARATOR = "\u001F"
    }
}
