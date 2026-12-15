package com.deviceinfo.auto

internal data class CarScreenRowModel(
    val title: String,
    val texts: List<String>,
    val iconResId: Int,
    val targetSection: Int? = null,
)

internal data class CarScreenSectionModel(
    val title: String,
    val rows: List<CarScreenRowModel>,
)

internal data class CarScreenRenderModel(
    val title: String,
    val sections: List<CarScreenSectionModel>,
)

internal object CarScreenContentLimiter {
    fun pageCount(model: CarScreenRenderModel, maxRows: Int): Int {
        val size = maxRows.coerceAtLeast(1)
        val rows = model.sections.sumOf { it.rows.size }
        return ((rows + size - 1) / size).coerceAtLeast(1)
    }

    fun page(model: CarScreenRenderModel, maxRows: Int, index: Int): CarScreenRenderModel {
        val size = maxRows.coerceAtLeast(1)
        var skip = index.coerceIn(0, pageCount(model, size) - 1) * size
        val remaining = model.sections.mapNotNull { section ->
            val rows = section.rows.drop(skip.coerceAtMost(section.rows.size))
            skip = (skip - section.rows.size).coerceAtLeast(0)
            section.copy(rows = rows).takeIf { rows.isNotEmpty() }
        }
        return limit(model.copy(sections = remaining), size)
    }

    fun limit(model: CarScreenRenderModel, maxRows: Int): CarScreenRenderModel {
        var remaining = maxRows.coerceAtLeast(0)
        val sections = buildList {
            model.sections.forEach { section ->
                if (remaining == 0) return@forEach
                val rows = section.rows.take(remaining)
                if (rows.isNotEmpty()) add(section.copy(rows = rows))
                remaining -= rows.size
            }
        }
        return model.copy(sections = sections)
    }
}

/** Pure refresh decisions kept separate from Android scheduling for unit testing. */
internal object CarScreenRefresh {
    fun isFresh(nowMs: Long, updatedAtMs: Long, maxAgeMs: Long): Boolean =
        updatedAtMs >= 0L && nowMs >= updatedAtMs && nowMs - updatedAtMs <= maxAgeMs

    fun delayUntilAllowed(nowMs: Long, lastRefreshAtMs: Long, minimumIntervalMs: Long): Long {
        if (lastRefreshAtMs <= 0L) return 0L
        return (minimumIntervalMs - (nowMs - lastRefreshAtMs)).coerceAtLeast(0L)
    }

    fun shouldRefresh(
        displayed: CarScreenRenderModel?,
        candidate: CarScreenRenderModel,
        force: Boolean,
    ): Boolean = force || displayed != candidate
}
