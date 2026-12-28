package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.ui.home.OneUiScrollFadeMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OneUiNavTest {

    @Test
    fun scrollDownPastThreshold_fadesPillOut() {
        val (vis1, acc1) = OneUiScrollFadeMath.step(
            visible = true,
            accumPx = 0f,
            dyPx = -10f,
            hideThresholdPx = 28f,
            showThresholdPx = 20f,
        )
        assertTrue(vis1)
        assertEquals(-10f, acc1, 0.01f)

        val (vis2, acc2) = OneUiScrollFadeMath.step(
            visible = vis1,
            accumPx = acc1,
            dyPx = -20f,
            hideThresholdPx = 28f,
            showThresholdPx = 20f,
        )
        assertFalse(vis2)
        assertEquals(0f, acc2, 0.01f)
    }

    @Test
    fun scrollUpPastThreshold_fadesPillBackIn() {
        val (vis1, acc1) = OneUiScrollFadeMath.step(
            visible = false,
            accumPx = 0f,
            dyPx = 12f,
            hideThresholdPx = 28f,
            showThresholdPx = 20f,
        )
        assertFalse(vis1)
        assertEquals(12f, acc1, 0.01f)

        val (vis2, acc2) = OneUiScrollFadeMath.step(
            visible = vis1,
            accumPx = acc1,
            dyPx = 10f,
            hideThresholdPx = 28f,
            showThresholdPx = 20f,
        )
        assertTrue(vis2)
        assertEquals(0f, acc2, 0.01f)
    }

    @Test
    fun directionFlip_resetsAccumulatorImmediately() {
        val (vis1, acc1) = OneUiScrollFadeMath.step(
            visible = true,
            accumPx = -20f,
            dyPx = 8f,
            hideThresholdPx = 28f,
            showThresholdPx = 20f,
        )
        assertTrue(vis1)
        assertEquals(8f, acc1, 0.01f)
    }

    @Test
    fun zeroVerticalDelta_keepsStateUnchanged() {
        val (vis, acc) = OneUiScrollFadeMath.step(
            visible = false,
            accumPx = 7f,
            dyPx = 0f,
            hideThresholdPx = 28f,
            showThresholdPx = 20f,
        )
        assertFalse(vis)
        assertEquals(7f, acc, 0.01f)
    }
}
