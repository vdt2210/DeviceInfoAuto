package com.deviceinfo.auto

import android.content.Context
import android.location.LocationManager
import android.os.Build

object LocationInfoReader {

    fun read(context: Context): LocationTabSnapshot {
        val lm = context.getSystemService(LocationManager::class.java)
        val gpsEnabled = lm?.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val networkEnabled = lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        val locationEnabled = lm?.let { isLocationEnabled(it) }
        val motion = LocationInfoStore.motionSnapshot()
        val deviceHeading = DeviceHeadingStore.snapshot()
        val (googleStatus, googleFix) = GooglePlayServicesLocationStore.snapshot()
        return motion.copy(
            locationEnabled = locationEnabled,
            gpsEnabled = gpsEnabled,
            networkEnabled = networkEnabled,
            deviceHeadingDegrees = deviceHeading.degrees,
            hasDeviceHeading = deviceHeading.degrees != null,
            deviceHeadingAccuracy = deviceHeading.accuracy,
            deviceHeadingSource = deviceHeading.source,
            gnss = GnssInfoStore.snapshot(),
            googlePlayServicesLocationStatus = googleStatus,
            googlePlayServicesFix = googleFix,
        )
    }

    private fun isLocationEnabled(lm: LocationManager): Boolean = lm.isLocationEnabled
}
