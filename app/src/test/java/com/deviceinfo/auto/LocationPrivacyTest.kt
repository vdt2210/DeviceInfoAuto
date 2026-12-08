package com.deviceinfo.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class LocationPrivacyTest {

    @Test
    fun withoutLocationData_preservesProviderStateAndClearsSensitiveSnapshots() {
        val source = emptyDeviceInfo(
            locationTab = LocationTabSnapshot(
                locationEnabled = true,
                gpsEnabled = true,
                networkEnabled = false,
                deviceHeadingDegrees = 90f,
                hasDeviceHeading = true,
                deviceHeadingAccuracy = 3,
                deviceHeadingSource = DeviceHeadingSource.ROTATION_VECTOR,
                gnss = GnssInfoSnapshot(satellitesVisible = 8),
                googlePlayServicesLocationStatus = GooglePlayServicesLocationStatus.AVAILABLE,
                googlePlayServicesFix = LocationFixSnapshot(latitude = 10.0, hasFix = true),
                gpsFix = LocationFixSnapshot(latitude = 11.0, hasFix = true),
                networkFix = LocationFixSnapshot(latitude = 12.0, hasFix = true),
            ),
        )

        val cleared = DeviceInfoProvider.run { source.withoutLocationData() }.locationTab

        assertEquals(true, cleared.locationEnabled)
        assertEquals(true, cleared.gpsEnabled)
        assertEquals(false, cleared.networkEnabled)
        assertNull(cleared.deviceHeadingDegrees)
        assertFalse(cleared.hasDeviceHeading)
        assertEquals(GnssInfoSnapshot(), cleared.gnss)
        assertEquals(GooglePlayServicesLocationStatus.WAITING, cleared.googlePlayServicesLocationStatus)
        assertEquals(LocationFixSnapshot(), cleared.googlePlayServicesFix)
        assertEquals(LocationFixSnapshot(), cleared.gpsFix)
        assertEquals(LocationFixSnapshot(), cleared.networkFix)
    }
}
