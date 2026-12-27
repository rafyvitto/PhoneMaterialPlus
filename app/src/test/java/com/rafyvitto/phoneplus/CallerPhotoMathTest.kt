package com.rafyvitto.phoneplus

import com.rafyvitto.phoneplus.data.CallerPhotoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallerPhotoMathTest {

    @Test
    fun upgradesGoogleEqualsSizeSuffix() {
        val low = "https://lh3.googleusercontent.com/contacts/AG60IwAbCdEf=s96-c"
        assertEquals(
            "https://lh3.googleusercontent.com/contacts/AG60IwAbCdEf=s1440",
            CallerPhotoMath.upgradePhotoUrl(low),
        )
    }

    @Test
    fun upgradesGoogleWidthHeightAndPathSizeDirectives() {
        val wh = "http://lh5.googleusercontent.com/a/ACg8ocSample=w96-h96-p-k-no-nu"
        assertEquals(
            "https://lh5.googleusercontent.com/a/ACg8ocSample=s1440",
            CallerPhotoMath.upgradePhotoUrl(wh),
        )
        val pathSeg = "https://lh3.googleusercontent.com/-abc/def/ghi/jkl/s96-c/photo.jpg"
        assertEquals(
            "https://lh3.googleusercontent.com/-abc/def/ghi/jkl/s1440/photo.jpg",
            CallerPhotoMath.upgradePhotoUrl(pathSeg),
        )
    }

    @Test
    fun upgradesGoogleQuerySzAndBareGoogleUrls() {
        val sz = "https://lh3.googleusercontent.com/photo?sz=96"
        assertEquals(
            "https://lh3.googleusercontent.com/photo?sz=1440",
            CallerPhotoMath.upgradePhotoUrl(sz),
        )
        val bare = "https://lh3.googleusercontent.com/contacts/AG60IwNoSuffix"
        assertEquals(
            "https://lh3.googleusercontent.com/contacts/AG60IwNoSuffix=s1440",
            CallerPhotoMath.upgradePhotoUrl(bare),
        )
    }

    @Test
    fun leavesContentUrisUntouchedAndUpgradesGravatar() {
        val contentUri = "content://com.android.contacts/display_photo/42"
        assertEquals(contentUri, CallerPhotoMath.upgradePhotoUrl(contentUri))

        val gravatar = "https://www.gravatar.com/avatar/abc123?s=80&d=404"
        assertEquals(
            "https://www.gravatar.com/avatar/abc123?s=1440&d=404",
            CallerPhotoMath.upgradePhotoUrl(gravatar),
        )
    }

    @Test
    fun extractsRemotePhotoUrlFromSyncMetadata() {
        val extracted = CallerPhotoMath.extractRemotePhotoUrl(
            listOf(
                "content://com.android.contacts/contacts/5/photo",
                """{"photoUrl":"https://lh3.googleusercontent.com/contacts/xyz=s96-c","etag":"123"}""",
            ),
        )
        assertEquals("https://lh3.googleusercontent.com/contacts/xyz=s96-c", extracted)
        assertNull(CallerPhotoMath.extractRemotePhotoUrl(listOf("content://com.android.contacts/photo/1", "etag-only")))
    }

    @Test
    fun lowResAndSampleSizeCalculations() {
        assertTrue(CallerPhotoMath.isLowRes(96, 96))
        assertTrue(CallerPhotoMath.isLowRes(256, 256))
        assertFalse(CallerPhotoMath.isLowRes(720, 720))
        assertEquals(1, CallerPhotoMath.computeInSampleSize(1080, 1920, maxDim = 1600))
        assertEquals(2, CallerPhotoMath.computeInSampleSize(3200, 2400, maxDim = 1600))
        assertEquals(4, CallerPhotoMath.computeInSampleSize(6400, 4800, maxDim = 1600))
    }
}
