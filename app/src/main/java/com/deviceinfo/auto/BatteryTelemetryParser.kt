package com.deviceinfo.auto

import kotlin.math.round

/** Normalizes vendor battery telemetry into bounded values used by the UI. */
internal object BatteryTelemetryParser {
    private const val MIN_PLAUSIBLE_CAPACITY_MICRO_AH = 100_000L
    private const val MAX_PLAUSIBLE_CAPACITY_MICRO_AH = 100_000_000L
    private const val MAX_PLAUSIBLE_CYCLE_COUNT = 1_000_000L

    /** Many HALs return mAh (for example 4500) instead of µAh (4_500_000). */
    fun normalizeCapacityToMicroAh(raw: Long): Long? {
        if (raw <= 0L) return null
        val candidates = buildList {
            add(raw)
            if (raw in 100L..100_000L) add(raw * 1_000L)
            if (raw > MAX_PLAUSIBLE_CAPACITY_MICRO_AH) add(raw / 1_000L)
            if (raw > 100_000_000_000L) add(raw / 1_000_000L)
        }
        return candidates.firstOrNull(::isPlausibleCapacityMicroAh)
    }

    fun parseCapacityMicroAh(text: String): Long? {
        val trimmed = text.trim()
        trimmed.toLongOrNull()?.let { return normalizeCapacityToMicroAh(it) }
        val rounded = trimmed.toDoubleOrNull()
            ?.takeIf { it > 0.0 }
            ?.let { round(it).toLong() }
            ?: return null
        return normalizeCapacityToMicroAh(rounded)
    }

    fun parseCycleCount(text: String): Int? {
        val value = text.trim().toLongOrNull() ?: return null
        return value.takeIf { it in 0L..MAX_PLAUSIBLE_CYCLE_COUNT }?.toInt()
    }

    private fun isPlausibleCapacityMicroAh(value: Long): Boolean =
        value in MIN_PLAUSIBLE_CAPACITY_MICRO_AH..MAX_PLAUSIBLE_CAPACITY_MICRO_AH
}
