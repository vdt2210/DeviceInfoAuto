package com.deviceinfo.auto

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VehicleInfoStoreTest {
    @After
    fun tearDown() {
        VehicleInfoStore.setCarAppSessionActive(false)
        VehicleInfoStore.clear()
    }

    @Test
    fun sessionLease_isActiveOnlyInsideCurrentProcessLifecycle() {
        VehicleInfoStore.setCarAppSessionActive(false)
        assertFalse(VehicleInfoStore.isCarAppSessionActive())

        VehicleInfoStore.setCarAppSessionActive(true)
        assertTrue(VehicleInfoStore.isCarAppSessionActive())

        VehicleInfoStore.setCarAppSessionActive(false)
        assertFalse(VehicleInfoStore.isCarAppSessionActive())
    }

    @Test
    fun updateAndClear_publishSnapshotsAndNotifyOnlyRegisteredListeners() {
        var notifications = 0
        val listener = { notifications += 1 }
        VehicleInfoStore.addListener(listener)

        VehicleInfoStore.update { it.copy(make = "Example", hardwareActive = true) }
        assertEquals("Example", VehicleInfoStore.snapshot().make)
        assertTrue(VehicleInfoStore.snapshot().hardwareActive)
        assertEquals(1, notifications)

        VehicleInfoStore.clear()
        assertEquals(VehicleHardwareSnapshot(), VehicleInfoStore.snapshot())
        assertEquals(2, notifications)

        VehicleInfoStore.removeListener(listener)
        VehicleInfoStore.update { it.copy(model = "Ignored") }
        assertEquals(2, notifications)
    }
}
