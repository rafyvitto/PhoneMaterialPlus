package com.rafyvitto.phoneplus.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rafyvitto.phoneplus.ui.theme.AccentColorOption
import com.rafyvitto.phoneplus.ui.theme.ColorStyleOption
import com.rafyvitto.phoneplus.ui.theme.DarkThemeOption
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonAccentPreset
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonMath
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonSurfaceMode
import com.rafyvitto.phoneplus.ui.theme.ThemeOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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
    /** One UI floating capsule bottom navigation bar with blurred bottom fade & scroll-hide. */
    val oneUiNavBar: Boolean = false,
    /** How to answer or decline calls on a clamshell flip cover screen (tap vs slide). */
    val coverAnswerStyle: CoverAnswerStyle = CoverAnswerStyle.TAP,
    val quickResponses: List<String> = DEFAULT_QUICK_RESPONSES,
    /** Spam filtering and unknown-caller screening. */
    val screening: ScreeningSettings = ScreeningSettings(),
    /** Opt-in: also search OpenStreetMap for nearby places with a phone number. */
    val nearbyPlaces: Boolean = false,
    /** Opt-in call recording through Shizuku (shows the Record button during calls). */
    val callRecording: Boolean = false,
    /** Start recording automatically when a call connects. */
    val autoRecord: AutoRecord = AutoRecord.OFF,
    /** Whether the user has completed or skipped the first-run welcome onboarding wizard. */
    val hasCompletedOnboarding: Boolean = false,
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

/** Incoming-call interaction style on clamshell flip cover screens (e.g. Galaxy Z Flip 5). */
enum class CoverAnswerStyle(val key: String, val label: String, val description: String) {
    TAP(
        key = "tap",
        label = "Tap to answer",
        description = "Single-tap green Answer and red Decline buttons",
    ),
    SLIDE(
        key = "slide",
        label = "Slide to answer",
        description = "Slide the green or red handle inward to avoid accidental pocket touches",
    );

