package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.ui.call.GlassPopupMath
import com.rafyvitto.phoneplus.ui.theme.DesignSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassPopupMathTest {

    @Test
    fun withoutBlurTheCardIsMuchMoreOpaque() {
        for (mode in listOf(DesignSystem.FROSTED, DesignSystem.LIQUID)) {
            for (dark in listOf(true, false)) {
                val blurred = GlassPopupMath.fillAlpha(mode, dark, blur = true)
                val solid = GlassPopupMath.fillAlpha(mode, dark, blur = false)
                assertTrue("$mode dark=$dark", solid >= blurred + 0.3f)
                assertTrue("$mode dark=$dark readable without blur", solid >= 0.8f)
            }
        }
    }

    @Test
    fun liquidGlassIsClearerThanFrosted() {
        for (dark in listOf(true, false)) {
            assertTrue(GlassPopupMath.fillAlpha(DesignSystem.LIQUID, dark, true) < GlassPopupMath.fillAlpha(DesignSystem.FROSTED, dark, true))
        }
        assertTrue(GlassPopupMath.blurRadiusDp(DesignSystem.LIQUID) < GlassPopupMath.blurRadiusDp(DesignSystem.FROSTED))
    }

    @Test
    fun fillArgbPacksAlphaAndTint() {
        val dark = GlassPopupMath.fillArgb(DesignSystem.FROSTED, dark = true, blur = false)
        assertEquals(0x1C1C21, dark and 0xFFFFFF)
        assertEquals(Math.round(0.93f * 255), dark ushr 24)
        val light = GlassPopupMath.fillArgb(DesignSystem.LIQUID, dark = false, blur = true)
        assertEquals(0xF7F7FA, light and 0xFFFFFF)
        assertEquals(Math.round(0.38f * 255), light ushr 24)
    }
}
