package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.data.NearbyPlacesMath
import com.rafyvitto.phoneplus.telecom.RttLine
import com.rafyvitto.phoneplus.telecom.RttText
import com.rafyvitto.phoneplus.telecom.RttTranscript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class RttAndPlacesTest {

    private val bs = RttText.BACKSPACE

    // ---- RTT ----

    @Test
    fun incomingTextStreamsBackspacesAndCommitsLines() {
        var t = RttTranscript()
        t = RttText.applyIncoming(t, "Helo")
        assertEquals("Helo", t.remoteDraft)
        t = RttText.applyIncoming(t, "${bs}lo")
        assertEquals("Hello", t.remoteDraft)
        t = RttText.applyIncoming(t, "!\r\nHow")
        assertEquals(listOf(RttLine(fromMe = false, text = "Hello!")), t.lines)
        assertEquals("How", t.remoteDraft)
        t = RttText.applyIncoming(t, " ") // T.140 line separator
        assertEquals(2, t.lines.size)
        assertEquals("", t.remoteDraft)
        // Backspace on an empty draft and blank lines are ignored.
        t = RttText.applyIncoming(t, "$bs\n\n")
        assertEquals(2, t.lines.size)
    }

    @Test
    fun outgoingDeltaSendsOnlyTheChange() {
        assertEquals("o", RttText.outgoingDelta("Hell", "Hello"))
        assertEquals("$bs", RttText.outgoingDelta("Hello", "Hell"))
        assertEquals("$bs${bs}p!", RttText.outgoingDelta("Help", "Hep!")) // replaced "lp" with "p!"
        assertEquals("", RttText.outgoingDelta("Same", "Same"))
        assertEquals("$bs${bs}ey", RttText.outgoingDelta("Hi!", "Hey")) // keeps the shared "H"
    }

    // ---- Nearby places ----

    @Test
    fun queryIsCleanedForOverpass() {
        assertEquals("pizza hut", NearbyPlacesMath.cleanQuery("  pizza   hut "))
        assertEquals("Joe's Bar & Grill", NearbyPlacesMath.cleanQuery("Joe's Bar & Grill\"]{}"))
        assertEquals("café", NearbyPlacesMath.cleanQuery("café"))
        assertNull(NearbyPlacesMath.cleanQuery("a\""))
    }

    @Test
    fun overpassQueryUsesRoundedLocationAndPhoneFilter() {
        val lat = NearbyPlacesMath.roundCoordinate(40.712776)
        val lon = NearbyPlacesMath.roundCoordinate(-74.005974)
        assertEquals(40.71, lat, 1e-9)
        assertEquals(-74.01, lon, 1e-9)
        val q = NearbyPlacesMath.buildQuery("pizza", lat, lon)
        assertTrue(q.startsWith("[out:json]"))
        // Phone-tagged places nearby first, then the regex filters run on that small set.
        assertTrue(q.contains("nwr[\"phone\"](around:4000,40.71,-74.01);"))
        assertTrue(q.contains("nwr[\"contact:phone\"](around:4000,40.71,-74.01);"))
        assertTrue(q.contains(")->.p;"))
        assertTrue(q.contains("nwr.p[\"name\"~\"pizza\",i];"))
        assertTrue(q.contains("nwr.p[\"cuisine\"~\"pizza\",i];"))
        assertFalse(q.contains("40.712776"))
        assertTrue(q.trimEnd().endsWith("out center tags 40;"))
    }

    @Test
    fun tagsBecomeReadableDetails() {
        assertEquals("+1 555 0100", NearbyPlacesMath.firstPhone("+1 555 0100; +1 555 0101"))
        assertNull(NearbyPlacesMath.firstPhone("n/a"))
        val tags = mapOf("amenity" to "fast_food", "addr:housenumber" to "12", "addr:street" to "Main St", "addr:city" to "Springfield")
        assertEquals("Fast food", NearbyPlacesMath.category(tags))
        assertEquals("12 Main St, Springfield", NearbyPlacesMath.address(tags))
        assertNull(NearbyPlacesMath.address(emptyMap()))
    }

    @Test
    fun distancesAreRounded() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            assertEquals("10 m", NearbyPlacesMath.formatDistance(3f))
            assertEquals("350 m", NearbyPlacesMath.formatDistance(347f))
            assertEquals("1.2 km", NearbyPlacesMath.formatDistance(1_234f))
            assertEquals("12 km", NearbyPlacesMath.formatDistance(12_400f))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
