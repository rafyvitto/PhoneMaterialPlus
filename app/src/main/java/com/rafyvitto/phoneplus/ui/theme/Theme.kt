package com.rafyvitto.phoneplus.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils

/** User-facing theme options persisted in settings. */
data class ThemeOptions(
    val darkTheme: DarkThemeOption = DarkThemeOption.SYSTEM,
    val accent: AccentColorOption = AccentColorOption.WALLPAPER,
    val colorStyle: ColorStyleOption = ColorStyleOption.TONAL_SPOT,
    val designSystem: DesignSystem = DesignSystem.EXPRESSIVE,
    /** Coloured hue backdrop behind the glass/aurora designs and the call screens. Off = plain surface colour. */
    val hueBackground: Boolean = true,
    /** Orchid-to-cyan gradient rim glow intensity (0..1) on Aurora Expressive. */
    val auroraRimGlow: Float = AuroraMath.DEFAULT_RIM_GLOW,
    /** Use scalloped M3 Expressive Cookie medallions for settings/hero badges. */
    val scallopedBadges: Boolean = true,
    /** Curated accent preset for the Red Crimson design system. */
    val crimsonAccent: RedCrimsonAccentPreset = RedCrimsonAccentPreset.CRIMSON,
    /** Dark surface contrast (Obsidian vs pure OLED Black) on Red Crimson. */
    val crimsonSurfaceMode: RedCrimsonSurfaceMode = RedCrimsonSurfaceMode.OBSIDIAN,
    /** Rim & pulse glow intensity (0..1.2) on Red Crimson. */
    val crimsonPulseGlow: Float = RedCrimsonMath.DEFAULT_PULSE_GLOW,
)

/** Whether the app (not the call screens) draws the hue backdrop; provided by [PhonePlusTheme]. */
val LocalHueBackground = staticCompositionLocalOf { true }

/** Neutral dark grey used behind the app when the hue background is off in dark mode. */
val PlainDarkBackground = Color(0xFF1F1F22)

@Composable
fun ThemeOptions.resolveDark(): Boolean = when (darkTheme) {
    DarkThemeOption.SYSTEM -> isSystemInDarkTheme()
    DarkThemeOption.DARK -> true
    DarkThemeOption.LIGHT -> false
}

/**
 * Root Material 3 Expressive theme: official [MaterialExpressiveTheme] + [MotionScheme.expressive]
 * layered with MotoFoldCher's seed-based color generator, typography and shape tokens.
 *
 * With the Frosted or Liquid Glass [DesignSystem] it also provides [LocalGlass] and the tilt-driven
 * [LocalLiquidLightState]. When [translucentSurfaces] is true the surface tokens turn see-through
 * (see [withGlass]), so the screen needs a backdrop such as [HueBlurBackground] behind it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PhonePlusTheme(
    options: ThemeOptions = ThemeOptions(),
    forceDark: Boolean? = null,
    translucentSurfaces: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDark = forceDark ?: options.resolveDark()
    val mode = options.designSystem
    val baseScheme = remember(context, options, useDark) {
        buildPhoneColorScheme(context, options, useDark)
    }
    val glassSurfaces = translucentSurfaces && mode.isGlass
    val colorScheme = remember(baseScheme, glassSurfaces, mode, useDark) {
        if (glassSurfaces) baseScheme.withGlass(mode, useDark) else baseScheme
    }
    val glass = GlassSpec(
        mode = mode,
        dark = useDark,
        opaqueScheme = if (glassSurfaces) baseScheme else null,
        hazeState = LocalGlass.current.hazeState,
        auroraRimGlow = options.auroraRimGlow,
        scallopedBadges = options.scallopedBadges,
        crimsonAccent = options.crimsonAccent,
        crimsonSurfaceMode = options.crimsonSurfaceMode,
        crimsonPulseGlow = options.crimsonPulseGlow,
    )
    val light = rememberLiquidLightDirection(enabled = mode == DesignSystem.LIQUID)
    CompositionLocalProvider(
        LocalGlass provides glass,
        LocalLiquidLightState provides light,
        LocalHueBackground provides options.hueBackground,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = M3ExpressiveShapes,
            typography = Typography,
            content = content,
        )
    }
}

/**
 * Generates a Material 3 [ColorScheme] from the selected [AccentColorOption] (wallpaper dynamic seed
 * on Android 12+) and [ColorStyleOption]. Ported from MotoFoldCher's `buildLauncherColorScheme`.
 */
