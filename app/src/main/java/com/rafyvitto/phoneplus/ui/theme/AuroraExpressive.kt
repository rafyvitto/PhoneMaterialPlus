package com.rafyvitto.phoneplus.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Signature palette tokens for the **Aurora Expressive** design system: velvet aubergine surfaces,
 * scalloped M3E medallions, and luminous orchid-to-cyan gradient accents derived from the app icon.
 */
object AuroraColors {
    val Surface = Color(0xFF181326)
    val Card = Color(0xFF211A36)
    val CardHigh = Color(0xFF2A2245)
    val Cookie = Color(0xFF352B56)
    val Orchid = Color(0xFFD29AF7)
    val Iris = Color(0xFF9BA8F8)
    val Cyan = Color(0xFF5ED0FC)

    // Light-mode Aurora companions (porcelain lavender surfaces + deeper orchid/iris/cyan ink)
    val LightSurface = Color(0xFFF5F2FB)
    val LightCard = Color(0xFFECE6F8)
    val LightCardHigh = Color(0xFFE3DAF4)
    val LightCookie = Color(0xFFD9CEEE)
    val LightOrchid = Color(0xFF8C46D6)
    val LightIris = Color(0xFF5163D6)
    val LightCyan = Color(0xFF0A8CC4)
}

/** Pure math helpers for Aurora Expressive, JVM unit-testable. */
object AuroraMath {
    const val DEFAULT_RIM_GLOW = 0.72f

    fun clampRimGlow(value: Float): Float = value.coerceIn(0f, 1f)

    /** Peak alpha of an orchid-cyan gradient rim given user [rimGlow] (0..1) and emphasis. */
    fun rimAlpha(rimGlow: Float, dark: Boolean, emphasized: Boolean = false): Float {
        val g = clampRimGlow(rimGlow)
        if (g <= 0.005f) return 0f
        val base = when {
            emphasized && dark -> 0.96f
            emphasized -> 0.88f
            dark -> 0.62f
            else -> 0.54f
        }
        return (base * g).coerceIn(0f, 1f)
    }

    /** Ambient orchid/cyan glow intensity for the velvet aubergine app backdrop. */
    fun backdropGlowAlpha(rimGlow: Float, dark: Boolean): Float {
        val g = clampRimGlow(rimGlow)
        val base = if (dark) 0.24f else 0.16f
        return base * (0.45f + 0.55f * g)
    }
}

/** Signature Material 3 [ColorScheme] for Aurora Expressive (dark velvet aubergine or light porcelain). */
fun buildAuroraColorScheme(useDark: Boolean): ColorScheme = if (useDark) {
    darkColorScheme(
        primary = AuroraColors.Orchid,
        onPrimary = Color(0xFF1A102B),
        primaryContainer = AuroraColors.Cookie,
        onPrimaryContainer = Color(0xFFF3E8FF),
        secondary = AuroraColors.Iris,
        onSecondary = Color(0xFF141838),
        secondaryContainer = Color(0xFF2D254D),
        onSecondaryContainer = Color(0xFFE8EAFF),
        tertiary = AuroraColors.Cyan,
        onTertiary = Color(0xFF062536),
        tertiaryContainer = Color(0xFF1D334D),
        onTertiaryContainer = Color(0xFFD8F5FF),
        background = AuroraColors.Surface,
        onBackground = Color(0xFFF2EEFA),
        surface = AuroraColors.Surface,
        onSurface = Color(0xFFF2EEFA),
        surfaceVariant = Color(0xFF2B2246),
        onSurfaceVariant = Color(0xFFB8AECB),
        surfaceContainerLowest = Color(0xFF120E1E),
        surfaceContainerLow = AuroraColors.Card,
        surfaceContainer = Color(0xFF261E3F),
        surfaceContainerHigh = AuroraColors.CardHigh,
        surfaceContainerHighest = AuroraColors.Cookie,
        outline = Color(0xFF706196),
        outlineVariant = Color(0xFF3C3060),
        error = Color(0xFFF57C98),
        onError = Color(0xFF310A17),
        errorContainer = Color(0xFF4A1B2E),
        onErrorContainer = Color(0xFFFFD9E3),
    )
} else {
    lightColorScheme(
        primary = AuroraColors.LightOrchid,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE9D8FF),
        onPrimaryContainer = Color(0xFF27114E),
        secondary = AuroraColors.LightIris,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDCE2FF),
        onSecondaryContainer = Color(0xFF15205C),
        tertiary = AuroraColors.LightCyan,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFCCF0FF),
        onTertiaryContainer = Color(0xFF03283A),
        background = AuroraColors.LightSurface,
        onBackground = Color(0xFF1A1429),
        surface = AuroraColors.LightSurface,
        onSurface = Color(0xFF1A1429),
        surfaceVariant = Color(0xFFE4DCF4),
        onSurfaceVariant = Color(0xFF53486B),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = AuroraColors.LightCard,
        surfaceContainer = Color(0xFFE7E0F6),
        surfaceContainerHigh = AuroraColors.LightCardHigh,
        surfaceContainerHighest = AuroraColors.LightCookie,
        outline = Color(0xFF8A7BAD),
        outlineVariant = Color(0xFFCEC2E6),
    )
}

/** Diagonal Orchid → Iris → Cyan gradient brush used for Aurora rims and luminous accents. */
fun auroraAccentBrush(dark: Boolean = true, alpha: Float = 1f): Brush {
    val stops = if (dark) {
        listOf(
            AuroraColors.Orchid.copy(alpha = alpha),
            AuroraColors.Iris.copy(alpha = alpha),
            AuroraColors.Cyan.copy(alpha = alpha),
        )
    } else {
        listOf(
            AuroraColors.LightOrchid.copy(alpha = alpha),
            AuroraColors.LightIris.copy(alpha = alpha),
            AuroraColors.LightCyan.copy(alpha = alpha),
        )
    }
    return Brush.linearGradient(colors = stops)
}

/** Luminous orchid-to-cyan gradient [BorderStroke] scaled by [rimGlow]. Returns null when glow is 0. */
fun auroraRimBorder(
    rimGlow: Float,
    dark: Boolean,
    emphasized: Boolean = false,
    width: Dp = if (emphasized) 1.5.dp else 1.dp,
): BorderStroke? {
    val a = AuroraMath.rimAlpha(rimGlow, dark, emphasized)
    if (a <= 0.005f) return null
    return BorderStroke(width, auroraAccentBrush(dark = dark, alpha = a))
}

/** Resolves a hero/settings badge shape respecting the user's scalloped M3E badges preference. */
fun resolveBadgeShape(glass: GlassSpec, scallopedShape: Shape = M3ExpressivePolygons.Cookie9Sided): Shape =
    if (glass.scallopedBadges) scallopedShape else RoundedCornerShape(14.dp)
