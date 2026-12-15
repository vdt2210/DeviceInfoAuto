package com.deviceinfo.auto

import android.view.View
import android.widget.Button
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsActivitySmokeTest {

    @Test
    fun launch_displaysBasicControls() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<View>(R.id.root).isShown)
                assertEquals(3, activity.findViewById<Spinner>(R.id.spinner_language).count)
                assertValidSelection(activity.findViewById(R.id.radio_theme))
                assertValidSelection(activity.findViewById(R.id.radio_units))
                assertNotNull(activity.findViewById<View>(R.id.button_reset_defaults))
            }
        }
    }

    @Test
    fun recreate_restoresSelectionsAndControls() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            var languagePosition = 0
            var themeId = View.NO_ID
            var unitsId = View.NO_ID
            scenario.onActivity { activity ->
                languagePosition = activity.findViewById<Spinner>(R.id.spinner_language).selectedItemPosition
                themeId = activity.findViewById<RadioGroup>(R.id.radio_theme).checkedRadioButtonId
                unitsId = activity.findViewById<RadioGroup>(R.id.radio_units).checkedRadioButtonId
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                assertEquals(languagePosition, activity.findViewById<Spinner>(R.id.spinner_language).selectedItemPosition)
                assertEquals(themeId, activity.findViewById<RadioGroup>(R.id.radio_theme).checkedRadioButtonId)
                assertEquals(unitsId, activity.findViewById<RadioGroup>(R.id.radio_units).checkedRadioButtonId)
                assertTrue(activity.findViewById<View>(R.id.root).isShown)
            }
        }
    }

    @Test
    fun permissionUi_matchesCurrentPermissionStateWithoutOpeningSystemDialog() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity { activity ->
                val allGranted = SensitivePermissions.allGranted(activity)
                val status = activity.findViewById<TextView>(R.id.text_permissions_status)
                val request = activity.findViewById<Button>(R.id.button_request_permissions)

                assertFalse(status.text.isNullOrBlank())
                assertEquals(!allGranted, request.isEnabled)
            }
        }
    }

    private fun assertValidSelection(group: RadioGroup) {
        assertTrue(group.checkedRadioButtonId != View.NO_ID)
    }
}
