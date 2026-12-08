package com.deviceinfo.auto

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.car.app.hardware.CarHardwareManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CarHardwareConfigurationTest {
    @Test fun mergedManifestContainsLoadableProjectedHardwareBackend() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = context.packageManager.getServiceInfo(
            ComponentName(context, "androidx.car.app.CarAppMetadataHolderService"),
            PackageManager.GET_META_DATA or PackageManager.MATCH_DISABLED_COMPONENTS,
        )
        val name = service.metaData.getString(
            "androidx.car.app.CarAppMetadataHolderService.CAR_HARDWARE_MANAGER",
        )
        assertEquals("androidx.car.app.hardware.ProjectedCarHardwareManager", name)
        assertTrue(CarHardwareManager::class.java.isAssignableFrom(Class.forName(name!!)))
    }
}
