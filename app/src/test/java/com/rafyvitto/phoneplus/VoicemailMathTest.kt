package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.data.VoicemailMath
import com.rafyvitto.phoneplus.data.VoicemailState
import com.rafyvitto.phoneplus.data.VoicemailStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoicemailMathTest {

    private fun status(key: String, count: Int, number: String? = null, setup: Boolean = false) =
        VoicemailStatus(key, count, number, setup, updatedAt = 1_700_000_000_000L)

    @Test
    fun titlesForKnownUnknownAndZeroCounts() {
        assertEquals("No new voicemail", VoicemailMath.title(0))
        assertEquals("New voicemail", VoicemailMath.title(1))
        assertEquals("New voicemail", VoicemailMath.title(VoicemailMath.UNKNOWN_COUNT))
        assertEquals("3 new voicemails", VoicemailMath.title(3))
        assertEquals(VoicemailMath.UNKNOWN_COUNT, VoicemailMath.normalizeCount(-7))
    }

    @Test
    fun stateTotalsAcrossSims() {
        val two = VoicemailState(listOf(status("a", 2), status("b", 1)))
        assertEquals(3, two.total)
        assertEquals("3 new voicemails", VoicemailMath.stateTitle(two))
        val unknown = VoicemailState(listOf(status("a", 2), status("b", VoicemailMath.UNKNOWN_COUNT)))
        assertNull(unknown.total)
        assertEquals("New voicemail", VoicemailMath.stateTitle(unknown))
        assertFalse(VoicemailState(listOf(status("a", 0))).waiting)
        assertEquals("No new voicemail", VoicemailMath.stateTitle(VoicemailState()))
    }

    @Test
    fun accountKeyRoundTrip() {
        val key = VoicemailMath.accountKey("com.android.phone/com.android.services.telephony.TelephonyConnectionService", "8901|260")
        assertEquals(
            "com.android.phone/com.android.services.telephony.TelephonyConnectionService" to "8901|260",
            VoicemailMath.parseAccountKey(key),
        )
        assertEquals(VoicemailMath.DEFAULT_ACCOUNT, VoicemailMath.accountKey(null, "x"))
        assertNull(VoicemailMath.parseAccountKey(VoicemailMath.DEFAULT_ACCOUNT))
        assertNull(VoicemailMath.parseAccountKey("no-separator"))
    }

    @Test
    fun encodeDecodeAndMerge() {
        val state = VoicemailState(listOf(status("a|1", 2, "+18055550100"), status("default", -1, setup = true)))
        val decoded = VoicemailMath.decode(VoicemailMath.encode(state))
        assertEquals(state, decoded)
        assertEquals(VoicemailState(), VoicemailMath.decode(null))
        assertEquals(VoicemailState(), VoicemailMath.decode("garbage line"))

        val merged = VoicemailMath.merge(decoded, status("a|1", 0, "+18055550100"))
        assertEquals(2, merged.accounts.size)
        assertEquals(0, merged.accounts.first { it.accountKey == "a|1" }.count)
    }

    @Test
    fun alertsOnlyForNewMessages() {
        val none = status("a", 0)
        val one = status("a", 1)
        val two = status("a", 2)
        val unknown = status("a", VoicemailMath.UNKNOWN_COUNT)
        assertTrue(VoicemailMath.shouldAlert(null, one, isRefresh = false))
        assertTrue(VoicemailMath.shouldAlert(none, unknown, isRefresh = false))
        assertTrue(VoicemailMath.shouldAlert(one, two, isRefresh = false))
        assertFalse(VoicemailMath.shouldAlert(two, one, isRefresh = false))
        assertFalse(VoicemailMath.shouldAlert(one, one, isRefresh = false))
        assertFalse(VoicemailMath.shouldAlert(unknown, unknown, isRefresh = false))
        assertFalse(VoicemailMath.shouldAlert(null, one, isRefresh = true))
        assertFalse(VoicemailMath.shouldAlert(one, none, isRefresh = false))
    }
}
