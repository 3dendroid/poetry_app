package app.naizust.poems

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val opened = mutableListOf<PoemsDatabase>()
    private val clock = TestClock()
    private val phone = repository()

    private fun repository(): PoemsRepository {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PoemsDatabase::class.java).build().also { opened += it }
        return PoemsRepository(db, clock)
    }

    @After
    fun close() = opened.forEach { it.close() }

    private suspend fun fill() {
        val id = phone.add(NewPoem("abc", "Парус", "Михаил Лермонтов", "1832", "Белеет парус\nВ тумане"))
        phone.add(NewPoem(null, "Своё", "Я", null, "Раз\n\nДва"))
        phone.startAttempt(id, 0..1)
        phone.acceptLine(id, 0)
    }

    private suspend fun PoemsRepository.content() =
        list().first().map { s -> s.copy(id = 0) to poem(s.id).first()!!.copy(id = 0, attempt = null) }

    @Test
    fun `everything comes back on an empty phone and is not duplicated`() = runTest {
        fill()
        val json = phone.exportJson()
        val other = repository()
        assertEquals(2, other.importJson(json))
        assertEquals(phone.content(), other.content())
        assertEquals(0, other.importJson(json))
        assertEquals(phone.content(), other.content())
    }

    @Test
    fun `existing poem keeps its own progress`() = runTest {
        fill()
        val other = repository()
        other.add(NewPoem("abc", "Парус", "Михаил Лермонтов", "1832", "Белеет парус\nВ тумане"))
        assertEquals(1, other.importJson(phone.exportJson()))
        assertEquals(listOf(0, 0), other.list().first().map { it.clean })
    }

    @Test
    fun `bad file changes nothing`() = runTest {
        fill()
        val json = phone.exportJson()
        val good = """{"libraryId":null,"title":"Т","author":"","year":null,"text":"Раз","addedAt":1,"lastAcceptedAt":null,"cleanLines":[]}"""
        val bad = listOf(
            json.dropLast(5),
            "",
            "{}",
            json.replace("\"format\":1", "\"format\":2"),
            """{"format":1,"poems":[$good,${good.replace("[]", "[1]")}]}""",
            """{"format":1,"poems":[$good,${good.replace("Раз", "***")}]}""",
        )
        val other = repository()
        for (file in bad) {
            try {
                other.importJson(file)
                fail("Принят негодный файл: $file")
            } catch (_: BadBackupException) {
            }
        }
        assertEquals(0, other.list().first().size)
        assertEquals(1, other.importJson("""{"format":1,"poems":[$good]}"""))
    }

    @Test
    fun `invisible characters are dropped from a file too`() = runTest {
        val json = """{"format":1,"poems":[{"libraryId":null,"title":"Т","author":"","year":null,"text":"Бе\u00ADлеет","addedAt":1,"lastAcceptedAt":null,"cleanLines":[0]}]}"""
        assertEquals(1, phone.importJson(json))
        assertEquals("Белеет", phone.content().single().second.lines.single().text)
    }
}