fun buildPhoneColorScheme(context: Context, options: ThemeOptions, useDark: Boolean): ColorScheme {
    if (options.designSystem == DesignSystem.RED_CRIMSON) {
        return buildRedCrimsonColorScheme(
            useDark = useDark,
            preset = options.crimsonAccent,
            surfaceMode = options.crimsonSurfaceMode,
        )
    }
    if (options.designSystem == DesignSystem.AURORA) {
        return buildAuroraColorScheme(useDark)
    }
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useWallpaper = options.accent == AccentColorOption.WALLPAPER && dynamicAvailable

    if (useWallpaper && options.colorStyle == ColorStyleOption.TONAL_SPOT) {
        return if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    val seed: Color = when {
        useWallpaper -> (if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
        options.accent != AccentColorOption.WALLPAPER -> Color(options.accent.seedColorArgb)
        else -> Color(AccentColorOption.PERIWINKLE.seedColorArgb)
    }
    return generateStyledColorScheme(seed, options.colorStyle, useDark)
}

private data class SchemeParams(
    val pSat: Float,
    val sHueOffset: Float,
    val sSat: Float,
    val tHueOffset: Float,
    val tSat: Float,
    val surfaceSat: Float,
)

fun generateStyledColorScheme(seed: Color, style: ColorStyleOption, useDark: Boolean): ColorScheme {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    val baseHue = hsl[0]
    val baseSat = hsl[1].coerceIn(0.18f, 0.85f)

    fun hslColor(hue: Float, sat: Float, light: Float): Color {
        val h = ((hue % 360f) + 360f) % 360f
        return Color(ColorUtils.HSLToColor(floatArrayOf(h, sat.coerceIn(0f, 1f), light.coerceIn(0f, 1f))))
    }

    val (pSat, sHueOffset, sSat, tHueOffset, tSat, surfaceSat) = when (style) {
        ColorStyleOption.TONAL_SPOT -> SchemeParams(baseSat * 0.78f, 18f, baseSat * 0.38f, 60f, baseSat * 0.55f, 0.14f)
        ColorStyleOption.VIBRANT -> SchemeParams((baseSat * 1.25f).coerceAtMost(0.92f), 26f, baseSat * 0.72f, 75f, baseSat * 0.80f, 0.22f)
        ColorStyleOption.EXPRESSIVE -> SchemeParams((baseSat * 1.05f).coerceAtMost(0.86f), 45f, baseSat * 0.65f, 125f, baseSat * 0.75f, 0.20f)
        ColorStyleOption.PASTEL -> SchemeParams(baseSat * 0.50f, 22f, baseSat * 0.30f, 52f, baseSat * 0.40f, 0.18f)
        ColorStyleOption.MONOCHROME -> SchemeParams(0f, 0f, 0f, 0f, 0f, 0f)
        ColorStyleOption.AMOLED -> SchemeParams((baseSat * 0.92f).coerceAtMost(0.88f), 24f, baseSat * 0.45f, 64f, baseSat * 0.62f, 0.04f)
    }
    val amoled = useDark && style == ColorStyleOption.AMOLED
    val mono = style == ColorStyleOption.MONOCHROME
    val sHue = baseHue + sHueOffset
    val tHue = baseHue + tHueOffset

    return if (useDark) {
        darkColorScheme(
            primary = hslColor(baseHue, pSat, if (mono) 0.88f else 0.76f),
            onPrimary = hslColor(baseHue, pSat * 0.6f, 0.12f),
            primaryContainer = hslColor(baseHue, pSat * 0.78f, if (mono) 0.26f else 0.28f),
            onPrimaryContainer = hslColor(baseHue, pSat * 0.5f, 0.92f),
            secondary = hslColor(sHue, sSat, 0.76f),
            onSecondary = hslColor(sHue, sSat * 0.6f, 0.14f),
            secondaryContainer = hslColor(sHue, sSat * 0.75f, 0.26f),
            onSecondaryContainer = hslColor(sHue, sSat * 0.45f, 0.90f),
            tertiary = hslColor(tHue, tSat, 0.76f),
            onTertiary = hslColor(tHue, tSat * 0.6f, 0.14f),
            tertiaryContainer = hslColor(tHue, tSat * 0.75f, 0.28f),
            onTertiaryContainer = hslColor(tHue, tSat * 0.45f, 0.92f),
            background = if (amoled) Color.Black else hslColor(baseHue, surfaceSat, 0.08f),
            onBackground = hslColor(baseHue, surfaceSat * 0.4f, 0.92f),
            surface = if (amoled) Color.Black else hslColor(baseHue, surfaceSat, 0.09f),
            onSurface = hslColor(baseHue, surfaceSat * 0.4f, 0.92f),
            surfaceVariant = if (amoled) Color(0xFF141416) else hslColor(baseHue, surfaceSat * 1.1f, 0.20f),
            onSurfaceVariant = hslColor(baseHue, surfaceSat * 0.5f, 0.76f),
            surfaceContainerLowest = if (amoled) Color.Black else hslColor(baseHue, surfaceSat, 0.06f),
            surfaceContainerLow = if (amoled) Color(0xFF0A0A0C) else hslColor(baseHue, surfaceSat, 0.12f),
            surfaceContainer = if (amoled) Color(0xFF111114) else hslColor(baseHue, surfaceSat, 0.15f),
            surfaceContainerHigh = if (amoled) Color(0xFF18181C) else hslColor(baseHue, surfaceSat, 0.19f),
            surfaceContainerHighest = if (amoled) Color(0xFF222227) else hslColor(baseHue, surfaceSat, 0.24f),
            outline = hslColor(baseHue, surfaceSat * 0.7f, 0.52f),
            outlineVariant = hslColor(baseHue, surfaceSat * 0.6f, 0.28f),
        )
    } else {
        lightColorScheme(
            primary = hslColor(baseHue, pSat, if (mono) 0.18f else 0.42f),
            onPrimary = Color.White,
            primaryContainer = hslColor(baseHue, pSat * 0.85f, if (style == ColorStyleOption.PASTEL) 0.92f else 0.88f),
            onPrimaryContainer = hslColor(baseHue, pSat * 0.9f, 0.16f),
            secondary = hslColor(sHue, sSat, 0.42f),
            onSecondary = Color.White,
            secondaryContainer = hslColor(sHue, sSat * 0.85f, 0.89f),
            onSecondaryContainer = hslColor(sHue, sSat * 0.85f, 0.16f),
            tertiary = hslColor(tHue, tSat, 0.44f),
            onTertiary = Color.White,
            tertiaryContainer = hslColor(tHue, tSat * 0.85f, 0.89f),
            onTertiaryContainer = hslColor(tHue, tSat * 0.85f, 0.16f),
            background = hslColor(baseHue, surfaceSat, 0.97f),
            onBackground = hslColor(baseHue, surfaceSat * 0.5f, 0.12f),
            surface = hslColor(baseHue, surfaceSat, 0.97f),
            onSurface = hslColor(baseHue, surfaceSat * 0.5f, 0.12f),
            surfaceVariant = hslColor(baseHue, surfaceSat * 1.15f, 0.90f),
            onSurfaceVariant = hslColor(baseHue, surfaceSat * 0.7f, 0.32f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = hslColor(baseHue, surfaceSat, 0.95f),
            surfaceContainer = hslColor(baseHue, surfaceSat, 0.92f),
            surfaceContainerHigh = hslColor(baseHue, surfaceSat * 1.1f, 0.90f),
            surfaceContainerHighest = hslColor(baseHue, surfaceSat * 1.15f, 0.86f),
            outline = hslColor(baseHue, surfaceSat * 0.8f, 0.48f),
            outlineVariant = hslColor(baseHue, surfaceSat * 0.8f, 0.78f),
        )
    }
}
