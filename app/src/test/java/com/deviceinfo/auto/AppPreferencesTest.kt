package com.deviceinfo.auto

import android.content.Context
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
class AppPreferencesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = AppPreferences(context)

    @After
    fun tearDown() {
        prefs.persistSettings("", AppPreferences.ThemeMode.SYSTEM, AppPreferences.UnitMode.AUTO)
        context.getSharedPreferences("device_info_prefs", Context.MODE_PRIVATE)
            .edit()
            .remove("vehicle_units")
            .apply()
    }

    @Test
    fun persistSettings_updatesAllValuesInOneTransaction() {
        prefs.persistSettings(
            "vi",
            AppPreferences.ThemeMode.DARK,
            AppPreferences.UnitMode.IMPERIAL,
        )

        assertEquals("vi", prefs.getLanguageTag())
        assertEquals(AppPreferences.ThemeMode.DARK, prefs.getThemeMode())
        assertEquals(AppPreferences.UnitMode.IMPERIAL, prefs.getUnitMode())
    }

    @Test
    fun resetToDefaults_clearsEveryUserSetting() {
        prefs.persistSettings(
            "vi",
            AppPreferences.ThemeMode.DARK,
            AppPreferences.UnitMode.IMPERIAL,
        )

        prefs.resetToDefaults()

        assertTrue(prefs.getLanguageTag().isEmpty())
        assertEquals(AppPreferences.ThemeMode.SYSTEM, prefs.getThemeMode())
        assertEquals(AppPreferences.UnitMode.AUTO, prefs.getUnitMode())
    }

    @Test
    fun legacyVehicleUnits_areReadThenRemovedByAtomicPersistence() {
        val raw = context.getSharedPreferences("device_info_prefs", Context.MODE_PRIVATE)
        raw.edit().remove("unit_mode").putString("vehicle_units", "imperial").commit()
        assertEquals(AppPreferences.UnitMode.IMPERIAL, prefs.getUnitMode())

        prefs.persistSettings("", AppPreferences.ThemeMode.SYSTEM, AppPreferences.UnitMode.METRIC)

        assertEquals(AppPreferences.UnitMode.METRIC, prefs.getUnitMode())
        assertTrue(!raw.contains("vehicle_units"))
    }
}
