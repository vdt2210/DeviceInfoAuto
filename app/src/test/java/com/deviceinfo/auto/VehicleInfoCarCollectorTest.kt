package com.deviceinfo.auto

import android.content.Context
import androidx.car.app.CarContext
import androidx.car.app.HostDispatcher
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.info.Mileage
import androidx.car.app.hardware.info.Speed
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VehicleInfoCarCollectorTest {
    private class Owner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    private class TestCarContext(owner: Owner) : CarContext(owner.lifecycle, HostDispatcher()) {
        init { attachBaseContext(ApplicationProvider.getApplicationContext<Context>()) }
    }

    private fun collector(): VehicleInfoCarCollector {
        val constructor = VehicleInfoCarCollector::class.java.getDeclaredConstructor(CarContext::class.java)
        constructor.isAccessible = true
        return constructor.newInstance(TestCarContext(Owner()))
    }

    @After
    fun tearDown() {
        VehicleInfoStore.setCarAppSessionActive(false)
        VehicleInfoStore.clear()
        CarLocationStore.clear()
        CarGnssInfoStore.clear()
    }

    private fun register(collector: VehicleInfoCarCollector, name: String, remove: (() -> Unit)? = null, add: () -> Unit) {
        val method = VehicleInfoCarCollector::class.java.getDeclaredMethod(
            "register", String::class.java, Function0::class.java, Function0::class.java,
        )
        method.isAccessible = true
        method.invoke(collector, name, remove, add)
    }

    @Test
    fun sessionLifecycleStartsStopsAndRestartsCollector() {
        val owner = Owner()
        val carContext = TestCarContext(owner)
        owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        VehicleInfoCarCollector.attach(carContext, owner)
        org.junit.Assert.assertFalse(VehicleInfoStore.isCarAppSessionActive())
        try {
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
            org.junit.Assert.assertTrue(VehicleInfoStore.isCarAppSessionActive())
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            org.junit.Assert.assertFalse(VehicleInfoStore.isCarAppSessionActive())
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
            org.junit.Assert.assertTrue(VehicleInfoStore.isCarAppSessionActive())
        } finally {
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        org.junit.Assert.assertFalse(VehicleInfoStore.isCarAppSessionActive())
    }

    @Test
    fun failedStreamDoesNotBlockOthersAndCanRetry() {
        val collector = collector()
        var successful = 0
        register(collector, "blocked") { throw SecurityException("Denied") }
        register(collector, "working") { successful++ }
        register(collector, "blocked") { successful++ }
        register(collector, "working") { successful++ }
        assertEquals(2, successful)
    }

    @Test
    fun cleanupFailureDoesNotPreventOtherCleanupOrStoreClear() {
        val collector = collector()
        var removed = 0
        register(collector, "working", { removed++ }) {}
        register(collector, "broken", { throw IllegalStateException("Host disconnected") }) {}
        val started = VehicleInfoCarCollector::class.java.getDeclaredField("started")
        started.isAccessible = true
        started.setBoolean(collector, true)
        VehicleInfoStore.update { it.copy(make = "Old") }
        collector.stop()
        assertEquals(1, removed)
        assertEquals(VehicleHardwareSnapshot(), VehicleInfoStore.snapshot())
    }

    @Test
    fun reverseSpeed_isStoredAndDisplayedWithItsSign() {
        val collector = collector()
        val speed = Speed.Builder()
            .setDisplaySpeedMetersPerSecond(CarValue(-10f, 1L, CarValue.STATUS_SUCCESS))
            .setRawSpeedMetersPerSecond(CarValue(-10.5f, 1L, CarValue.STATUS_SUCCESS))
            .build()
        val method = VehicleInfoCarCollector::class.java.getDeclaredMethod("applySpeed", Speed::class.java)
        method.isAccessible = true
        method.invoke(collector, speed)
        val snapshot = VehicleInfoStore.snapshot()
        assertEquals(-10f, snapshot.speedDisplayMps)
        assertEquals(-10.5f, snapshot.speedRawMps)
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppPreferences(context).setUnitMode(AppPreferences.UnitMode.METRIC)
        try {
            VehicleInfoStore.setCarAppSessionActive(true)
            assertEquals("-36 km/h", VehicleInfoReader.read(context).speedDisplay)
        } finally {
            AppPreferences(context).resetToDefaults()
        }
    }

    @Test
    fun mileageApiKilometersAreStoredAsMeters() {
        val collector = collector()
        val mileage = Mileage.Builder()
            .setOdometerMeters(CarValue(12345.5f, 1L, CarValue.STATUS_SUCCESS))
            .build()
        val method = VehicleInfoCarCollector::class.java.getDeclaredMethod("applyMileage", Mileage::class.java)
        method.isAccessible = true
        method.invoke(collector, mileage)
        assertEquals(12_345_500L, VehicleInfoStore.snapshot().odometerMeters)
    }
}
