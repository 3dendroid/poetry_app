package app.naizust

import android.content.Context
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.library.LibraryRepository
import app.naizust.library.openLibrary
import app.naizust.poems.PoemsDatabase
import app.naizust.poems.PoemsRepository
import app.naizust.ui.NaizustApp
import app.naizust.ui.NaizustTheme
import app.naizust.ui.writing.PARUS
import java.time.Clock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EndToEndTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var launch by mutableIntStateOf(1)

    /** Every launch reopens the personal database file. */
    private fun container(): AppContainer {
        val db = Room.databaseBuilder(context, PoemsDatabase::class.java, "naizust.db").build()
        return AppContainer(
            PoemsRepository(db, Clock.systemDefaultZone()),
            LibraryRepository { openLibrary(context) },
            Clock.systemDefaultZone(),
        )
    }

    private fun see(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 10_000)
    private fun tap(text: String) { see(text); compose.onNodeWithText(text).performClick() }
    private fun back() = compose.onNodeWithContentDescription("Назад").performClick()

    private fun enter(text: String) {
        compose.onNode(hasSetTextAction()).performTextReplacement(text)
        compose.onNode(hasSetTextAction()).performImeAction()
    }

    private fun writeParus() = PARUS.lines().forEachIndexed { i, line ->
        see("строка ${i + 1} из 12")
        enter(line)
    }

    private fun start() = compose.setContent {
        key(launch) {
            val container = remember { container() }
            NaizustTheme { NaizustApp(container) }
        }
    }

    /** The second tap lands in the middle of the transition animation. */
    private fun doubleTap(node: SemanticsNodeInteraction) {
        compose.mainClock.autoAdvance = false
        node.performClick()
        compose.mainClock.advanceTimeBy(48)
        try { node.performClick() } catch (_: AssertionError) { /* already gone */ }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    @Test
    fun `double tap on back closes one screen`() {
        start()
        tap("Из библиотеки")
        tap("Иннокентий Анненский")
        see("Ego")
        doubleTap(compose.onNodeWithContentDescription("Назад"))
        see("Библиотека")
    }

    @Test
    fun `back shows the previous screen at once`() {
        start()
        tap("Из библиотеки")
        tap("Иннокентий Анненский")
        see("Ego")
        compose.mainClock.autoAdvance = false
        back()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Ego").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun `back gesture moves the whole page with the finger`() {
        start()
        tap("Из библиотеки")
        tap("Иннокентий Анненский")
        see("Ego")
        val before = compose.onNodeWithText("Ego").fetchSemanticsNode().boundsInRoot
        val dispatcher = compose.activity.onBackPressedDispatcher
        fun event(progress: Float) = BackEventCompat(0f, 0f, progress, BackEventCompat.EDGE_RIGHT)
        compose.runOnUiThread { dispatcher.dispatchOnBackStarted(event(0f)) }
        compose.waitForIdle()
        compose.runOnUiThread { dispatcher.dispatchOnBackProgressed(event(0.3f)) }
        compose.waitForIdle()
        val during = compose.onNodeWithText("Ego").fetchSemanticsNode()
        assertEquals("not shrunk", before.height, during.boundsInRoot.height, 0.5f)
        assertEquals("not shifted down", before.top, during.boundsInRoot.top, 0.5f)
        assertTrue("moved to the left", during.positionInRoot.x < before.left - 10)
        compose.runOnUiThread { dispatcher.onBackPressed() }
        see("Библиотека")
        compose.onNodeWithText("Ego").assertDoesNotExist()
    }

    @Test
    fun `double tap on a poem opens it once`() {
        start()
        tap("Из библиотеки")
        tap("Иннокентий Анненский")
        see("Ego")
        doubleTap(compose.onNodeWithText("Ego"))
        see("Учить")
        back()
        see("Ego")
        compose.onNodeWithText("Учить").assertDoesNotExist()
    }

    @Test
    fun `find, take, write with a mistake, write clean, restart`() {
        start()
        tap("Из библиотеки")
        see("Иннокентий Анненский")
        compose.onNode(hasSetTextAction()).performTextReplacement("белеет парус одинокой")
        tap("Парус")
        tap("Учить")
        tap("Записать по памяти")

        see("строка 1 из 12")
        enter("Синеет парус")
        see("Синеет парус ＿＿")
        writeParus()
        see("Без ошибок 11 из 12 строк")
        tap("Ещё раз")
        writeParus()
        see("Всё верно!")

        tap("Готово")
        see("Записать по памяти")
        back()
        tap("Мои стихи")
        see("выучено · сегодня")

        launch++
        see("выучено · сегодня")
    }
}
