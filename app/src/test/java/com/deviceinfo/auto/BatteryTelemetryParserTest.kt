package com.deviceinfo.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryTelemetryParserTest {

    @Test
    fun normalizeCapacity_acceptsMicroAhAndConvertsCommonVendorUnits() {
        assertEquals(4_500_000L, BatteryTelemetryParser.normalizeCapacityToMicroAh(4_500_000L))
        assertEquals(4_500_000L, BatteryTelemetryParser.normalizeCapacityToMicroAh(4_500L))
        assertEquals(4_500_000L, BatteryTelemetryParser.normalizeCapacityToMicroAh(4_500_000_000L))
        assertEquals(
            4_500_000L,
            BatteryTelemetryParser.normalizeCapacityToMicroAh(4_500_000_000_000L),
        )
    }

    @Test
    fun normalizeCapacity_rejectsMissingNoiseAndImplausibleValues() {
        assertNull(BatteryTelemetryParser.normalizeCapacityToMicroAh(0L))
        assertNull(BatteryTelemetryParser.normalizeCapacityToMicroAh(-1L))
        assertNull(BatteryTelemetryParser.normalizeCapacityToMicroAh(99L))
    }

    @Test
    fun parseCapacity_handlesWhitespaceAndDecimalSysfsValues() {
        assertEquals(4_500_000L, BatteryTelemetryParser.parseCapacityMicroAh(" 4500 \n"))
        assertEquals(4_500_000L, BatteryTelemetryParser.parseCapacityMicroAh("4500.5"))
        assertEquals(4_501_000L, BatteryTelemetryParser.parseCapacityMicroAh("4500.6"))
        assertNull(BatteryTelemetryParser.parseCapacityMicroAh("unknown"))
    }

    @Test
    fun parseCycleCount_enforcesTelemetryBounds() {
        assertEquals(0, BatteryTelemetryParser.parseCycleCount(" 0 "))
        assertEquals(750, BatteryTelemetryParser.parseCycleCount("750\n"))
        assertNull(BatteryTelemetryParser.parseCycleCount("-1"))
        assertNull(BatteryTelemetryParser.parseCycleCount("1000001"))
        assertNull(BatteryTelemetryParser.parseCycleCount("not-a-number"))
    }
}
