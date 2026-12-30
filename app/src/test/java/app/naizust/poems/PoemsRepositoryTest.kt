package app.naizust.poems

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.core.LineState
import app.naizust.core.Practice
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

class TestClock(var now: Instant = Instant.parse("2026-12-01T09:00:00Z")) : Clock() {
    override fun instant() = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId) = this
    fun tick() { now = now.plusSeconds(3600) }
}

@RunWith(AndroidJUnit4::class)
class PoemsRepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PoemsDatabase::class.java).build()
    private val clock = TestClock()
    private val repo = PoemsRepository(db, clock)

    @After
    fun close() = db.close()

    private fun own(text: String, title: String = "Своё") = NewPoem(null, title, "Я", null, text)
    private suspend fun PoemsRepository.get(id: Long) = poem(id).first()!!
    private suspend fun flags(id: Long) = repo.get(id).lines.map { it.clean }
    private suspend fun writeAll(id: Long) {
        val lines = repo.get(id).lines.indices
        repo.startAttempt(id, lines)
        for (i in lines) repo.acceptLine(id, i)
    }

    @Test
    fun `library poem is added once and own poems are all kept`() = runTest {
        val lib = NewPoem("abc", "Парус", "Михаил Лермонтов", "1832", "Белеет парус")
        val id = repo.add(lib)
        assertEquals(id, repo.add(lib))
        assertEquals(id, repo.idByLibraryId("abc").first())
        assertNull(repo.idByLibraryId("нет").first())
        repo.add(own("Раз"))
        repo.add(own("Раз"))
        assertEquals(3, repo.list().first().size)
    }

    @Test
    fun `text becomes writing lines and blank title becomes first line`() = runTest {
        val poem = repo.get(repo.add(own("\r\nВетер, ветер!\r\n***\r\nТы могуч", title = " ")))
        assertEquals("Ветер, ветер…", poem.title)
        assertEquals("Ветер, ветер!\n***\nТы могуч", poem.text)
        assertEquals(listOf(LineState("Ветер, ветер!", false), LineState("Ты могуч", false)), poem.lines)
    }

    @Test
    fun `invisible characters of web pages are dropped`() = runTest {
        val poem = repo.get(repo.add(own("Бе\u00ADле\u00ADет\u200B парус")))
        assertEquals("Белеет парус", poem.text)
        assertEquals("Белеет парус", poem.lines.single().text)
    }

    @Test
    fun `text without words is refused`() {
        assertThrows(IllegalArgumentException::class.java) { runTest { repo.add(own("***\n")) } }
    }

    @Test
    fun `never written come first then longest untouched`() = runTest {
        val a = repo.add(own("Раз")); clock.tick()
        val b = repo.add(own("Два")); clock.tick()
        val c = repo.add(own("Три")); clock.tick()
        val d = repo.add(own("Четыре"))
        writeAll(b); clock.tick()
        writeAll(a)
        assertEquals(listOf(c, d, b, a), repo.list().first().map { it.id })
    }

    @Test
    fun `accepting lines moves the attempt and finishes it`() = runTest {
        val id = repo.add(own("Раз\nДва"))
        repo.startAttempt(id, 0..1)
        repo.acceptLine(id, 0)
        assertEquals(Attempt(0..1, 1, false), repo.get(id).attempt)
        clock.tick()
        repo.acceptLine(id, 1)
        assertNull(repo.get(id).attempt)
        val summary = repo.list().first().single()
        assertEquals(PoemSummary(id, "Своё", "Я", 2, 2, clock.now, LocalDate.of(2026, 12, 2)), summary)
        assertTrue(summary.learned)
    }

    @Test
    fun `mistake takes the mark away and accepted line stays not clean`() = runTest {
        val id = repo.add(own("Раз\nДва"))
        writeAll(id)
        repo.startAttempt(id, 0..1)
        repo.markDirty(id, 0)
        assertEquals(listOf(false, true), flags(id))
        assertFalse(repo.list().first().single().learned)
        repo.acceptLine(id, 0)
        assertEquals(listOf(false, true), flags(id))
        assertEquals(Attempt(0..1, 1, false), repo.get(id).attempt)
    }

    @Test
    fun `line other than current is ignored`() = runTest {
        val id = repo.add(own("Раз\nДва\nТри"))
        repo.startAttempt(id, 1..2)
        repo.acceptLine(id, 1)
        repo.acceptLine(id, 1)
        repo.markDirty(id, 1)
        assertEquals(listOf(false, true, false), flags(id))
        assertEquals(Attempt(1..2, 2, false), repo.get(id).attempt)
    }

    @Test
    fun `edit keeps progress of unchanged lines and drops the attempt`() = runTest {
        val id = repo.add(own("Раз\nДва"))
        writeAll(id)
        repo.startAttempt(id, 0..1)
        repo.edit(id, "Новое", "Он", "Раз\nПолтора\nДва")
        val poem = repo.get(id)
        assertEquals("Новое" to "Он", poem.title to poem.author)
        assertEquals(listOf(true, false, true), poem.lines.map { it.clean })
        assertNull(poem.attempt)
    }

    @Test
    fun `delete removes lines and attempt`() = runTest {
        val id = repo.add(own("Раз"))
        repo.startAttempt(id, 0..0)
        repo.delete(id)
        assertNull(repo.poem(id).first())
        val left = withContext(Dispatchers.IO) {
            db.query("SELECT (SELECT COUNT(*) FROM lines) + (SELECT COUNT(*) FROM attempts)", null).use {
                it.moveToFirst()
                it.getInt(0)
            }
        }
        assertEquals(0, left)
    }

    private suspend fun review() = repo.list().first().single().nextReview
    private fun days(n: Long) { clock.now = clock.now.plusSeconds(n * 24 * 3600) }

    @Test
    fun `learned poem is repeated after a day, a week and a month`() = runTest {
        val id = repo.add(own("Раз\nДва"))
        assertNull(review())
        writeAll(id)
        assertEquals(LocalDate.of(2026, 12, 2), review())
        writeAll(id)
        assertEquals("written again too early", LocalDate.of(2026, 12, 2), review())
        assertEquals(emptyList<PoemSummary>(), repo.due())
        days(2)
        assertEquals(listOf(id), repo.due().map { it.id })
        writeAll(id)
        assertEquals(LocalDate.of(2026, 12, 10), review())
        days(7)
        writeAll(id)
        assertEquals(LocalDate.of(2027, 1, 9), review())
    }

    @Test
    fun `poem can be repeated in parts, and a mistake starts all over`() = runTest {
        val id = repo.add(own("Раз\nДва"))
        writeAll(id)
        days(1)
        repo.startAttempt(id, 0..0)
        repo.acceptLine(id, 0)
        assertEquals("only a part", 1, repo.due().size)
        days(1)
        repo.startAttempt(id, 1..1)
        repo.acceptLine(id, 1)
        assertEquals(LocalDate.of(2026, 12, 10), review())
        repo.startAttempt(id, 0..1)
        repo.markDirty(id, 0)
        assertNull(review())
        repo.acceptLine(id, 0)
        writeAll(id)
        assertEquals(LocalDate.of(2026, 12, 4), review())
    }

    @Test
    fun `next repetition goes to the file, and is set for files without it`() = runTest {
        val id = repo.add(own("Раз"))
        writeAll(id)
        days(1)
        writeAll(id)
        val json = repo.exportJson()
        repo.delete(id)
        repo.importJson(json)
        assertEquals(LocalDate.of(2026, 12, 9), review())
        repo.delete(repo.list().first().single().id)
        repo.importJson("""{"poems":[{"libraryId":null,"title":"Своё","author":"Я","year":null,"text":"Раз","addedAt":1,"lastAcceptedAt":2,"cleanLines":[0]}]}""")
        assertEquals(LocalDate.of(2026, 12, 3), review())
    }

    @Test
    fun `day of an accepted line is a day of practice and goes to the file`() = runTest {
        val today = LocalDate.of(2026, 12, 1)
        val id = repo.add(own("Раз\nДва"))
        repo.startAttempt(id, 0..1)
        repo.markDirty(id, 0)
        assertEquals(Practice(today, emptySet()), repo.practice())
        repo.acceptLine(id, 0)
        clock.now = clock.now.plusSeconds(24 * 3600)
        repo.acceptLine(id, 1)
        val practice = Practice(today.plusDays(1), setOf(today, today.plusDays(1)))
        assertEquals(practice, repo.practice())

        val json = repo.exportJson()
        val other = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PoemsDatabase::class.java).build()
        val restored = PoemsRepository(other, clock)
        repeat(2) { restored.importJson(json) }
        assertEquals(practice, restored.practice())
        other.close()
        assertThrows(BadBackupException::class.java) {
            kotlinx.coroutines.runBlocking { repo.importJson("""{"poems":[],"practiceDays":[${Long.MAX_VALUE}]}""") }
        }
    }
}
