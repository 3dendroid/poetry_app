package app.naizust.ui.edit

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.OnBackPressedDispatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var left = 0
    private var system: OnBackPressedDispatcher? = null

    private fun show(state: EditState) = compose.setContent {
        system = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        EditScreen(state, onTitle = {}, onAuthor = {}, onText = {}, onSave = {}, onLeave = { left++ })
    }

    @Test
    fun `leaving with changes asks first`() {
        show(EditState("", "", "Раз", canSave = true, changed = true))
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.onNodeWithText("Выйти без сохранения?").assertIsDisplayed()
        compose.onNodeWithText("Отмена").performClick()
        assertEquals(0, left)
        compose.runOnUiThread { system!!.onBackPressed() }
        compose.onNodeWithText("Выйти").performClick()
        assertEquals(1, left)
    }

    @Test
    fun `leaving without changes does not ask`() {
        show(EditState("", "", "", canSave = false, changed = false))
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Назад").performClick()
        assertEquals(1, left)
    }
}
