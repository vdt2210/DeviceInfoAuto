package com.deviceinfo.auto

import java.util.concurrent.atomic.AtomicReference

data class DeviceHeadingSnapshot(
    val degrees: Float? = null,
    val accuracy: Int? = null,
    val source: DeviceHeadingSource? = null,
)

/** Latest orientation-derived device heading, independent from GPS movement bearing. */
object DeviceHeadingStore {

    private val state = AtomicReference(DeviceHeadingSnapshot())

    fun update(degrees: Float, headingSource: DeviceHeadingSource) {
        state.updateAndGet {
            it.copy(
                degrees = degrees.takeIf { it.isFinite() },
                source = headingSource,
            )
        }
    }

    fun snapshot(): DeviceHeadingSnapshot = state.get()

    fun updateAccuracy(sensorAccuracy: Int) {
        state.updateAndGet { it.copy(accuracy = sensorAccuracy) }
    }

    fun clear() {
        state.set(DeviceHeadingSnapshot())
    }
}

enum class DeviceHeadingSource {
    ROTATION_VECTOR,
    ACCELEROMETER_MAGNETIC_FIELD,
}
