package app.naizust.ui.writing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.core.Mark
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WritingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private var input by mutableStateOf("")

    private fun show(state: WritingState) = compose.setContent {
        WritingScreen(
            title = "Парус",
            state = state,
            input = input,
            actions = object : WritingActions {
                override fun onInput(text: String) { input = text }
                override fun submit() { events += "submit" }
                override fun hint() { events += "hint"; input = "Что ищет" }
                override fun resume() { events += "resume" }
                override fun restart() { events += "restart" }
                override fun choose(lines: IntRange) { events += "$lines" }
                override fun again() { events += "again" }
            },
            onBack = {},
        )
    }

    @Test
    fun `shows place in the poem, written lines and mistakes`() {
        show(
            WritingState.Line(
                done = listOf(DoneLine("Белеет парус одинокой", emptyList(), true)),
                number = 3,
                total = 12,
                marks = listOf(Mark.Ok("Что"), Mark.Missing, Mark.Wrong("она")),
            ),
        )
        compose.onNodeWithText("строка 3 из 12").assertIsDisplayed()
        compose.onNodeWithText("Белеет парус одинокой").assertIsDisplayed()
        compose.onNodeWithText("Что ＿＿ она").assertIsDisplayed()
        compose.onNodeWithContentDescription("Что, пропущено слово, неверно: она").assertIsDisplayed()
    }

    @Test
    fun `result of a line is read out by itself`() {
        show(WritingState.Line(emptyList(), 1, 12, listOf(Mark.Ok("Белеет"), Mark.Missing)))
        compose.onNodeWithContentDescription("Белеет, пропущено слово")
            .assert(expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun `enter submits and hint leaves the cursor at the end`() {
        show(WritingState.Line(emptyList(), 1, 12, null))
        compose.onNode(hasSetTextAction()).performTextInput("Что")
        compose.onNodeWithText("Подсказать слово").performClick()
        compose.onNode(hasSetTextAction()).performTextInput(" он")
        assertEquals("Что ищет он", input)
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("hint", "submit"), events)
    }

    @Test
    fun `whole poem or a part can be chosen`() {
        show(WritingState.ChoosePart(listOf(PoemPart(0..7, "Буря мглою"), PoemPart(8..16, "Наша ветхая")), 17))
        compose.onNodeWithText("Целиком, 17 строк").performClick()
        compose.onNodeWithText("Наша ветхая").performClick()
        assertEquals(listOf("0..16", "8..16"), events)
    }

    @Test
    fun `unfinished writing can be resumed or restarted`() {
        show(WritingState.Resume(5, 12))
        compose.onNodeWithText("Продолжить").performClick()
        compose.onNodeWithText("Начать заново").performClick()
        assertEquals(listOf("resume", "restart"), events)
    }

    @Test
    fun `summary lists lines to repeat`() {
        show(WritingState.Summary(11, 12, listOf("Белеет парус одинокой")))
        compose.onNodeWithText("Без ошибок 11 из 12 строк").assertIsDisplayed()
        compose.onNodeWithText("Белеет парус одинокой").assertIsDisplayed()
        compose.onNodeWithText("Ещё раз").performClick()
        assertEquals(listOf("again"), events)
    }
}
