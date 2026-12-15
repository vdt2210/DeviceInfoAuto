package com.deviceinfo.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceHeadingStoreTest {

    @Test
    fun snapshot_isImmutableAndContainsOneConsistentState() {
        DeviceHeadingStore.clear()
        DeviceHeadingStore.updateAccuracy(3)
        DeviceHeadingStore.update(123f, DeviceHeadingSource.ROTATION_VECTOR)

        val snapshot = DeviceHeadingStore.snapshot()
        DeviceHeadingStore.update(234f, DeviceHeadingSource.ACCELEROMETER_MAGNETIC_FIELD)

        assertEquals(123f, snapshot.degrees)
        assertEquals(3, snapshot.accuracy)
        assertEquals(DeviceHeadingSource.ROTATION_VECTOR, snapshot.source)
    }

    @Test
    fun clear_replacesWholeSnapshot() {
        DeviceHeadingStore.updateAccuracy(2)
        DeviceHeadingStore.update(45f, DeviceHeadingSource.ROTATION_VECTOR)

        DeviceHeadingStore.clear()

        val snapshot = DeviceHeadingStore.snapshot()
        assertNull(snapshot.degrees)
        assertNull(snapshot.accuracy)
        assertNull(snapshot.source)
    }
}
