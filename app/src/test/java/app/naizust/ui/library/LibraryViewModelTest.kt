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
import app.naizust.poems.TestClock
import app.naizust.ui.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, PoemsDatabase::class.java).build()
    private var full = false
    private val clock = TestClock()
    private val vm by lazy {
        LibraryViewModel(
            LibraryRepository { if (full) throw IOException("no space") else openLibrary(context) },
            CollectionsRepository(db),
            SavedStateHandle(),
            clock,
        )
    }

    @After
    fun close() = db.close()

    private suspend fun found(query: String) =
        vm.content.first { it is LibraryContent.Found && it.query == query } as LibraryContent.Found

    @Test
    fun `without a query shows authors`() = runTest {
        val authors = vm.content.first { it is LibraryContent.Authors } as LibraryContent.Authors
        assertEquals(80, authors.authors.size)
        vm.onQuery("*\"")
        assertTrue(vm.content.first { it !is LibraryContent.Loading } is LibraryContent.Authors)
    }

    @Test
    fun `fast typing ends with the answer to the last query`() = runTest {
        vm.onQuery("парус")
        vm.onQuery("зимнее утро")
        assertEquals("Зимнее утро", found("зимнее утро").items.first().title)
        assertEquals("зимнее утро", (vm.content.value as LibraryContent.Found).query)
    }

    @Test
    fun `author found by surname goes along with poems`() = runTest {
        vm.onQuery("Фет")
        assertEquals(listOf("Афанасий Фет"), found("Фет").authors.map { it.name })
    }

    @Test
    fun `failure is shown and can be retried`() = runTest {
        full = true
        vm.onQuery("парус")
        vm.content.first { it is LibraryContent.Failed }
        full = false
        vm.retry()
        assertTrue(found("парус").items.isNotEmpty())
    }

    @Test
    fun `poem of the day changes the next day`() = runTest {
        val first = vm.poemOfTheDay.first { it != null }
        vm.updateDay()
        assertEquals(first, vm.poemOfTheDay.value)
        clock.now = clock.now.plusSeconds(24 * 3600)
        vm.updateDay()
        assertTrue(vm.poemOfTheDay.first { it != first } != null)
    }
}
