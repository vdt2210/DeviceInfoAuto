package com.deviceinfo.auto

/** Pure mapping from refresh causes to the phone sections that must be updated. */
internal object SectionRefreshPolicy {
    private val displayUnitSections = setOf(
        DeviceInfoUiShared.Section.BATTERY,
        DeviceInfoUiShared.Section.PROCESSOR,
        DeviceInfoUiShared.Section.SENSORS,
        DeviceInfoUiShared.Section.LOCATION,
        DeviceInfoUiShared.Section.VEHICLE,
    )

    fun usesDisplayUnits(sectionKey: String): Boolean = sectionKey in displayUnitSections

    fun sectionsFor(flags: DeviceInfoUpdateFlags): Set<String> = buildSet {
        if (flags.updateBatteryBroadcast || flags.updateBatteryPoll) {
            add(DeviceInfoUiShared.Section.BATTERY)
        }
        if (flags.updateDisplay) add(DeviceInfoUiShared.Section.DISPLAY)
        if (flags.updateMemory) add(DeviceInfoUiShared.Section.STORAGE_MEMORY)
        if (flags.updateNetwork) {
            add(DeviceInfoUiShared.Section.CONNECTION)
            add(DeviceInfoUiShared.Section.WIRELESS)
        }
        if (flags.updateNetworkPoll) add(DeviceInfoUiShared.Section.WIRELESS)
        if (flags.updateProcessor) add(DeviceInfoUiShared.Section.PROCESSOR)
        if (flags.updateVehicle) add(DeviceInfoUiShared.Section.VEHICLE)
        if (flags.updateLocation) add(DeviceInfoUiShared.Section.LOCATION)
    }
}
