package app.naizust.ui.library

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.library.LibraryRepository
import app.naizust.library.openLibrary
import app.naizust.poems.CollectionsRepository
import app.naizust.poems.PoemsDatabase
import app.naizust.ui.MainDispatcherRule
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthorViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, PoemsDatabase::class.java).build()

    @After
    fun close() = db.close()

    private fun open(author: String) =
        AuthorViewModel(LibraryRepository { openLibrary(context) }, CollectionsRepository(db), author, SavedStateHandle())

    private suspend fun AuthorViewModel.poems(ready: (AuthorPoems) -> Boolean) = poems.filterNotNull().first(ready)

    @Test
    fun `everything is shown at first`() = runTest {
        val shown = open("Александр Пушкин").poems { true }
        assertEquals(362, shown.items.size)
        assertEquals(listOf(1810, 1820, 1830, NO_DATE), shown.decades)
        assertTrue(shown.hasKnown)
    }

    @Test
    fun `search, known poems and years work together`() = runTest {
        val vm = open("Александр Пушкин")
        vm.onKnown(true)
        assertTrue(vm.poems { it.known }.items.all { it.known })
        vm.onDecade(1820)
        assertTrue(vm.poems { it.decade == 1820 }.items.all { it.known && 1820 in it.decades })
        vm.onQuery("зимн")
        val found = vm.poems { it.items.size < 10 }.items.map { it.title }
        assertEquals(setOf("Зимний вечер", "Зимняя дорога", "Зимнее утро"), found.toSet())
        vm.reset()
        assertEquals(362, vm.poems { it.items.size > 300 }.items.size)
    }

    @Test
    fun `poems of a decade go by date`() = runTest {
        val vm = open("Александр Пушкин")
        vm.onDecade(1830)
        val years = vm.poems { it.decade == 1830 }.items.map { it.year!! }
        assertEquals(years.sorted(), years)
    }

    @Test
    fun `poems without a date can be found`() = runTest {
        val vm = open("Елена Гуро")
        val all = vm.poems { true }
        assertEquals(listOf(NO_DATE), all.decades)
        assertFalse(all.hasKnown)
        val pushkin = open("Александр Пушкин")
        pushkin.onDecade(NO_DATE)
        assertEquals(listOf(null), pushkin.poems { it.decade == NO_DATE }.items.map { it.year })
    }
}
