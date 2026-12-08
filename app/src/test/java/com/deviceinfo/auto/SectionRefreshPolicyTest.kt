package com.deviceinfo.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionRefreshPolicyTest {

    @Test
    fun sectionsFor_mapsEveryRefreshCauseWithoutDuplicates() {
        val sections = SectionRefreshPolicy.sectionsFor(
            DeviceInfoUpdateFlags(
                updateBatteryBroadcast = true,
                updateBatteryPoll = true,
                updateNetworkPoll = true,
                updateMemory = true,
                updateProcessor = true,
                updateNetwork = true,
                updateDisplay = true,
                updateVehicle = true,
                updateLocation = true,
            ),
        )

        assertEquals(
            setOf(
                DeviceInfoUiShared.Section.BATTERY,
                DeviceInfoUiShared.Section.DISPLAY,
                DeviceInfoUiShared.Section.STORAGE_MEMORY,
                DeviceInfoUiShared.Section.CONNECTION,
                DeviceInfoUiShared.Section.WIRELESS,
                DeviceInfoUiShared.Section.PROCESSOR,
                DeviceInfoUiShared.Section.VEHICLE,
                DeviceInfoUiShared.Section.LOCATION,
            ),
            sections,
        )
    }

    @Test
    fun sectionsFor_networkPoll_onlyUpdatesWireless() {
        assertEquals(
            setOf(DeviceInfoUiShared.Section.WIRELESS),
            SectionRefreshPolicy.sectionsFor(DeviceInfoUpdateFlags(updateNetworkPoll = true)),
        )
        assertTrue(SectionRefreshPolicy.sectionsFor(DeviceInfoUpdateFlags()).isEmpty())
    }

    @Test
    fun displayUnitSections_excludesSectionsWithRawValuesOnly() {
        assertTrue(SectionRefreshPolicy.usesDisplayUnits(DeviceInfoUiShared.Section.BATTERY))
        assertTrue(SectionRefreshPolicy.usesDisplayUnits(DeviceInfoUiShared.Section.LOCATION))
        assertTrue(SectionRefreshPolicy.usesDisplayUnits(DeviceInfoUiShared.Section.VEHICLE))
        assertFalse(SectionRefreshPolicy.usesDisplayUnits(DeviceInfoUiShared.Section.DISPLAY))
        assertFalse(SectionRefreshPolicy.usesDisplayUnits(DeviceInfoUiShared.Section.CONNECTION))
    }
}
