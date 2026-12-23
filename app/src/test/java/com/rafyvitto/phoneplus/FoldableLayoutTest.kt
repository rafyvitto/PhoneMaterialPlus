package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.ui.TwoPaneMath
import com.rafyvitto.phoneplus.ui.call.FoldMath
import com.rafyvitto.phoneplus.ui.call.FoldSplit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldableLayoutTest {

    @Test
    fun unfoldedInnerScreen_balancesContentAroundTheRail() {
        // ~673dp inner screen with an 80dp nav rail: list pane gets half the rail extra.
        val s = TwoPaneMath.split(totalDp = 673f, railDp = 80f, hingeStartDp = null, hingeEndDp = null)
        assertEquals(376.5f, s.listDp, 0.01f)
        assertEquals(0f, s.gapDp, 0f)
        // Both content areas stay usable (list content after the rail vs. detail pane).
        assertTrue(s.listDp - 80f >= 280f)
        assertTrue(673f - s.listDp >= 280f)
    }

    @Test
    fun wideTablet_capsTheListPane() {
        val s = TwoPaneMath.split(totalDp = 1280f, railDp = 80f, hingeStartDp = null, hingeEndDp = null)
        assertEquals(640f, s.listDp, 0.01f)
        val glass = TwoPaneMath.split(totalDp = 1280f, railDp = 0f, hingeStartDp = null, hingeEndDp = null)
        assertEquals(560f, glass.listDp, 0.01f)
    }

    @Test
    fun separatingHinge_splitsAtTheHinge() {
        val s = TwoPaneMath.split(totalDp = 700f, railDp = 80f, hingeStartDp = 340f, hingeEndDp = 360f)
        assertEquals(340f, s.listDp, 0f)
        assertEquals(20f, s.gapDp, 0f)
    }

    @Test
    fun tooNarrow_fallsBackToHalves() {
        val s = TwoPaneMath.split(totalDp = 600f, railDp = 80f, hingeStartDp = null, hingeEndDp = null)
        // Not enough room for a 280dp list after the rail and a 280dp detail pane: plain halves.
        assertEquals(300f, s.listDp, 0.01f)
    }

    @Test
    fun callScreens_splitOnOpenInnerScreenOnly() {
        assertTrue(FoldMath.isWide(714f, 830f)) // open inner screen
        assertTrue(!FoldMath.isWide(411f, 891f)) // phone / cover screen
        assertTrue(!FoldMath.isWide(891f, 411f)) // phone in landscape
        // Flat inner screen: fixed split; half-open: the hinge wins; phone: no split.
        assertEquals(FoldSplit(880f, 880f), FoldMath.resolve(null, wide = true, heightPx = 2000f))
        assertEquals(FoldSplit(600f, 640f), FoldMath.resolve(FoldSplit(600f, 640f), wide = true, heightPx = 2000f))
        assertNull(FoldMath.resolve(null, wide = false, heightPx = 2000f))
        assertNull(FoldMath.resolve(null, wide = true, heightPx = 0f))
    }

    @Test
    fun hangUp_goesBesideOnlyWhenTheLowerHalfIsShort() {
        assertTrue(FoldMath.hangUpBeside(330f)) // tabletop half
        assertTrue(!FoldMath.hangUpBeside(465f)) // open inner screen
    }

    @Test
    fun foldSplit_needsRoomOnBothSides() {
        assertEquals(FoldSplit(400f, 420f), FoldMath.split(400f, 420f, 840f))
        assertNull(FoldMath.split(100f, 120f, 840f)) // upper half too small
        assertNull(FoldMath.split(780f, 800f, 840f)) // lower half too small
        assertNull(FoldMath.split(420f, 400f, 840f)) // inverted
        assertNull(FoldMath.split(400f, 420f, 0f))
    }
}
