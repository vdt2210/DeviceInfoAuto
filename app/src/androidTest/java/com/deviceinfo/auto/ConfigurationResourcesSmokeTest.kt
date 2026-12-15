package com.deviceinfo.auto

import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.Locale

class ConfigurationResourcesSmokeTest {

    @Test
    fun englishAndVietnameseResources_resolveSettingsContent() {
        val application = ApplicationProvider.getApplicationContext<android.content.Context>()
        val english = Configuration(application.resources.configuration).apply {
            setLocales(LocaleList(Locale.ENGLISH))
        }
        val vietnamese = Configuration(application.resources.configuration).apply {
            setLocales(LocaleList(Locale.forLanguageTag("vi")))
        }

        val englishTitle = application.createConfigurationContext(english)
            .getString(R.string.settings_title)
        val vietnameseTitle = application.createConfigurationContext(vietnamese)
            .getString(R.string.settings_title)

        assertFalse(englishTitle.isBlank())
        assertFalse(vietnameseTitle.isBlank())
    }

    @Test
    fun nightLandscapeConfiguration_resolvesCoreResources() {
        val application = ApplicationProvider.getApplicationContext<android.content.Context>()
        val configuration = Configuration(application.resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                Configuration.UI_MODE_NIGHT_YES
        }
        val context = application.createConfigurationContext(configuration)

        assertEquals(Configuration.ORIENTATION_LANDSCAPE, context.resources.configuration.orientation)
        assertEquals(
            Configuration.UI_MODE_NIGHT_YES,
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK,
        )
        assertFalse(context.getString(R.string.app_name).isBlank())
    }
}
