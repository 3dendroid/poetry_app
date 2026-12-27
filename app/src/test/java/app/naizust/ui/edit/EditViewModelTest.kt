package app.naizust.ui.edit

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.poems.NewPoem
import app.naizust.poems.PoemsDatabase
import app.naizust.poems.PoemsRepository
import app.naizust.ui.MainDispatcherRule
import java.time.Clock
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
class EditViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        PoemsDatabase::class.java,
    ).build()
    private val poems = PoemsRepository(db, Clock.systemUTC())

    @After
    fun close() = db.close()

    private suspend fun saved(vm: EditViewModel) = poems.poem(vm.savedId.first { it != null }!!).first()!!

    @Test
    fun `text without words cannot be saved`() = runTest {
        val vm = EditViewModel(poems, null, SavedStateHandle())
        assertFalse(vm.state.value!!.canSave)
        vm.onText("***\n")
        assertFalse(vm.state.value!!.canSave)
        vm.onText("Раз")
        assertTrue(vm.state.value!!.canSave)
    }

    @Test
    fun `pasted text is saved with plain line breaks and first line as title`() = runTest {
        val vm = EditViewModel(poems, null, SavedStateHandle())
        vm.onText("Ветер, ветер!\r\nТы могуч\r\n")
        vm.save()
        vm.save()
        assertEquals("Ветер, ветер!\nТы могуч", saved(vm).text)
        assertEquals("Ветер, ветер…", saved(vm).title)
        assertEquals(1, poems.list().first().size)
    }

    @Test
    fun `editing one line keeps progress of the others`() = runTest {
        val id = poems.add(NewPoem(null, "Стих", "Я", null, "Раз\nДва"))
        poems.startAttempt(id, 0..1)
        poems.acceptLine(id, 0)
        poems.acceptLine(id, 1)
        val vm = EditViewModel(poems, id, SavedStateHandle())
        assertEquals("Раз\nДва", vm.state.first { it != null }!!.text)
        assertFalse(vm.state.value!!.changed)
        vm.onText("Раз\nТри")
        assertTrue(vm.state.value!!.changed)
        vm.save()
        assertEquals(listOf(true, false), saved(vm).lines.map { it.clean })
    }

    @Test
    fun `fields survive recreation and are still counted as changed`() = runTest {
        val id = poems.add(NewPoem(null, "Стих", "Я", null, "Раз"))
        val handle = SavedStateHandle()
        EditViewModel(poems, id, handle).run {
            state.first { it != null }
            onTitle("Новое")
        }
        val again = EditViewModel(poems, id, handle).state.first { it != null }!!
        assertEquals("Новое", again.title)
        assertTrue(again.changed)
    }
}
