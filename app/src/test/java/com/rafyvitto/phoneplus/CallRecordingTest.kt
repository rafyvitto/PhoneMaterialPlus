package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.data.AutoRecord
import com.rafyvitto.phoneplus.recording.Recordings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CallRecordingTest {

    private fun time(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int): Long =
        Calendar.getInstance().apply { clear(); set(y, mo - 1, d, h, mi, s) }.timeInMillis

    @Test
    fun fileNameRoundTrips() {
        val t = time(2026, 12, 25, 14, 30, 5)
        val name = Recordings.fileName("+1 (555) 123-4567", t)
        assertEquals("20261225_143005_+15551234567.m4a", name)
        assertEquals("+15551234567" to t, Recordings.parse(name))
    }

    @Test
    fun privateNumbersGetAPlaceholder() {
        val t = time(2026, 1, 2, 3, 4, 5)
        val name = Recordings.fileName("", t)
        assertEquals("20260102_030405_private.m4a", name)
        assertEquals("" to t, Recordings.parse(name))
    }

    @Test
    fun otherFilesAreIgnored() {
        assertNull(Recordings.parse("notes.txt"))
        assertNull(Recordings.parse("20261225_143005_+1555.wav"))
        assertNull(Recordings.parse("2026_143005_+1555.m4a"))
    }

    @Test
    fun autoRecordRules() {
        assertFalse(AutoRecord.OFF.applies(inContacts = false))
        assertTrue(AutoRecord.ALL.applies(inContacts = true))
        assertTrue(AutoRecord.UNKNOWN.applies(inContacts = false))
        assertFalse(AutoRecord.UNKNOWN.applies(inContacts = true))
        assertEquals(AutoRecord.OFF, AutoRecord.fromKey("nonsense"))
    }

    @Test
    fun sizes() {
        assertEquals("1 KB", Recordings.formatSize(200))
        assertEquals("850 KB", Recordings.formatSize(850_000))
        assertEquals("2.4 MB", Recordings.formatSize(2_400_000))
    }
}
