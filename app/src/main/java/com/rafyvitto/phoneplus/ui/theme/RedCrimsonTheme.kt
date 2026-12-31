package com.rafyvitto.phoneplus.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 5 curated accent presets for the **Red Crimson** design system. */
enum class RedCrimsonAccentPreset(
    val key: String,
    val label: String,
    val primaryArgb: Long,
    val highlightArgb: Long,
) {
    CRIMSON("crimson", "Crimson Pulse", 0xFFFF003FL, 0xFFFF3B6BL),
    VIOLET("violet", "Electric Violet", 0xFF8B5CF6L, 0xFFA78BFAL),
    COBALT("cobalt", "Cobalt Neon", 0xFF3B82F6L, 0xFF60A5FAL),
    EMERALD("emerald", "Emerald Pulse", 0xFF22C55EL, 0xFF4ADE80L),
    AMBER("amber", "Amber Telemetry", 0xFFF59E0BL, 0xFFFBBF24L),
    ;

    val primaryColor: Color get() = Color(primaryArgb)
    val highlightColor: Color get() = Color(highlightArgb)

    companion object {
        fun fromKey(key: String?): RedCrimsonAccentPreset = entries.firstOrNull { it.key == key } ?: CRIMSON
    }
}

/** Dark surface depth mode for the **Red Crimson** design system. */
enum class RedCrimsonSurfaceMode(val key: String, val label: String) {
    OBSIDIAN("obsidian", "Obsidian"),
    OLED_BLACK("oled_black", "OLED Black"),
    ;

    companion object {
        fun fromKey(key: String?): RedCrimsonSurfaceMode = entries.firstOrNull { it.key == key } ?: OBSIDIAN
    }
}

/**
 * Signature palette tokens for the **Red Crimson** design system:
 * pitch obsidian OLED surfaces (`#0C0809`), elevated dark cards (`#140F12` / `#161114`), crisp
 * 1dp translucent white/crimson rims, `#FFFFFF` primary ink, `#9E969B` muted slate, and electric
 * crimson (`#FF003F`) pulse accents.
 */
object RedCrimsonColors {
    val ObsidianBg = Color(0xFF0C0809)
    val CardDark = Color(0xFF140F12)
    val CardElevated = Color(0xFF161114)
    val CardHigh = Color(0xFF1F181C)
    val CardHighest = Color(0xFF282024)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFF9E969B)
    val Crimson = Color(0xFFFF003F)
    val HotRose = Color(0xFFFF3B6B)

    // Light-mode Red Crimson companions
    val LightSurface = Color(0xFFF7F4F6)
    val LightCard = Color(0xFFF3EEF1)
    val LightCardElevated = Color(0xFFEDE6EA)
    val LightCardHigh = Color(0xFFE6DDE2)
    val LightCardHighest = Color(0xFFDDD2D8)
}

/** Pure math helpers for Red Crimson rims & glow, JVM unit-testable. */
object RedCrimsonMath {
    const val DEFAULT_PULSE_GLOW = 0.85f
    const val MAX_PULSE_GLOW = 1.2f

    fun clampPulseGlow(value: Float): Float = value.coerceIn(0f, MAX_PULSE_GLOW)

    /** Translucent neutral rim stop alpha (white in dark mode, black in light mode). */
    fun rimNeutralAlpha(glow: Float, dark: Boolean): Float {
        val g = clampPulseGlow(glow)
        return if (dark) (0.14f + 0.08f * g).coerceAtMost(0.30f) else 0.12f
    }

    /** Electric accent rim stop alpha. */
    fun rimAccentAlpha(glow: Float, emphasized: Boolean = false): Float {
        val g = clampPulseGlow(glow)
        val scale = if (emphasized) 0.54f else 0.36f
        val maxA = if (emphasized) 0.90f else 0.72f
        return (scale * g).coerceIn(0.08f, maxA)
    }

    /** Subtle ambient glow intensity over the obsidian canvas when hue background is enabled. */
    fun backdropGlowAlpha(glow: Float, dark: Boolean): Float {
        val g = clampPulseGlow(glow)
        val base = if (dark) 0.18f else 0.12f
        return base * (0.40f + 0.60f * (g / MAX_PULSE_GLOW))
    }
}

