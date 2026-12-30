package app.naizust.ui.writing

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.core.Mark
import app.naizust.poems.NewPoem
import app.naizust.poems.PoemsDatabase
import app.naizust.poems.PoemsRepository
import app.naizust.ui.MainDispatcherRule
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

val PARUS = """
    Белеет парус одинокой
    В тумане моря голубом!..
    Что ищет он в стране далекой?
    Что кинул он в краю родном?..
    Играют волны - ветер свищет,
    И мачта гнется и скрыпит...
    Увы! он счастия не ищет
    И не от счастия бежит!
    Под ним струя светлей лазури,
    Над ним луч солнца золотой...
    А он, мятежный, просит бури,
    Как будто в бурях есть покой!
""".trimIndent()

@RunWith(AndroidJUnit4::class)
class WritingViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        PoemsDatabase::class.java,
    ).build()
    private val poems = PoemsRepository(db, Clock.systemUTC())

    @After
    fun close() = db.close()

    private suspend fun add(text: String) = poems.add(NewPoem(null, "Стих", "", null, text))
    private suspend fun WritingViewModel.line(number: Int) =
        state.first { it is WritingState.Line && it.number == number } as WritingState.Line
    private suspend fun WritingViewModel.marked() =
        state.first { it is WritingState.Line && it.marks != null } as WritingState.Line
    private suspend fun WritingViewModel.summary() = state.first { it is WritingState.Summary }
    private suspend fun WritingViewModel.write(lines: List<String>, from: Int = 1) = lines.forEachIndexed { i, text ->
        line(from + i)
        onInput(text)
        submit()
    }

    @Test
    fun `accepted line is shown as in the original and field is emptied`() = runTest {
        val vm = WritingViewModel(poems, add(PARUS), SavedStateHandle())
        assertEquals(12, vm.line(1).total)
        vm.onInput("белеет парус одинокий")
        vm.submit()
        assertEquals(listOf(DoneLine("Белеет парус одинокой", listOf(13..20), true)), vm.line(2).done)
        assertEquals("", vm.input.value)
    }

    @Test
    fun `mistake keeps the input and correction is accepted but not clean`() = runTest {
        val vm = WritingViewModel(poems, add(PARUS), SavedStateHandle())
        vm.line(1)
        vm.onInput("Белеет одинокой")
        vm.submit()
        assertEquals(listOf(Mark.Ok("Белеет"), Mark.Missing, Mark.Ok("одинокой")), vm.marked().marks)
        assertEquals("Белеет одинокой", vm.input.value)
        vm.onInput("Белеет парус одинокой")
        assertNull(vm.line(1).marks)
        vm.submit()
        assertEquals(listOf(false), vm.line(2).done.map { it.clean })
    }

    @Test
    fun `hint fills the field and makes the line not clean`() = runTest {
        val vm = WritingViewModel(poems, add(PARUS), SavedStateHandle())
        vm.line(1)
        vm.hint()
        assertEquals("Белеет", vm.input.first { it.isNotEmpty() })
        vm.onInput("Белеет парус одинокой")
        vm.submit()
        assertEquals(listOf(false), vm.line(2).done.map { it.clean })
    }

    @Test
    fun `hint corrects one mistake, the others stay highlighted`() = runTest {
        val vm = WritingViewModel(poems, add(PARUS), SavedStateHandle())
        vm.line(1)
        vm.onInput("Синеет туча одинокой")
        vm.submit()
        vm.marked()
        vm.hint()
        val line = vm.state.first { it is WritingState.Line && it.hinted != null } as WritingState.Line
        assertEquals("Белеет туча одинокой", vm.input.value)
        assertEquals(0..5, line.hinted)
        assertEquals(listOf(Mark.Ok("Белеет"), Mark.Wrong("туча"), Mark.Ok("одинокой")), line.marks)
        vm.hint()
        assertNull((vm.state.first { it is WritingState.Line && it.hinted == 7..11 } as WritingState.Line).marks)
        vm.onInput("Белеет парус одинокой!")
        assertNull(vm.line(1).hinted)
    }

    @Test
    fun `input without words is not checked`() = runTest {
        val id = add("Раз\nДва")
        val vm = WritingViewModel(poems, id, SavedStateHandle())
        vm.line(1)
        vm.submit()
        vm.onInput(" ... ")
        vm.submit()
        assertNull(vm.line(1).marks)
        assertEquals(false, poems.poem(id).first()!!.attempt!!.currentDirty)
    }

    @Test
    fun `double enter does not skip a line`() = runTest {
        val vm = WritingViewModel(poems, add("Ветер\nВетер\nВетер"), SavedStateHandle())
        vm.line(1)
        vm.onInput("Ветер")
        vm.submit()
        vm.submit()
        assertEquals(1, vm.line(2).done.size)
        assertEquals(1, poems.list().first().single().clean)
    }

    @Test
    fun `one mistake gives eleven of twelve and a clean run teaches the poem`() = runTest {
        val id = add(PARUS)
        val vm = WritingViewModel(poems, id, SavedStateHandle())
        vm.line(1)
        vm.onInput("Синеет")
        vm.submit()
        vm.marked()
        vm.write(PARUS.lines())
        assertEquals(WritingState.Summary(11, 12, listOf("Белеет парус одинокой"), poems.practice()), vm.summary())
        vm.again()
        vm.write(PARUS.lines())
        assertEquals(
            WritingState.Summary(12, 12, emptyList(), poems.practice()),
            vm.state.first { it is WritingState.Summary && it.clean == 12 },
        )
        assertTrue(poems.list().first().single().learned)
    }

    @Test
    fun `recreated screen continues at the same place`() = runTest {
        val id = add("Раз\nДва")
        val saved = SavedStateHandle()
        val vm = WritingViewModel(poems, id, saved)
        vm.write(listOf("Раз"))
        vm.line(2)
        vm.onInput("Дв")
        val again = WritingViewModel(poems, id, saved)
        assertEquals("Раз", again.line(2).done.single().text)
        assertEquals("Дв", again.input.value)
    }

    @Test
    fun `new visit offers to resume or to start over`() = runTest {
        val id = add("Раз\nДва")
        WritingViewModel(poems, id, SavedStateHandle()).run { write(listOf("Раз")); line(2) }
        val resumed = WritingViewModel(poems, id, SavedStateHandle())
        assertEquals(WritingState.Resume(2, 2), resumed.state.first { it is WritingState.Resume })
        resumed.resume()
        assertEquals(1, resumed.line(2).done.size)
        val restarted = WritingViewModel(poems, id, SavedStateHandle())
        restarted.state.first { it is WritingState.Resume }
        restarted.restart()
        assertEquals(0, restarted.line(1).done.size)
    }

    @Test
    fun `long poem is written in parts`() = runTest {
        val text = (1..20).map { "строка номер $it" }
        val id = add(text.joinToString("\n"))
        val vm = WritingViewModel(poems, id, SavedStateHandle())
        val choice = vm.state.first { it is WritingState.ChoosePart } as WritingState.ChoosePart
        assertEquals(listOf(0..7, 8..15, 16..19), choice.parts.map { it.lines })
        assertEquals("строка номер 9", choice.parts[1].firstLine)
        assertEquals(20, choice.total)
        vm.choose(8..15)
        assertEquals(8, vm.line(1).total)
        vm.write(text.subList(8, 16))
        assertEquals(WritingState.Summary(8, 8, emptyList(), poems.practice()), vm.summary())
        val clean = poems.poem(id).first()!!.lines.withIndex().filter { it.value.clean }.map { it.index }
        assertEquals((8..15).toList(), clean)
        assertNotNull(poems.list().first().single().lastAcceptedAt)
    }

    @Test
    fun `summary survives recreation`() = runTest {
        val id = add("Раз")
        val saved = SavedStateHandle()
        WritingViewModel(poems, id, saved).run { write(listOf("Раз")); summary() }
        val again = WritingViewModel(poems, id, saved)
        assertEquals(WritingState.Summary(1, 1, emptyList(), poems.practice()), again.state.first { it != WritingState.Loading })
        assertNull(poems.poem(id).first()!!.attempt)
    }
}
