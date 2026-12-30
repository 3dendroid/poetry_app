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
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.library.LibraryRepository
import app.naizust.library.openLibrary
import app.naizust.poems.CollectionsRepository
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
import org.robolectric.annotation.Config

/** The first poem of an author must be in sight on a small phone. Not for dialogs with a text field: at this size they never get idle in Robolectric. */
private const val PHONE = "+w360dp-h640dp"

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
            CollectionsRepository(db),
            LibraryRepository { openLibrary(context) },
            Clock.systemDefaultZone(),
        )
    }

    private fun see(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring), 10_000)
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
    @Config(qualifiers = PHONE)
    fun `double tap on back closes one screen`() {
        start()
        tap("Иннокентий Анненский")
        see("Ego")
        doubleTap(compose.onNodeWithContentDescription("Назад"))
        see("Библиотека")
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `back shows the previous screen at once`() {
        start()
        tap("Иннокентий Анненский")
        see("Ego")
        compose.mainClock.autoAdvance = false
        back()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Ego").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `back gesture moves the whole page with the finger`() {
        start()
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
    @Config(qualifiers = PHONE)
    fun `double tap on a poem opens it once`() {
        start()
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
        see("Сегодня вы повторяли стихи")
        tap("Ещё раз")
        writeParus()
        see("Всё верно!")

        tap("Готово")
        see("Записать по памяти")
        back()
        tap("Мои стихи")
        see("выучено · сегодня")

        launch++
        tap("Мои стихи")
        see("выучено · сегодня")
    }

    @Test
    fun `favorite author and collections`() {
        start()
        tap("Иннокентий Анненский")
        compose.onNodeWithContentDescription("Добавить в избранное").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Убрать из избранного"), 5_000)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(1) // the search, the poems are right below it
        tap("Ego")
        tap("В коллекцию")
        see("Новая коллекция")
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("О себе")
        tap("Сохранить")
        see("О себе")
        compose.onNodeWithText("О себе").assertIsOn()
        tap("Новая коллекция")
        see("Название")
        compose.onNode(hasSetTextAction()).performTextReplacement("о себе")
        see("Такая коллекция уже есть")
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        tap("Отмена")
        tap("Готово")
        back()
        see("Ego")
        back()
        see("Избранные")

        launch++
        tap("Мои стихи")
        see("1 стихотворение · выучено", substring = true)
        tap("О себе")
        tap("Ego")
        see("Учить")
        back()
        see("Иннокентий Анненский")
        compose.onNodeWithContentDescription("Меню").performClick()
        tap("Переименовать")
        see("Название")
        compose.onNode(hasSetTextAction()).performTextReplacement("Обо мне")
        tap("Сохранить")
        see("Обо мне")
        compose.onNodeWithContentDescription("Меню").performClick()
        tap("Удалить коллекцию")
        tap("Да, удалить")
        see("Здесь появятся стихи", substring = true)
        tap("Библиотека")
        see("Избранные")
    }

    @Test
    fun `starts with the library and comes back to it`() {
        start()
        see("Автор или стихотворение")
        tap("Мои стихи")
        tap("Из библиотеки")
        see("Автор или стихотворение")
        tap("Мои стихи")
        see("Здесь появятся стихи", substring = true)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        see("Автор или стихотворение")
        tap("Мои стихи")
        tap("Создать")
        see("Название")
        compose.onNode(hasSetTextAction()).performTextReplacement("О зиме")
        tap("Сохранить")
        see("О зиме")

        launch++
        see("Автор или стихотворение")
    }
}
