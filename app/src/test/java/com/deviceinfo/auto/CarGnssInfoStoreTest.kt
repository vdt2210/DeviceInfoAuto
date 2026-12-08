package com.deviceinfo.auto

import android.location.GnssStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CarGnssInfoStoreTest {
    @After fun tearDown() {
        CarGnssInfoStore.clear()
        GnssInfoStore.clear()
    }

    @Test fun phoneCleanupDoesNotClearCarDiagnostics() {
        CarGnssInfoStore.updateTimeToFirstFix(1200)
        GnssInfoStore.updateTimeToFirstFix(800)
        GnssInfoStore.clear()
        assertEquals(1200, CarGnssInfoStore.snapshot().timeToFirstFixMs)
        assertEquals(null, GnssInfoStore.snapshot().timeToFirstFixMs)
    }

    @Test fun satelliteChangesNotifyCarWithoutLocationFix() {
        var notifications = 0
        val listener = { notifications++; Unit }
        CarGnssInfoStore.addListener(listener)
        try {
            val status = GnssStatus.Builder().addSatellite(
                GnssStatus.CONSTELLATION_GPS, 1, 30f, 45f, 90f,
                true, true, true, true, 1_575_420_000f, false, 0f,
            ).build()
            CarGnssInfoStore.updateStatus(status)
            assertEquals(1, notifications)
            assertEquals(1, CarGnssInfoStore.snapshot().satellitesVisible)
            assertEquals(1, CarGnssInfoStore.snapshot().satellitesUsedInFix)
            assertEquals(listOf("L1/E1/B1"), CarGnssInfoStore.snapshot().frequencyBands)
            CarGnssInfoStore.updateStatus(status)
            assertEquals(1, notifications)
            CarGnssInfoStore.clear()
            assertEquals(2, notifications)
        } finally {
            CarGnssInfoStore.removeListener(listener)
        }
    }

    @Test fun satelliteStatusExpiresWithoutFurtherCallbacks() {
        val status = GnssStatus.Builder().addSatellite(
            GnssStatus.CONSTELLATION_GPS, 1, 30f, 45f, 90f,
            true, true, true, true, 1_575_420_000f, false, 0f,
        ).build()
        CarGnssInfoStore.updateTimeToFirstFix(1200)
        CarGnssInfoStore.updateStatus(status)
        assertEquals(1, CarGnssInfoStore.snapshot().satellitesVisible)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(16))
        assertEquals(null, CarGnssInfoStore.snapshot().satellitesVisible)
        assertEquals(emptyList<String>(), CarGnssInfoStore.snapshot().frequencyBands)
        assertEquals(1200, CarGnssInfoStore.snapshot().timeToFirstFixMs)
        CarGnssInfoStore.updateStatus(status)
        assertEquals(1, CarGnssInfoStore.snapshot().satellitesVisible)
    }
}