/** Material 3 [ColorScheme] for **Red Crimson** (Obsidian / OLED Black dark, or crisp light). */
fun buildRedCrimsonColorScheme(
    useDark: Boolean,
    preset: RedCrimsonAccentPreset = RedCrimsonAccentPreset.CRIMSON,
    surfaceMode: RedCrimsonSurfaceMode = RedCrimsonSurfaceMode.OBSIDIAN,
): ColorScheme {
    val accent = preset.primaryColor
    val highlight = preset.highlightColor
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF140C0E) else Color.White

    if (useDark) {
        val oledBlack = surfaceMode == RedCrimsonSurfaceMode.OLED_BLACK
        val bg = if (oledBlack) Color.Black else RedCrimsonColors.ObsidianBg
        val lowest = if (oledBlack) Color.Black else Color(0xFF0A0607)
        val low = if (oledBlack) Color(0xFF0A0809) else RedCrimsonColors.CardDark
        val container = if (oledBlack) Color(0xFF100C0E) else RedCrimsonColors.CardElevated
        val high = if (oledBlack) Color(0xFF171215) else RedCrimsonColors.CardHigh
        val highest = if (oledBlack) Color(0xFF211A1E) else RedCrimsonColors.CardHighest

        return darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = lerp(container, accent, 0.28f),
            onPrimaryContainer = RedCrimsonColors.TextPrimary,
            secondary = highlight,
            onSecondary = onAccent,
            secondaryContainer = lerp(container, highlight, 0.22f),
            onSecondaryContainer = RedCrimsonColors.TextPrimary,
            tertiary = highlight,
            onTertiary = onAccent,
            tertiaryContainer = lerp(high, accent, 0.18f),
            onTertiaryContainer = RedCrimsonColors.TextPrimary,
            background = bg,
            onBackground = RedCrimsonColors.TextPrimary,
            surface = bg,
            onSurface = RedCrimsonColors.TextPrimary,
            surfaceVariant = high,
            onSurfaceVariant = RedCrimsonColors.TextMuted,
            surfaceContainerLowest = lowest,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            outline = Color(0xFF3E353A),
            outlineVariant = Color(0xFF292125),
            error = Color(0xFFFF4D6D),
            onError = Color(0xFF2B060F),
            errorContainer = Color(0xFF471221),
            onErrorContainer = Color(0xFFFFD9E1),
        )
    }

    return lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = lerp(Color.White, accent, 0.16f),
        onPrimaryContainer = Color(0xFF210710),
        secondary = highlight,
        onSecondary = onAccent,
        secondaryContainer = lerp(Color.White, highlight, 0.14f),
        onSecondaryContainer = Color(0xFF240914),
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = lerp(Color(0xFFF6F2F4), accent, 0.12f),
        onTertiaryContainer = Color(0xFF1A1014),
        background = RedCrimsonColors.LightSurface,
        onBackground = Color(0xFF151013),
        surface = RedCrimsonColors.LightSurface,
        onSurface = Color(0xFF151013),
        surfaceVariant = RedCrimsonColors.LightCardElevated,
        onSurfaceVariant = Color(0xFF5C5258),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = RedCrimsonColors.LightCard,
        surfaceContainer = RedCrimsonColors.LightCardElevated,
        surfaceContainerHigh = RedCrimsonColors.LightCardHigh,
        surfaceContainerHighest = RedCrimsonColors.LightCardHighest,
        outline = Color(0xFF8A7F85),
        outlineVariant = Color(0xFFD5CBD1),
    )
}

/** Signature translucent white → electric crimson → translucent white rim gradient brush. */
fun redCrimsonRimBrush(
    accent: Color = RedCrimsonColors.Crimson,
    glow: Float = RedCrimsonMath.DEFAULT_PULSE_GLOW,
    dark: Boolean = true,
    emphasized: Boolean = false,
): Brush {
    val neutralAlpha = RedCrimsonMath.rimNeutralAlpha(glow, dark)
    val neutral = if (dark) Color.White.copy(alpha = neutralAlpha) else Color.Black.copy(alpha = neutralAlpha)
    val accentRim = accent.copy(alpha = RedCrimsonMath.rimAccentAlpha(glow, emphasized))
    return Brush.linearGradient(colors = listOf(neutral, accentRim, neutral))
}

/** Crisp 1dp/1.5dp translucent white/crimson [BorderStroke] for Red Crimson surfaces. */
fun redCrimsonRimBorder(
    accent: Color = RedCrimsonColors.Crimson,
    glow: Float = RedCrimsonMath.DEFAULT_PULSE_GLOW,
    dark: Boolean = true,
    emphasized: Boolean = false,
    width: Dp = if (emphasized) 1.35.dp else 1.dp,
): BorderStroke = BorderStroke(
    width = width,
    brush = redCrimsonRimBrush(accent = accent, glow = glow, dark = dark, emphasized = emphasized),
)

/** Electric accent → highlight gradient for sliders and highlights. */
fun redCrimsonAccentBrush(preset: RedCrimsonAccentPreset = RedCrimsonAccentPreset.CRIMSON): Brush =
    Brush.horizontalGradient(listOf(preset.primaryColor, preset.highlightColor))
