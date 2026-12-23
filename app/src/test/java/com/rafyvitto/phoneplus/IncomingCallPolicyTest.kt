package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.telecom.IncomingCallPolicy
import com.rafyvitto.phoneplus.ui.theme.GlassMath
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingCallPolicyTest {

    private val launchers = setOf("com.google.android.apps.nexuslauncher")

    @Test
    fun fullScreenOnHomeScreen() {
        assertTrue(IncomingCallPolicy.decide(screenOn = true, locked = false, foreground = launchers.first(), launchers = launchers))
    }

    @Test
    fun headsUpInsideOtherApps() {
        assertFalse(IncomingCallPolicy.decide(screenOn = true, locked = false, foreground = "com.android.chrome", launchers = launchers))
    }

    @Test
    fun fullScreenWhenLockedOrScreenOff() {
        assertTrue(IncomingCallPolicy.decide(screenOn = true, locked = true, foreground = "com.android.chrome", launchers = launchers))
        assertTrue(IncomingCallPolicy.decide(screenOn = false, locked = false, foreground = null, launchers = launchers))
    }

    @Test
    fun unknownForegroundFallsBackToHeadsUp() {
        assertFalse(IncomingCallPolicy.decide(screenOn = true, locked = false, foreground = null, launchers = launchers))
    }

    @Test
    fun accentGlassIsTintedMoreThanNeutralGlass() {
        assertTrue(GlassMath.buttonTintAlpha(neutral = false) > GlassMath.buttonTintAlpha(neutral = true))
        assertTrue(GlassMath.buttonTintAlpha(neutral = false) <= 0.6f)
    }
}
