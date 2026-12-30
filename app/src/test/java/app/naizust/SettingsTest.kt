package app.naizust

import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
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

    @Test
    fun `text size of poems is applied at once and kept`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            see("Мои стихи")
            compose.onNodeWithText("Мои стихи").performClick()
            see("Здесь появятся стихи, которые вы учите")
            compose.onNodeWithContentDescription("Меню").performClick()
            compose.onNodeWithText("Настройки").performClick()
            compose.onNodeWithText("Очень крупный").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Очень крупный").assertIsSelected()
        }
        assertEquals(TextSize.Huge, settings.textSize)
    }

    @Test
    fun `reminder is off until allowed`() {
        val manager = shadowOf(ApplicationProvider.getApplicationContext<Context>().getSystemService(NotificationManager::class.java))
        ActivityScenario.launch(MainActivity::class.java).use {
            see("Мои стихи")
            compose.onNodeWithText("Мои стихи").performClick()
            see("Здесь появятся стихи, которые вы учите")
            compose.onNodeWithContentDescription("Меню").performClick()
            compose.onNodeWithText("Настройки").performClick()
            val switch = compose.onNodeWithText("Вечером напоминать о стихах, которые пора повторить").performScrollTo()
            switch.assertIsOff()
            manager.setNotificationsEnabled(true)
            switch.performClick().assertIsOn()
            assertEquals(true, settings.reminder)
            switch.performClick().assertIsOff()
        }
        assertEquals(false, settings.reminder)
    }
}
