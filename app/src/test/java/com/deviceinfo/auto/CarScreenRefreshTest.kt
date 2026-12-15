package com.deviceinfo.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarScreenRefreshTest {
    private val row = CarScreenRowModel("Speed", listOf("10 km/h"), 1)
    private val model = CarScreenRenderModel(
        title = "Device Info",
        sections = listOf(CarScreenSectionModel("Vehicle", listOf(row))),
    )

    @Test
    fun delayUntilAllowed_enforcesSingleGlobalInterval() {
        assertEquals(0L, CarScreenRefresh.delayUntilAllowed(1_000L, 0L, 2_000L))
        assertEquals(1_500L, CarScreenRefresh.delayUntilAllowed(10_500L, 10_000L, 2_000L))
        assertEquals(0L, CarScreenRefresh.delayUntilAllowed(12_000L, 10_000L, 2_000L))
    }

    @Test
    fun shouldRefresh_comparesRenderedTextAndIcons() {
        assertFalse(CarScreenRefresh.shouldRefresh(model, model.copy(), force = false))
        assertTrue(
            CarScreenRefresh.shouldRefresh(
                model,
                model.copy(
                    sections = listOf(
                        CarScreenSectionModel(
                            "Vehicle",
                            listOf(row.copy(texts = listOf("12 km/h"))),
                        ),
                    ),
                ),
                force = false,
            ),
        )
        assertTrue(
            CarScreenRefresh.shouldRefresh(
                model,
                model.copy(sections = listOf(CarScreenSectionModel("Vehicle", listOf(row.copy(iconResId = 2))))),
                force = false,
            ),
        )
    }

    @Test
    fun shouldRefresh_manualRefreshCanForceUnchangedModel() {
        assertTrue(CarScreenRefresh.shouldRefresh(model, model, force = true))
    }

    @Test
    fun renderModel_keepsMissingRowsInStableOrder() {
        val missing = row.copy(title = "Fuel", texts = listOf("-"), iconResId = 2)
        val before = model.copy(
            sections = listOf(CarScreenSectionModel("Vehicle", listOf(row, missing))),
        )
        val after = before.copy(
            sections = listOf(
                CarScreenSectionModel(
                    "Vehicle",
                    listOf(row, missing.copy(texts = listOf("50%"))),
                ),
            ),
        )

        assertEquals(
            before.sections.map { section -> section.rows.map { it.title } },
            after.sections.map { section -> section.rows.map { it.title } },
        )
        assertEquals(before.sections.sumOf { it.rows.size }, after.sections.sumOf { it.rows.size })
    }

    @Test
    fun contentLimiter_keepsHighestPriorityRowsAcrossSections() {
        val overview = CarScreenSectionModel(
            "Device",
            (1..6).map { index -> row.copy(title = "Device $index") },
        )
        val details = CarScreenSectionModel(
            "Battery",
            listOf(row.copy(title = "Health")),
        )

        val limited = CarScreenContentLimiter.limit(
            model.copy(sections = listOf(overview, details)),
            maxRows = 6,
        )

        assertEquals(listOf("Device"), limited.sections.map { it.title })
        assertEquals((1..6).map { "Device $it" }, limited.sections.single().rows.map { it.title })
    }

    @Test
    fun pagesPreserveEveryRowAndSectionOrderWithinHostLimit() {
        val source = model.copy(sections = listOf(
            CarScreenSectionModel("Device", (1..6).map { row.copy(title = "Device $it") }),
            CarScreenSectionModel("Location", (1..11).map { row.copy(title = "Location $it") }),
            CarScreenSectionModel("Vehicle", (1..7).map { row.copy(title = "Vehicle $it") }),
        ))
        val pages = (0 until CarScreenContentLimiter.pageCount(source, 6)).map {
            CarScreenContentLimiter.page(source, 6, it)
        }
        assertEquals(4, pages.size)
        assertTrue(pages.all { it.sections.sumOf { section -> section.rows.size } <= 6 })
        assertEquals(source.sections.flatMap { it.rows }, pages.flatMap { page -> page.sections.flatMap { it.rows } })
        assertEquals(listOf("Location", "Vehicle"), pages[2].sections.map { it.title })
    }

    @Test
    fun pagesClampOutOfRangeIndicesAndEmptyModels() {
        assertEquals(model, CarScreenContentLimiter.page(model, 0, -1))
        assertEquals(model, CarScreenContentLimiter.page(model, 1, 100))
        val empty = model.copy(sections = emptyList())
        assertEquals(1, CarScreenContentLimiter.pageCount(empty, 6))
        assertEquals(empty, CarScreenContentLimiter.page(empty, 6, 100))
    }

    @Test
    fun freshnessRejectsMissingExpiredAndFutureTimestamps() {
        assertFalse(CarScreenRefresh.isFresh(20_000, -1, 15_000))
        assertTrue(CarScreenRefresh.isFresh(15_000, 0, 15_000))
        assertFalse(CarScreenRefresh.isFresh(15_001, 0, 15_000))
        assertFalse(CarScreenRefresh.isFresh(10_000, 10_001, 15_000))
    }
}
