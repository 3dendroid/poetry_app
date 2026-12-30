package app.naizust

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-night")
class SettingsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val settings = Settings(ApplicationProvider.getApplicationContext<Context>())

    private fun see(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 10_000)

    private fun night(app: ActivityScenario<MainActivity>): Int {
        var mode = 0
        app.onActivity { mode = it.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK }
        return mode
    }

    @Test
    fun `starts in Russian and with the theme of the phone`() {
        ActivityScenario.launch(MainActivity::class.java).use { app ->
            see("Автор или стихотворение")
            assertEquals(Configuration.UI_MODE_NIGHT_YES, night(app))
        }
    }

    @Test
    fun `theme and language change at once and are kept`() {
        ActivityScenario.launch(MainActivity::class.java).use { app ->
            see("Мои стихи")
            compose.onNodeWithText("Мои стихи").performClick()
            see("Здесь появятся стихи, которые вы учите")
            compose.onNodeWithContentDescription("Меню").performClick()
            compose.onNodeWithText("Настройки").performClick()
            compose.onNodeWithText("Светлая").performClick()
            compose.waitForIdle()
            assertEquals(Configuration.UI_MODE_NIGHT_NO, night(app))
            compose.onNodeWithText("English").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Settings").assertExists()
            compose.onNodeWithContentDescription("Back").performClick()
            see("The poems you are learning will appear here")
        }
        assertEquals(Theme.Light to Language.English, settings.theme to settings.language)
    }
}
