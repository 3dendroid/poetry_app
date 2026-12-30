package app.naizust.ui.reading

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.library.LibraryRepository
import app.naizust.library.openLibrary
import app.naizust.poems.CollectionsRepository
import app.naizust.poems.NewPoem
import app.naizust.poems.PoemsDatabase
import app.naizust.poems.PoemsRepository
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ReadingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, PoemsDatabase::class.java).build()
    private val poems = PoemsRepository(db, Clock.systemUTC())
    private val library = LibraryRepository { openLibrary(context) }

    @After
    fun close() = db.close()

    private fun show(libraryId: String? = null, myId: Long? = null) {
        val vm = ReadingViewModel(poems, CollectionsRepository(db), library, libraryId, myId)
        compose.setContent {
            val state by vm.state.collectAsState()
            val collections by vm.allCollections.collectAsState()
            val chosen by vm.chosenCollections.collectAsState()
            ReadingScreen(
                state, collections, chosen,
                onLearn = vm::learn, onWrite = {}, onEdit = {}, onDelete = vm::delete,
                onCollect = vm::collect, onCollectInNew = vm::collectInNew, onBack = {},
            )
        }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 5_000)
    private fun count() = runBlocking { poems.list().first().size }

    @Test
    fun `library poem can be taken once and then written`() {
        show(libraryId = runBlocking { library.search("белеет парус одинокой").first().id })
        waitFor("Учить")
        compose.onNodeWithText("Михаил Лермонтов, 1832").assertIsDisplayed()
        compose.onNodeWithText("Записать по памяти").assertDoesNotExist()
        compose.onNodeWithText("Пропуски").assertDoesNotExist()
        compose.onNodeWithText("Учить").performClick()
        waitFor("Записать по памяти")
        compose.onNodeWithText("Учить").assertDoesNotExist()
        compose.onNodeWithText("Изменить").assertDoesNotExist()
        assertEquals(1, count())
    }

    @Test
    fun `own poem can be edited and is deleted only after confirmation`() {
        show(myId = runBlocking { poems.add(NewPoem(null, "Моё", "Я", null, "Раз")) })
        waitFor("Изменить")
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("Удалить стихотворение?").assertIsDisplayed()
        compose.onNodeWithText("Отмена").performClick()
        assertEquals(1, count())
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("Да, удалить").performClick()
        compose.waitUntil(5_000) { count() == 0 }
    }

    @Test
    fun `buttons of the question are centered under its text`() {
        show(myId = runBlocking { poems.add(NewPoem(null, "Моё", "Я", null, "Раз")) })
        waitFor("Изменить")
        compose.onNodeWithText("Удалить").performClick()
        fun bounds(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        val question = bounds("Удалить стихотворение?")
        assertEquals(question.center.x, (bounds("Отмена").left + bounds("Да, удалить").right) / 2, 2f)
    }

    @Test
    fun `less and less of the text is shown, and a line can be checked`() {
        show(myId = runBlocking { poems.add(NewPoem(null, "Моё", "Я", null, "Белеет парус одинокой\nВ тумане моря")) })
        waitFor("Пропуски")
        compose.onNodeWithText("Пропуски").performClick()
        compose.onNodeWithText("Белеет _____ одинокой").assertIsDisplayed()
        compose.onNodeWithText("Первые буквы").performClick()
        compose.onNodeWithText("Б п о").performClick()
        compose.onNodeWithText("Белеет парус одинокой").performClick()
        compose.onNodeWithText("Б п о").assertIsDisplayed()
        compose.onNodeWithText("В т м").assertIsDisplayed()
        compose.onNodeWithText("Весь текст").performClick()
        compose.onNodeWithText("Белеет парус одинокой\nВ тумане моря").assertIsDisplayed()
    }

    @Test
    fun `title of the poem is a heading`() {
        show(myId = runBlocking { poems.add(NewPoem(null, "Моё", "Я", null, "Раз")) })
        waitFor("Изменить")
        compose.onNodeWithText("Моё").assert(isHeading())
    }
}
