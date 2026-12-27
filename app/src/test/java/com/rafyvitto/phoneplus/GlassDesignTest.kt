package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.ui.components.DialpadMotion
import com.rafyvitto.phoneplus.ui.home.BarShapeMath
import com.rafyvitto.phoneplus.ui.home.HomePagerMotion
import com.rafyvitto.phoneplus.ui.theme.AuroraColors
import com.rafyvitto.phoneplus.ui.theme.AuroraMath
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import com.rafyvitto.phoneplus.ui.theme.FrostedGlassMath
import com.rafyvitto.phoneplus.ui.theme.GlassMath
import com.rafyvitto.phoneplus.ui.theme.GlassSpec
import com.rafyvitto.phoneplus.ui.theme.HueBlurMath
import com.rafyvitto.phoneplus.ui.theme.buildAuroraColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassDesignTest {

    @Test
    fun designSystemKeysRoundTripAndDefaultToExpressive() {
        DesignSystem.entries.forEach { assertEquals(it, DesignSystem.fromKey(it.key)) }
        assertEquals(DesignSystem.EXPRESSIVE, DesignSystem.fromKey(null))
        assertEquals(DesignSystem.EXPRESSIVE, DesignSystem.fromKey("bogus"))
    }

    @Test
    fun auroraExpressiveHasSignaturePaletteAndSolidVelvetSurfaces() {
        assertTrue(DesignSystem.AURORA.isAurora)
        assertFalse(DesignSystem.AURORA.isGlass)
        assertTrue(DesignSystem.AURORA.usesFloatingChrome)
        for (dark in listOf(true, false)) {
            GlassMath.surfaceAlphas(DesignSystem.AURORA, dark).forEach { assertEquals(1f, it, 0f) }
        }
        val darkScheme = buildAuroraColorScheme(useDark = true)
        assertEquals(AuroraColors.Surface, darkScheme.surface)
        assertEquals(AuroraColors.Card, darkScheme.surfaceContainerLow)
        assertEquals(AuroraColors.Cookie, darkScheme.primaryContainer)
        assertEquals(AuroraColors.Orchid, darkScheme.primary)
        assertEquals(AuroraColors.Iris, darkScheme.secondary)
        assertEquals(AuroraColors.Cyan, darkScheme.tertiary)
        assertEquals(0f, AuroraMath.rimAlpha(0f, dark = true), 0f)
        assertTrue(AuroraMath.rimAlpha(AuroraMath.DEFAULT_RIM_GLOW, dark = true, emphasized = true) > AuroraMath.rimAlpha(AuroraMath.DEFAULT_RIM_GLOW, dark = true, emphasized = false))
    }

    @Test
    fun liquidGlassIsClearerThanFrostedAndExpressiveIsSolid() {
        for (dark in listOf(true, false)) {
            val frosted = GlassMath.surfaceAlphas(DesignSystem.FROSTED, dark)
            val liquid = GlassMath.surfaceAlphas(DesignSystem.LIQUID, dark)
            frosted.indices.forEach { i -> assertTrue(liquid[i] < frosted[i]) }
            GlassMath.surfaceAlphas(DesignSystem.EXPRESSIVE, dark).forEach { assertEquals(1f, it, 0f) }
        }
    }

    @Test
    fun accentContainersBecomeTintedGlassOnlyOnGlassDesigns() {
        val accent = androidx.compose.ui.graphics.Color(0xFF6A1B2A)
        val glassSurface = accent.copy(alpha = 0.3f)
        assertEquals(accent, GlassSpec(DesignSystem.EXPRESSIVE).tint(accent))
        assertEquals(0.46f, GlassSpec(DesignSystem.LIQUID).tint(accent).alpha, 0.01f)
        assertTrue(GlassSpec(DesignSystem.LIQUID).tint(accent, strong = true).alpha > 0.46f)
        assertTrue(GlassSpec(DesignSystem.FROSTED).tint(accent).alpha > GlassSpec(DesignSystem.LIQUID).tint(accent).alpha)
        // Already see-through surface tokens are left alone.
        assertEquals(glassSurface, GlassSpec(DesignSystem.LIQUID).tint(glassSurface))
    }

    @Test
    fun barShapesArePillsOrSquaredAndIndicatorStaysConcentric() {
        assertEquals(28f, BarShapeMath.searchCornerDp(false), 0f)
        assertEquals(34f, BarShapeMath.navCornerDp(false), 0f)
        assertTrue(BarShapeMath.searchCornerDp(true) < BarShapeMath.searchCornerDp(false))
        assertEquals(BarShapeMath.navCornerDp(true) - BarShapeMath.NAV_INSET_DP, BarShapeMath.navIndicatorCornerDp(true), 0f)
    }

    @Test
    fun swipedSectionsFadeOutByHalfAPage() {
        assertEquals(1f, HomePagerMotion.alpha(HomePagerMotion.distance(1, 0f, 1)), 0f)
        assertEquals(0f, HomePagerMotion.alpha(HomePagerMotion.distance(1, 0.5f, 1)), 0.001f)
        // Incoming page is fully visible once it lands.
        assertEquals(1f, HomePagerMotion.alpha(HomePagerMotion.distance(2, 0f, 2)), 0f)
        assertTrue(HomePagerMotion.scale(1f) < 1f)
    }

    @Test
    fun blurRadiiStayInRange() {
        assertEquals(FrostedGlassMath.MIN_HAZE_BLUR_DP, FrostedGlassMath.computeBlurRadiusDp(-1f), 0.001f)
        assertEquals(FrostedGlassMath.MAX_HAZE_BLUR_DP, FrostedGlassMath.computeBlurRadiusDp(2f), 0.001f)
        assertTrue(FrostedGlassMath.computeChromaticAberration(1f) <= 0.22f)
    }

    @Test
    fun hueWrapsAndBlobsStayNearCanvas() {
        assertEquals(10f, HueBlurMath.wrapHue(370f), 0.001f)
        assertEquals(350f, HueBlurMath.wrapHue(-10f), 0.001f)
        var t = 0f
        while (t <= 1f) {
            val (x, y) = HueBlurMath.blobCenter(t, 0.29f, 1f, 2f, 0.36f, 0.31f)
            assertTrue(x in 0.1f..0.9f && y in 0.1f..0.9f)
            t += 0.05f
        }
    }

    @Test
    fun dialpadCascadeRunsDiagonally() {
        assertEquals(0L, DialpadMotion.entranceDelayMs(0, 0))
        assertTrue(DialpadMotion.entranceDelayMs(0, 2) < DialpadMotion.entranceDelayMs(1, 2))
        assertTrue(DialpadMotion.entranceDelayMs(3, 2) < 200L)
    }
}
