package com.rafyvitto.phoneplus.ui.theme

import androidx.compose.ui.graphics.Color

/** Seed accent options (ported from MotoFoldCher's `AccentColorOption`). */
enum class AccentColorOption(
    val key: String,
    val label: String,
    val seedColorArgb: Long,
) {
    WALLPAPER("wallpaper", "Wallpaper (Dynamic)", 0x00000000L),
    TERRACOTTA("terracotta", "Warm Terracotta", 0xFFB86B4BL),
    SAGE("sage", "Forest Sage", 0xFF4F7A5AL),
    PERIWINKLE("periwinkle", "Soft Periwinkle", 0xFF5B73B8L),
    OCEAN("ocean", "Ocean Teal", 0xFF006A6AL),
    INDIGO("indigo", "Deep Indigo", 0xFF4758B8L),
    VIOLET("violet", "Royal Violet", 0xFF7B4DA8L),
    ROSE("rose", "Crimson Rose", 0xFFB43F5FL),
    AMBER("amber", "Golden Amber", 0xFFB06D14L),
    SLATE("slate", "Monochrome Slate", 0xFF535D68L),
    ;

    companion object {
        fun fromKey(key: String?): AccentColorOption = entries.find { it.key == key } ?: WALLPAPER
    }
}

/** Material 3 palette style controlling chroma, hue shifts, and surface tone. */
enum class ColorStyleOption(
    val key: String,
    val label: String,
    val description: String,
) {
    TONAL_SPOT("tonal_spot", "Tonal Spot", "Balanced Material You tones with calm surfaces"),
    VIBRANT("vibrant", "Vibrant", "Higher saturation accents and energetic controls"),
    EXPRESSIVE("expressive", "Expressive", "Bold contrasting secondary and tertiary hue shifts"),
    PASTEL("pastel", "Soft Pastel", "Gentle low-saturation containers and muted accents"),
    MONOCHROME("monochrome", "Monochrome", "Pure neutral grayscale palette with crisp ink contrast"),
    AMOLED("amoled", "Pitch Black (AMOLED)", "True black surfaces in dark mode with sharp accents"),
    ;

    companion object {
        fun fromKey(key: String?): ColorStyleOption = entries.find { it.key == key } ?: TONAL_SPOT
    }
}

enum class DarkThemeOption(val key: String, val label: String) {
    SYSTEM("system", "Follow system"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    ;

    companion object {
        fun fromKey(key: String?): DarkThemeOption = entries.find { it.key == key } ?: SYSTEM
    }
}

/** Fixed call-action colors (answer / hang up) shared by every theme, matching the call mockups. */
object CallColors {
    val Answer = Color(0xFF1E8E3E)
    val AnswerContainer = Color(0xFFFFFFFF)
    val HangUp = Color(0xFFE0261B)
    /** Blue "Message" (quick reply) action on the incoming call screen. */
    val Message = Color(0xFF1A73E8)
    /** Amber spam / spoofed-number warning (readable on light and dark glass). */
    val Warning = Color(0xFFE8A200)
    val OnHangUp = Color(0xFFFFFFFF)
    val CallBackground = Color(0xFF0E0E10)
    val CallButton = Color(0xFF242427)
    val CallButtonActive = Color(0xFFF2F2F4)
    val OnCallButton = Color(0xFFE6E6EA)
    val OnCallButtonActive = Color(0xFF111114)
    val CallSecondaryText = Color(0xFFB8B8BE)
}
