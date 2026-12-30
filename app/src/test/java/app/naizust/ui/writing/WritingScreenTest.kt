package app.naizust.ui.writing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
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
import app.naizust.core.Practice
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private object NoActions : WritingActions {
    override fun onInput(text: String) = Unit
    override fun submit() = Unit
    override fun hint() = Unit
    override fun resume() = Unit
    override fun restart() = Unit
    override fun choose(lines: IntRange) = Unit
    override fun again() = Unit
}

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
        input = "Что она"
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
        compose.onNodeWithContentDescription("Что, пропущено слово, неверно: она").assertExists()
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
    fun `mistakes are shown inside the typed line`() {
        val cases = mapOf(
            "ищет она" to listOf(Mark.Missing, Mark.Ok("ищет"), Mark.Wrong("она")),
            "Что ищет" to listOf(Mark.Ok("Что"), Mark.Ok("ищет"), Mark.Missing, Mark.Missing),
            "Что ищет, " to listOf(Mark.Ok("Что"), Mark.Ok("ищет"), Mark.Missing),
        )
        var case by mutableStateOf(cases.keys.first())
        compose.setContent {
            key(case) { WritingScreen("", WritingState.Line(emptyList(), 1, 12, cases[case]), case, NoActions, {}) }
        }
        for ((typed, shown) in cases.keys.zip(listOf("＿＿ ищет она", "Что ищет ＿＿ ＿＿", "Что ищет, ＿＿"))) {
            case = typed
            compose.onNodeWithText(shown).assertIsDisplayed()
        }
    }

    /** Every restart of the input makes the keyboard close and open again. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun `mistakes and hints do not restart the keyboard`() {
        var starts = 0
        val counter = PlatformTextInputInterceptor { request, next -> starts++; next.startInputMethod(request) }
        val line = WritingState.Line(emptyList(), 1, 12, null)
        var state by mutableStateOf(line)
        input = "Что она"
        compose.setContent {
            InterceptPlatformTextInput(counter) { WritingScreen("", state, input, NoActions, {}) }
        }
        compose.waitForIdle()
        assertEquals(1, starts)
        state = line.copy(marks = listOf(Mark.Ok("Что"), Mark.Wrong("она")))
        compose.waitForIdle()
        assertEquals("after a mistake", 1, starts)
        input = "Что ищет"
        state = line.copy(hinted = 4..7)
        compose.waitForIdle()
        assertEquals("after a hint", 1, starts)
        compose.onNodeWithText("Что ищет").assertExists()
    }

    @Test
    fun `line break from a keyboard submits and a pasted one becomes a space`() {
        show(WritingState.Line(emptyList(), 1, 12, null))
        compose.onNode(hasSetTextAction()).performTextInput("Что")
        compose.onNode(hasSetTextAction()).performTextInput("\n")
        assertEquals(listOf("submit"), events)
        assertEquals("Что", input)
        compose.onNode(hasSetTextAction()).performTextInput("\nищет")
        compose.onNodeWithText("Что ищет").assertIsDisplayed()
        assertEquals("Что ищет", input)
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

    /** Today is Wednesday. */
    private fun practice(vararg daysAgo: Long) =
        LocalDate.of(2026, 12, 30).let { today -> Practice(today, daysAgo.map(today::minusDays).toSet()) }

    @Test
    fun `first day is not called a streak`() {
        show(WritingState.Summary(12, 12, emptyList(), practice(0, 2, 3)))
        compose.onNodeWithText("Сегодня вы повторяли стихи").assertExists()
        compose.onNodeWithText("Готово").assertIsDisplayed() // even on this small screen
    }

    @Config(qualifiers = "+w393dp-h780dp-xhdpi")
    @Test
    fun `summary lists lines to repeat`() {
        show(WritingState.Summary(11, 12, listOf("Белеет парус одинокой"), practice(0, 1, 3)))
        compose.onNodeWithText("Без ошибок 11 из 12 строк").assertIsDisplayed()
        compose.onNodeWithText("Белеет парус одинокой").assertIsDisplayed()
        compose.onNodeWithText("Вы повторяете стихи 2 дня подряд").assertExists()
        compose.onNodeWithContentDescription("Дни занятий за неделю: воскресенье, вторник, среда").assertExists()
        compose.onNodeWithText("Ещё раз").performClick()
        assertEquals(listOf("again"), events)
    }
}
