package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.data.ScreenAction
import com.rafyvitto.phoneplus.data.ScreenFacts
import com.rafyvitto.phoneplus.data.ScreenReason
import com.rafyvitto.phoneplus.data.ScreenVerdict
import com.rafyvitto.phoneplus.data.ScreeningSettings
import com.rafyvitto.phoneplus.data.ScreeningVerdicts
import com.rafyvitto.phoneplus.data.SpamRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpamRulesTest {

    private val strict = ScreeningSettings(
        unknown = ScreenAction.SILENCE,
        spoofed = ScreenAction.DECLINE,
        privateNumbers = ScreenAction.DECLINE,
    )
    private val unknownCaller = ScreenFacts(inContacts = false, calledRecently = false)

    @Test
    fun defaultsLetEverythingRing() {
        val defaults = ScreeningSettings()
        assertFalse(defaults.active)
        for (facts in listOf(unknownCaller, ScreenFacts(isPrivate = true), unknownCaller.copy(verificationFailed = true))) {
            assertEquals(ScreenAction.RING, SpamRules.decide(facts, defaults).action)
        }
    }

    @Test
    fun contactsAndEmergencyNumbersAlwaysRing() {
        val contact = SpamRules.decide(ScreenFacts(inContacts = true, verificationFailed = true), strict)
        assertEquals(ScreenAction.RING, contact.action)
        assertEquals("Possible spoofed number", contact.warning) // still flagged
        val emergency = SpamRules.decide(unknownCaller.copy(isEmergency = true, matchedPrefix = "+1"), strict)
        assertEquals(ScreenVerdict.RING, emergency)
    }

    @Test
    fun unknownCallerRuleNeedsBothLookups() {
        assertEquals(ScreenAction.SILENCE, SpamRules.decide(unknownCaller, strict).action)
        assertEquals("Silenced · Unknown caller", SpamRules.decide(unknownCaller, strict).warning)
        // Called recently, or lookups unavailable (no permission): not treated as unknown.
        assertEquals(ScreenAction.RING, SpamRules.decide(unknownCaller.copy(calledRecently = true), strict).action)
        assertEquals(ScreenAction.RING, SpamRules.decide(ScreenFacts(inContacts = null, calledRecently = false), strict).action)
        assertEquals(ScreenAction.RING, SpamRules.decide(ScreenFacts(inContacts = false, calledRecently = null), strict).action)
    }

    @Test
    fun strongestRuleWinsAndExplainsIt() {
        val verdict = SpamRules.decide(unknownCaller.copy(verificationFailed = true), strict)
        assertEquals(ScreenAction.DECLINE, verdict.action)
        assertEquals(ScreenReason.SPOOFED, verdict.reasons.first())
        assertTrue(ScreenReason.UNKNOWN in verdict.reasons)

        val prefix = SpamRules.decide(ScreenFacts(inContacts = false, calledRecently = true, matchedPrefix = "+1900"), ScreeningSettings())
        assertEquals(ScreenAction.DECLINE, prefix.action)
        assertEquals(listOf(ScreenReason.BLOCKED_PREFIX), prefix.reasons)

        val hidden = SpamRules.decide(ScreenFacts(isPrivate = true), strict)
        assertEquals(ScreenAction.DECLINE, hidden.action)
        assertEquals(listOf(ScreenReason.PRIVATE), hidden.reasons) // private isn't also "unknown"
    }

    @Test
    fun prefixesNormalizeAndMatch() {
        assertEquals("+1900", SpamRules.normalizePrefix(" +1 900 "))
        assertEquals("0870", SpamRules.normalizePrefix("0870-"))
        assertNull(SpamRules.normalizePrefix("+1"))
        assertTrue(SpamRules.matchesPrefix("+19005551234", "19005551234", "+1900"))
        assertFalse(SpamRules.matchesPrefix("+18005551234", "18005551234", "+1900"))
        assertTrue(SpamRules.matchesPrefix("+448701234567", "08701234567", "0870"))
        assertFalse(SpamRules.matchesPrefix("+448701234567", "08701234567", "x"))
    }

    @Test
    fun verdictsExpireAfterAMinute() {
        val verdict = ScreenVerdict(ScreenAction.SILENCE, listOf(ScreenReason.UNKNOWN))
        ScreeningVerdicts.put("+1 (555) 010-9999", verdict, now = 1_000L)
        assertEquals(verdict, ScreeningVerdicts.get("+15550109999", now = 30_000L))
        assertNull(ScreeningVerdicts.get("+15550109999", now = 62_000L))
    }
}
