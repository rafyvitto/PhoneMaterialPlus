package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.data.PhoneNumbers
import com.rafyvitto.phoneplus.ui.components.formatDuration
import com.rafyvitto.phoneplus.ui.components.formatTimer
import com.rafyvitto.phoneplus.ui.theme.ExpressiveShapeMath
import org.junit.Assert.assertEquals
import org.junit.Test

class DialerLogicTest {

    @Test
    fun t9_mapsLettersToKeys() {
        assertEquals("5646", PhoneNumbers.toT9("John"))
        assertEquals("27753 287", PhoneNumbers.toT9("Apple bus"))
        assertEquals("52637 278", PhoneNumbers.toT9("James Art"))
    }

    @Test
    fun digitsOnly_keepsDialableChars() {
        assertEquals("+919000000012", PhoneNumbers.digitsOnly("(+91) 90000-00012"))
        assertEquals("*#06#", PhoneNumbers.digitsOnly("*#06#"))
    }

    @Test
    fun timer_formatsMinutesAndHours() {
        assertEquals("00:05", formatTimer(5_000))
        assertEquals("04:12", formatTimer(252_000))
        assertEquals("1:02:33", formatTimer(3_753_000))
    }

    @Test
    fun duration_formatsHumanReadable() {
        assertEquals("0 sec", formatDuration(0))
        assertEquals("1 min 5 sec", formatDuration(65))
        assertEquals("1 hr 2 min", formatDuration(3_720))
    }

    @Test
    fun segmentedRows_useOuterAndInnerCorners() {
        assertEquals(ExpressiveShapeMath.VerticalCornersDp(24f, 24f), ExpressiveShapeMath.settingsRowCorners(0, 1))
        assertEquals(ExpressiveShapeMath.VerticalCornersDp(24f, 6f), ExpressiveShapeMath.settingsRowCorners(0, 3))
        assertEquals(ExpressiveShapeMath.VerticalCornersDp(6f, 6f), ExpressiveShapeMath.settingsRowCorners(1, 3))
        assertEquals(ExpressiveShapeMath.VerticalCornersDp(6f, 24f), ExpressiveShapeMath.settingsRowCorners(2, 3))
        assertEquals(ExpressiveShapeMath.VerticalCornersDp(24f, 24f), ExpressiveShapeMath.settingsRowCorners(1, 3, isSelected = true))
    }
}
