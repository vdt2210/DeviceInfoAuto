package com.deviceinfo.auto

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
/** Raw vehicle telemetry from [VehicleInfoCarCollector] while the car app session is active. */
data class VehicleHardwareSnapshot(
    val make: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val speedDisplayMps: Float? = null,
    val speedRawMps: Float? = null,
    val fuelVolumePercent: Float? = null,
    val evBatteryPercent: Float? = null,
    val fuelLevelLow: Boolean? = null,
    val rangeRemainingMeters: Int? = null,
    val odometerMeters: Long? = null,
    val fuelTypes: List<Int> = emptyList(),
    val evConnectorTypes: List<Int> = emptyList(),
    val speedUpdatedAtMs: Long = -1L,
    val energyUpdatedAtMs: Long = -1L,
    val lastUpdatedAtMs: Long = 0L,
    val hardwareActive: Boolean = false,
)

/**
 * In-memory bridge: [VehicleInfoCarCollector] (AA session) writes, phone vehicle tab reads.
 * Listeners push UI updates — no phone-side polling.
 */
object VehicleInfoStore {
    private val hardware = AtomicReference(VehicleHardwareSnapshot())
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val carSessionActive = AtomicBoolean(false)

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    fun update(transform: (VehicleHardwareSnapshot) -> VehicleHardwareSnapshot) {
        hardware.updateAndGet(transform)
        listeners.forEach { it.invoke() }
    }

    fun snapshot(): VehicleHardwareSnapshot = hardware.get()

    /** Process-local lease: abnormal process death can never leave a persisted active session behind. */
    fun setCarAppSessionActive(active: Boolean) {
        carSessionActive.set(active)
        listeners.forEach { it.invoke() }
    }

    fun isCarAppSessionActive(): Boolean = carSessionActive.get()

    fun clear() {
        hardware.set(VehicleHardwareSnapshot())
        listeners.forEach { it.invoke() }
    }
}
