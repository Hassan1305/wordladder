@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package app.wordladder.ai

import com.google.firebase.ai.OnDeviceModelStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelStateTest {
    @Test fun mapsSdkStatus() {
        assertEquals(ModelState.Available, ModelState.from(OnDeviceModelStatus.AVAILABLE))
        assertEquals(ModelState.Downloadable, ModelState.from(OnDeviceModelStatus.DOWNLOADABLE))
        assertEquals(ModelState.Downloading(), ModelState.from(OnDeviceModelStatus.DOWNLOADING))
        assertEquals(ModelState.Unavailable, ModelState.from(OnDeviceModelStatus.UNAVAILABLE))
        assertEquals(ModelState.Unavailable, ModelState.from(null))
    }

    @Test fun percent() {
        assertNull(ModelState.percentOf(10, 0))
        assertNull(ModelState.percentOf(10, -1))
        assertEquals(0, ModelState.percentOf(0, 1000))
        assertEquals(42, ModelState.percentOf(420, 1000))
        assertEquals(100, ModelState.percentOf(2000, 1000))
        assertEquals(0, ModelState.percentOf(-5, 1000))
    }

    @Test fun progressText() {
        assertEquals("Downloading the on-device model…", ModelState.progressText(ModelState.Downloading()))
        assertEquals("Downloading the on-device model: 42% (311 MB of 740 MB)",
            ModelState.progressText(ModelState.downloading(311_000_000, 740_000_000)))
        assertEquals("Downloading the on-device model: 7%", ModelState.progressText(ModelState.Downloading(7)))
    }

    @Test fun fraction() {
        assertNull(ModelState.fraction(ModelState.Downloading()))
        assertEquals(0.5f, ModelState.fraction(ModelState.Downloading(50))!!, 0.0001f)
    }

    @Test fun mergeNeverLosesAReadyModel() {
        assertEquals(ModelState.Available, ModelState.merge(ModelState.Available, ModelState.Unavailable))
        assertEquals(ModelState.Downloadable, ModelState.merge(ModelState.Unavailable, ModelState.Downloadable))
        assertEquals(ModelState.Available, ModelState.merge(ModelState.Downloadable, ModelState.Available))
        assertEquals(ModelState.Unavailable, ModelState.merge(ModelState.Checking, ModelState.Unavailable))
    }

    @Test fun mergeKeepsFailureUntilRetry() {
        val f = ModelState.Failed()
        assertEquals(f, ModelState.merge(f, ModelState.Downloadable))
        assertEquals(ModelState.Available, ModelState.merge(f, ModelState.Available))
    }

    @Test fun homeBanner() {
        assertTrue(ModelState.showHomeBanner(ModelState.Downloadable, dismissed = false))
        assertTrue(ModelState.showHomeBanner(ModelState.Downloading(10), dismissed = false))
        assertTrue(ModelState.showHomeBanner(ModelState.Failed(), dismissed = false))
        assertFalse(ModelState.showHomeBanner(ModelState.Downloadable, dismissed = true))
        assertFalse(ModelState.showHomeBanner(ModelState.Available, dismissed = false))
        assertFalse(ModelState.showHomeBanner(ModelState.Unavailable, dismissed = false))
        assertFalse(ModelState.showHomeBanner(ModelState.Checking, dismissed = false))
    }

    @Test fun scanOffer() {
        assertTrue(ModelState.offerOnScan(ModelState.Downloadable))
        assertTrue(ModelState.offerOnScan(ModelState.Downloading()))
        assertTrue(ModelState.offerOnScan(ModelState.Failed()))
        assertFalse(ModelState.offerOnScan(ModelState.Unavailable))
        assertFalse(ModelState.offerOnScan(ModelState.Available))
        assertFalse(ModelState.offerOnScan(ModelState.Checking))
    }
}
