package com.rafyvitto.phoneplus

import androidx.compose.ui.graphics.Color
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonAccentPreset
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonColors
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonMath
import com.rafyvitto.phoneplus.ui.theme.RedCrimsonSurfaceMode
import com.rafyvitto.phoneplus.ui.theme.buildRedCrimsonColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedCrimsonThemeTest {

    @Test
    fun designSystem_redCrimsonRoundTripsAndUsesFloatingChrome() {
        assertEquals(DesignSystem.RED_CRIMSON, DesignSystem.fromKey("red_crimson"))
        assertEquals("Red Crimson", DesignSystem.RED_CRIMSON.label)
        assertTrue(DesignSystem.RED_CRIMSON.isRedCrimson)
        assertTrue(DesignSystem.RED_CRIMSON.usesFloatingChrome)
        assertFalse(DesignSystem.RED_CRIMSON.isGlass)
        assertFalse(DesignSystem.RED_CRIMSON.isAurora)
    }

    @Test
    fun accentPresetsAndSurfaceModes_resolveKeysWithSafeDefaults() {
        assertEquals(5, RedCrimsonAccentPreset.entries.size)
        assertEquals(RedCrimsonAccentPreset.CRIMSON, RedCrimsonAccentPreset.fromKey("crimson"))
        assertEquals(RedCrimsonAccentPreset.VIOLET, RedCrimsonAccentPreset.fromKey("violet"))
        assertEquals(RedCrimsonAccentPreset.CRIMSON, RedCrimsonAccentPreset.fromKey("unknown"))
        assertEquals(RedCrimsonAccentPreset.CRIMSON, RedCrimsonAccentPreset.fromKey(null))

        assertEquals(RedCrimsonSurfaceMode.OBSIDIAN, RedCrimsonSurfaceMode.fromKey("obsidian"))
        assertEquals(RedCrimsonSurfaceMode.OLED_BLACK, RedCrimsonSurfaceMode.fromKey("oled_black"))
        assertEquals(RedCrimsonSurfaceMode.OBSIDIAN, RedCrimsonSurfaceMode.fromKey(null))
    }

    @Test
    fun pulseGlowMath_clampsAndScalesRims() {
        assertEquals(0f, RedCrimsonMath.clampPulseGlow(-0.5f), 0.0001f)
        assertEquals(RedCrimsonMath.MAX_PULSE_GLOW, RedCrimsonMath.clampPulseGlow(3.0f), 0.0001f)
        assertTrue(
            RedCrimsonMath.rimAccentAlpha(0.85f, emphasized = true) >
                RedCrimsonMath.rimAccentAlpha(0.85f, emphasized = false),
        )
        assertTrue(
            RedCrimsonMath.backdropGlowAlpha(1.0f, dark = true) >
                RedCrimsonMath.backdropGlowAlpha(1.0f, dark = false),
        )
    }

    @Test
    fun colorScheme_matchesObsidianOledAndLightTokens() {
        val obsidian = buildRedCrimsonColorScheme(
            useDark = true,
            preset = RedCrimsonAccentPreset.CRIMSON,
            surfaceMode = RedCrimsonSurfaceMode.OBSIDIAN,
        )
        assertEquals(RedCrimsonColors.ObsidianBg, obsidian.surface)
        assertEquals(RedCrimsonColors.CardDark, obsidian.surfaceContainerLow)
        assertEquals(RedCrimsonColors.Crimson, obsidian.primary)
        assertEquals(RedCrimsonColors.TextPrimary, obsidian.onSurface)

        val oled = buildRedCrimsonColorScheme(
            useDark = true,
            preset = RedCrimsonAccentPreset.EMERALD,
            surfaceMode = RedCrimsonSurfaceMode.OLED_BLACK,
        )
        assertEquals(Color.Black, oled.surface)
        assertEquals(Color.Black, oled.background)
        assertEquals(RedCrimsonAccentPreset.EMERALD.primaryColor, oled.primary)

        val light = buildRedCrimsonColorScheme(
            useDark = false,
            preset = RedCrimsonAccentPreset.CRIMSON,
        )
        assertEquals(RedCrimsonColors.LightSurface, light.surface)
        assertEquals(RedCrimsonColors.Crimson, light.primary)
    }
}
