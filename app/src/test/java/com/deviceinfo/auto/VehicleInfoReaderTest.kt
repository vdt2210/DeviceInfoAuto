package com.deviceinfo.auto

import android.content.Context
import androidx.car.app.connection.CarConnection
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VehicleInfoReaderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() = reset()

    @After
    fun tearDown() = reset()

    private fun reset() {
        VehicleConnectionState.update(CarConnection.CONNECTION_TYPE_NOT_CONNECTED)
        VehicleInfoStore.setCarAppSessionActive(false)
        VehicleInfoStore.clear()
    }

    @Test
    fun activeSessionDisplaysVehicleDataWithoutPhoneConnectionObserver() {
        VehicleInfoStore.setCarAppSessionActive(true)
        VehicleInfoStore.update { it.copy(make = "Example", speedDisplayMps = 10f, lastUpdatedAtMs = 123L) }

        val result = VehicleInfoReader.read(context)

        assertTrue(result.dataRowsVisible)
        assertEquals("Example", result.make)
        assertEquals(MeasurementUnits.speed(context, 10f), result.speedDisplay)
        assertEquals(context.getString(R.string.vehicle_data_live), result.dataStatus)
    }

    @Test
    fun startingSessionWithoutDataRemainsWaiting() {
        VehicleInfoStore.setCarAppSessionActive(true)

        val result = VehicleInfoReader.read(context)

        assertTrue(result.dataRowsVisible)
        assertEquals(context.getString(R.string.vehicle_data_waiting), result.dataStatus)
    }

    @Test
    fun staleHardwareWithoutActiveSessionDoesNotAppearConnected() {
        VehicleInfoStore.update { it.copy(make = "Old session", hardwareActive = true, lastUpdatedAtMs = 123L) }

        val result = VehicleInfoReader.read(context)

        assertFalse(result.dataRowsVisible)
        assertEquals(context.getString(R.string.vehicle_data_connect_aa), result.dataStatus)
    }

    @Test
    fun connectedPhoneWithoutCarAppSessionRequestsOpeningApp() {
        VehicleConnectionState.update(CarConnection.CONNECTION_TYPE_PROJECTION)

        val result = VehicleInfoReader.read(context)

        assertFalse(result.dataRowsVisible)
        assertEquals(context.getString(R.string.vehicle_data_open_aa_app), result.dataStatus)
    }
}
