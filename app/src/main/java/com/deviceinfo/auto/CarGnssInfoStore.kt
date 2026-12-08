package com.deviceinfo.auto

import android.location.GnssStatus
import android.os.SystemClock
import java.util.concurrent.CopyOnWriteArrayList

/** GNSS diagnostics owned by the car session, independent of the phone tab lifecycle. */
object CarGnssInfoStore {
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    @Volatile private var current = GnssInfoSnapshot()
    @Volatile private var statusUpdatedAtMs = -1L

    fun addListener(listener: () -> Unit) { listeners.add(listener) }
    fun removeListener(listener: () -> Unit) { listeners.remove(listener) }

    fun snapshot(): GnssInfoSnapshot =
        if (CarScreenRefresh.isFresh(SystemClock.elapsedRealtime(), statusUpdatedAtMs, 15_000L)) {
            current
        } else {
            current.copy(satellitesVisible = null, satellitesUsedInFix = null, frequencyBands = emptyList())
        }

    fun updateStatus(status: GnssStatus) {
        val wasStale = !CarScreenRefresh.isFresh(SystemClock.elapsedRealtime(), statusUpdatedAtMs, 15_000L)
        statusUpdatedAtMs = SystemClock.elapsedRealtime()
        var used = 0
        val bands = linkedSetOf<String>()
        for (index in 0 until status.satelliteCount) {
            if (status.usedInFix(index)) used++
            if (status.hasCarrierFrequencyHz(index)) {
                GnssInfoStore.frequencyBand(status.getCarrierFrequencyHz(index))?.let(bands::add)
            }
        }
        publish(current.copy(
            satellitesVisible = status.satelliteCount,
            satellitesUsedInFix = used,
            frequencyBands = bands.toList(),
        ), force = wasStale)
    }

    fun updateTimeToFirstFix(milliseconds: Int) {
        publish(current.copy(timeToFirstFixMs = milliseconds.takeIf { it >= 0 }))
    }

    fun clear() {
        statusUpdatedAtMs = -1L
        publish(GnssInfoSnapshot())
    }

    private fun publish(next: GnssInfoSnapshot, force: Boolean = false) {
        if (!force && next == current) return
        current = next
        listeners.forEach { it() }
    }
}
