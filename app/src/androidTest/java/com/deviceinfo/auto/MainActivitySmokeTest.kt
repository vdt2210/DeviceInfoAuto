package com.deviceinfo.auto

import android.Manifest
import android.os.Build
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.rule.GrantPermissionRule
import androidx.viewpager2.widget.ViewPager2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainActivitySmokeTest {

    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(*runtimePermissions())

    @Test
    fun launch_displaysCoreNavigationWithoutHardwareData() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<View>(R.id.root)
                val pager = activity.findViewById<ViewPager2>(R.id.pager)

                assertNotNull(root)
                assertTrue(root.isShown)
                assertNotNull(activity.findViewById<View>(R.id.toolbar))
                assertNotNull(activity.findViewById<View>(R.id.section_navigation))
                assertEquals(View.VISIBLE, pager.visibility)
            }
        }
    }

    @Test
    fun recreate_preservesAValidSelectedPage() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var selectedPage = 0
            scenario.onActivity { activity ->
                selectedPage = activity.findViewById<ViewPager2>(R.id.pager).currentItem
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                val pager = activity.findViewById<ViewPager2>(R.id.pager)
                assertEquals(selectedPage, pager.currentItem)
                assertEquals(View.VISIBLE, pager.visibility)
                assertTrue(activity.findViewById<View>(R.id.root).isShown)
            }
        }
    }

    private fun runtimePermissions(): Array<String> = buildList {
        add(Manifest.permission.READ_PHONE_STATE)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }.toTypedArray()
}
