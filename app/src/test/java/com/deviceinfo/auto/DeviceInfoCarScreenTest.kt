package com.deviceinfo.auto

import android.content.Context
import android.os.SystemClock
import androidx.car.app.CarContext
import androidx.car.app.HostDispatcher
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeviceInfoCarScreenTest {
    private class Owner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    private class TestCarContext(owner: Owner) : CarContext(owner.lifecycle, HostDispatcher()) {
        init { attachBaseContext(ApplicationProvider.getApplicationContext<Context>()) }
    }

    private fun rows(template: ListTemplate): List<Row> =
        template.sectionedLists.flatMap { it.itemList.items }.map { it as Row }

    @After fun tearDown() {
        VehicleInfoStore.setCarAppSessionActive(false)
        VehicleInfoStore.clear()
        CarLocationStore.clear()
        CarGnssInfoStore.clear()
    }

    @Test fun overflowShowsEveryGroupAsBrowsableDestination() {
        val screen = DeviceInfoScreen(TestCarContext(Owner()))
        val template = screen.onGetTemplate() as ListTemplate
        assertEquals(5, rows(template).size)
        assertTrue(rows(template).all { it.isBrowsable && it.onClickDelegate != null })
    }

    @Test fun vehicleRowsStayFixedAndTemplateUsesLatestStoreValues() {
        val context = TestCarContext(Owner())
        val screen = DeviceInfoScreen(context, sectionIndex = 3)
        VehicleInfoStore.setCarAppSessionActive(true)
        val before = rows(screen.onGetTemplate() as ListTemplate)
        VehicleInfoStore.update { it.copy(speedDisplayMps = 10f, speedUpdatedAtMs = SystemClock.elapsedRealtime()) }
        // Queue an invalidation using the first value, then deliver a newer callback before the host asks.
        val dirty = DeviceInfoScreen::class.java.getDeclaredField("refreshDirty").apply { isAccessible = true }
        dirty.setBoolean(screen, true)
        val runnable = DeviceInfoScreen::class.java.getDeclaredField("coalescedInvalidateRunnable").apply { isAccessible = true }
        (runnable.get(screen) as Runnable).run()
        VehicleInfoStore.update { it.copy(speedDisplayMps = 20f, speedUpdatedAtMs = SystemClock.elapsedRealtime()) }
        val template = screen.onGetTemplate() as ListTemplate
        val after = rows(template)
        assertEquals(before.map { it.title.toString() }, after.map { it.title.toString() })
        val localized = AppPreferences.localizedContext(context)
        assertEquals(MeasurementUnits.speed(localized, 20f), after.first().texts.single().toString())
        // Refresh and Next both survive in the same header and meet the action limit.
        assertEquals(2, template.header!!.endHeaderActions.size)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(16))
        assertEquals("-", rows(screen.onGetTemplate() as ListTemplate).first().texts.single().toString())
    }
}
