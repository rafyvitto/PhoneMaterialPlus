package com.rafyvitto.phoneplus

import android.telecom.CallAudioState
import com.rafyvitto.phoneplus.telecom.AudioInfo
import com.rafyvitto.phoneplus.telecom.CoverScreenMath
import com.rafyvitto.phoneplus.telecom.DisplaySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverScreenTest {

    @Test
    fun smallCoverWindow_matchesFlipCoverScreensOnly() {
        // Galaxy Z Flip 5 / 6 Flex Window (~360x374dp)
        assertTrue(CoverScreenMath.isSmallCoverWindow(360f, 374f))
        // Motorola Razr cover screen (~360x364dp)
        assertTrue(CoverScreenMath.isSmallCoverWindow(360f, 364f))
        // Galaxy Z Flip 7 / larger square cover (~410x430dp)
        assertTrue(CoverScreenMath.isSmallCoverWindow(410f, 430f))

        // Regular phone portrait & landscape
        assertFalse(CoverScreenMath.isSmallCoverWindow(411f, 891f))
        assertFalse(CoverScreenMath.isSmallCoverWindow(891f, 411f))
        // Book-style Galaxy Z Fold cover screen (tall narrow with earpiece)
        assertFalse(CoverScreenMath.isSmallCoverWindow(360f, 880f))
        // Unfolded inner screen / tablet
        assertFalse(CoverScreenMath.isSmallCoverWindow(714f, 830f))
        // Degenerate zero/tiny bounds
        assertFalse(CoverScreenMath.isSmallCoverWindow(0f, 0f))
        assertFalse(CoverScreenMath.isSmallCoverWindow(120f, 120f))
    }

    @Test
    fun selectCoverDisplayId_picksActiveFlipCoverWhenMainScreenIsOff() {
        val displays = listOf(
            DisplaySnapshot(
                id = 0,
                isDefault = true,
                isPresentation = false,
                isPrivate = false,
                isAwakeOrDoze = false,
                widthDp = 411f,
                heightDp = 915f,
            ),
            DisplaySnapshot(
                id = 1,
                isDefault = false,
                isPresentation = false,
                isPrivate = false,
                isAwakeOrDoze = true,
                widthDp = 360f,
                heightDp = 374f,
            ),
        )
        assertEquals(1, CoverScreenMath.selectCoverDisplayId(displays))
    }

    @Test
    fun selectCoverDisplayId_returnsNullWhenMainDisplayIsOn() {
        val displays = listOf(
            DisplaySnapshot(0, isDefault = true, isPresentation = false, isPrivate = false, isAwakeOrDoze = true, widthDp = 411f, heightDp = 915f),
            DisplaySnapshot(1, isDefault = false, isPresentation = false, isPrivate = false, isAwakeOrDoze = true, widthDp = 360f, heightDp = 374f),
        )
        assertNull(CoverScreenMath.selectCoverDisplayId(displays))
    }

    @Test
    fun selectCoverDisplayId_ignoresExternalPresentationAndPrivateDisplays() {
        val displays = listOf(
            DisplaySnapshot(0, isDefault = true, isPresentation = false, isPrivate = false, isAwakeOrDoze = false, widthDp = 411f, heightDp = 915f),
            DisplaySnapshot(2, isDefault = false, isPresentation = true, isPrivate = false, isAwakeOrDoze = true, widthDp = 360f, heightDp = 374f),
            DisplaySnapshot(3, isDefault = false, isPresentation = false, isPrivate = true, isAwakeOrDoze = true, widthDp = 360f, heightDp = 374f),
            DisplaySnapshot(4, isDefault = false, isPresentation = false, isPrivate = false, isAwakeOrDoze = true, widthDp = 1280f, heightDp = 720f),
        )
        assertNull(CoverScreenMath.selectCoverDisplayId(displays))
    }

    @Test
    fun shouldAutoSpeaker_onlyTriggersOnCoverScreenWithoutHeadset() {
        val earpiece = AudioInfo(
            muted = false,
            route = CallAudioState.ROUTE_EARPIECE,
            supportedRoutes = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER,
        )
        assertTrue(CoverScreenMath.shouldAutoSpeaker(onCoverScreen = true, audio = earpiece))
        assertFalse(CoverScreenMath.shouldAutoSpeaker(onCoverScreen = false, audio = earpiece))

        val bluetooth = earpiece.copy(
            route = CallAudioState.ROUTE_BLUETOOTH,
            supportedRoutes = earpiece.supportedRoutes or CallAudioState.ROUTE_BLUETOOTH,
        )
        assertFalse(CoverScreenMath.shouldAutoSpeaker(onCoverScreen = true, audio = bluetooth))

        val wired = earpiece.copy(
            route = CallAudioState.ROUTE_WIRED_HEADSET,
            supportedRoutes = earpiece.supportedRoutes or CallAudioState.ROUTE_WIRED_HEADSET,
        )
        assertFalse(CoverScreenMath.shouldAutoSpeaker(onCoverScreen = true, audio = wired))

        val alreadySpeaker = earpiece.copy(route = CallAudioState.ROUTE_SPEAKER)
        assertFalse(CoverScreenMath.shouldAutoSpeaker(onCoverScreen = true, audio = alreadySpeaker))
    }
}