    companion object {
        fun fromKey(key: String?): CoverAnswerStyle = entries.firstOrNull { it.key == key } ?: TAP
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val darkTheme = stringPreferencesKey("dark_theme")
        val accent = stringPreferencesKey("accent")
        val colorStyle = stringPreferencesKey("color_style")
        val designSystem = stringPreferencesKey("design_system")
        val hueBackground = booleanPreferencesKey("hue_background")
        val auroraRimGlow = floatPreferencesKey("aurora_rim_glow")
        val scallopedBadges = booleanPreferencesKey("scalloped_badges")
        val crimsonAccent = stringPreferencesKey("crimson_accent")
        val crimsonSurfaceMode = stringPreferencesKey("crimson_surface_mode")
        val crimsonPulseGlow = floatPreferencesKey("crimson_pulse_glow")
        val sortByLastName = booleanPreferencesKey("sort_last_name")
        val dialpadTones = booleanPreferencesKey("dialpad_tones")
        val dialpadHaptics = booleanPreferencesKey("dialpad_haptics")
        val showLocation = booleanPreferencesKey("show_location")
        val grayscalePhoto = booleanPreferencesKey("grayscale_photo")
        val squareBars = booleanPreferencesKey("square_bars")
        val oneUiNavBar = booleanPreferencesKey("one_ui_nav_bar")
        val coverAnswerStyle = stringPreferencesKey("cover_answer_style")
        val quickResponses = stringPreferencesKey("quick_responses")
        val screenUnknown = stringPreferencesKey("screen_unknown")
        val screenSpoofed = stringPreferencesKey("screen_spoofed")
        val screenPrivate = stringPreferencesKey("screen_private")
        val screenPrefixes = stringPreferencesKey("screen_prefixes")
        val nearbyPlaces = booleanPreferencesKey("nearby_places")
        val callRecording = booleanPreferencesKey("call_recording")
        val autoRecord = stringPreferencesKey("auto_record")
        val onboardingCompleted = booleanPreferencesKey("onboarding_completed")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { it.toSettings() }

    /**
     * Process-wide cache of [settings]: `null` until DataStore's first read from disk finishes,
     * then always the latest value. Screens wait for it so they never draw the default theme
     * (Material 3 Expressive) for a frame before the saved design system is known.
     */
    val current: StateFlow<AppSettings?> =
        settings.stateIn(CoroutineScope(SupervisorJob() + Dispatchers.IO), SharingStarted.Eagerly, null)

    private fun Preferences.toSettings() = AppSettings(
        theme = ThemeOptions(
            darkTheme = DarkThemeOption.fromKey(this[Keys.darkTheme]),
            accent = AccentColorOption.fromKey(this[Keys.accent]),
            colorStyle = ColorStyleOption.fromKey(this[Keys.colorStyle]),
            designSystem = DesignSystem.fromKey(this[Keys.designSystem]),
            hueBackground = this[Keys.hueBackground] ?: true,
            auroraRimGlow = com.rafyvitto.phoneplus.ui.theme.AuroraMath.clampRimGlow(
                this[Keys.auroraRimGlow] ?: com.rafyvitto.phoneplus.ui.theme.AuroraMath.DEFAULT_RIM_GLOW,
            ),
            scallopedBadges = this[Keys.scallopedBadges] ?: true,
            crimsonAccent = RedCrimsonAccentPreset.fromKey(this[Keys.crimsonAccent]),
            crimsonSurfaceMode = RedCrimsonSurfaceMode.fromKey(this[Keys.crimsonSurfaceMode]),
            crimsonPulseGlow = RedCrimsonMath.clampPulseGlow(
                this[Keys.crimsonPulseGlow] ?: RedCrimsonMath.DEFAULT_PULSE_GLOW,
            ),
        ),
        sortByLastName = this[Keys.sortByLastName] ?: false,
        dialpadTones = this[Keys.dialpadTones] ?: true,
        dialpadHaptics = this[Keys.dialpadHaptics] ?: true,
        showCallerLocation = this[Keys.showLocation] ?: true,
        grayscaleCallerPhoto = this[Keys.grayscalePhoto] ?: true,
        squareBars = this[Keys.squareBars] ?: false,
        oneUiNavBar = this[Keys.oneUiNavBar] ?: false,
        coverAnswerStyle = CoverAnswerStyle.fromKey(this[Keys.coverAnswerStyle]),
        quickResponses = this[Keys.quickResponses]
            ?.split(SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
            ?: AppSettings.DEFAULT_QUICK_RESPONSES,
        screening = ScreeningSettings(
            unknown = ScreenAction.fromKey(this[Keys.screenUnknown]),
            spoofed = ScreenAction.fromKey(this[Keys.screenSpoofed]),
            privateNumbers = ScreenAction.fromKey(this[Keys.screenPrivate]),
            blockedPrefixes = this[Keys.screenPrefixes]?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty(),
        ),
        nearbyPlaces = this[Keys.nearbyPlaces] ?: false,
        callRecording = this[Keys.callRecording] ?: false,
        autoRecord = AutoRecord.fromKey(this[Keys.autoRecord]),
        hasCompletedOnboarding = this[Keys.onboardingCompleted] ?: false,
    )

    suspend fun setDarkTheme(option: DarkThemeOption) = context.settingsStore.edit { it[Keys.darkTheme] = option.key }
    suspend fun setAccent(option: AccentColorOption) = context.settingsStore.edit { it[Keys.accent] = option.key }
    suspend fun setColorStyle(option: ColorStyleOption) = context.settingsStore.edit { it[Keys.colorStyle] = option.key }
    suspend fun setDesignSystem(option: DesignSystem) = context.settingsStore.edit { it[Keys.designSystem] = option.key }
    suspend fun setHueBackground(value: Boolean) = context.settingsStore.edit { it[Keys.hueBackground] = value }
    suspend fun setAuroraRimGlow(value: Float) = context.settingsStore.edit {
        it[Keys.auroraRimGlow] = com.rafyvitto.phoneplus.ui.theme.AuroraMath.clampRimGlow(value)
    }
    suspend fun setScallopedBadges(value: Boolean) = context.settingsStore.edit { it[Keys.scallopedBadges] = value }
    suspend fun setCrimsonAccent(preset: RedCrimsonAccentPreset) = context.settingsStore.edit { it[Keys.crimsonAccent] = preset.key }
    suspend fun setCrimsonSurfaceMode(mode: RedCrimsonSurfaceMode) = context.settingsStore.edit { it[Keys.crimsonSurfaceMode] = mode.key }
    suspend fun setCrimsonPulseGlow(value: Float) = context.settingsStore.edit {
        it[Keys.crimsonPulseGlow] = RedCrimsonMath.clampPulseGlow(value)
    }
    suspend fun setSortByLastName(value: Boolean) = context.settingsStore.edit { it[Keys.sortByLastName] = value }
    suspend fun setDialpadTones(value: Boolean) = context.settingsStore.edit { it[Keys.dialpadTones] = value }
    suspend fun setDialpadHaptics(value: Boolean) = context.settingsStore.edit { it[Keys.dialpadHaptics] = value }
    suspend fun setShowCallerLocation(value: Boolean) = context.settingsStore.edit { it[Keys.showLocation] = value }
    suspend fun setSquareBars(value: Boolean) = context.settingsStore.edit { it[Keys.squareBars] = value }
    suspend fun setOneUiNavBar(value: Boolean) = context.settingsStore.edit { it[Keys.oneUiNavBar] = value }
    suspend fun setCoverAnswerStyle(style: CoverAnswerStyle) = context.settingsStore.edit { it[Keys.coverAnswerStyle] = style.key }
    suspend fun setGrayscaleCallerPhoto(value: Boolean) = context.settingsStore.edit { it[Keys.grayscalePhoto] = value }
    suspend fun setQuickResponses(values: List<String>) = context.settingsStore.edit {
        it[Keys.quickResponses] = values.map { v -> v.replace(SEPARATOR, " ") }.joinToString(SEPARATOR)
    }

    suspend fun setNearbyPlaces(value: Boolean) = context.settingsStore.edit { it[Keys.nearbyPlaces] = value }
    suspend fun setCallRecording(value: Boolean) = context.settingsStore.edit { it[Keys.callRecording] = value }
    suspend fun setAutoRecord(value: AutoRecord) = context.settingsStore.edit { it[Keys.autoRecord] = value.key }
    suspend fun setOnboardingCompleted(value: Boolean) = context.settingsStore.edit { it[Keys.onboardingCompleted] = value }
    suspend fun setScreenUnknown(action: ScreenAction) = context.settingsStore.edit { it[Keys.screenUnknown] = action.key }
    suspend fun setScreenSpoofed(action: ScreenAction) = context.settingsStore.edit { it[Keys.screenSpoofed] = action.key }
    suspend fun setScreenPrivate(action: ScreenAction) = context.settingsStore.edit { it[Keys.screenPrivate] = action.key }
    suspend fun setBlockedPrefixes(values: List<String>) = context.settingsStore.edit {
        it[Keys.screenPrefixes] = values.distinct().joinToString(SEPARATOR)
    }

    private companion object {
        const val SEPARATOR = "\u001F"
    }
}
