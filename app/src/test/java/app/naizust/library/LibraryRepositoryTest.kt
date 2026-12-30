package app.naizust.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val library = LibraryRepository { openLibrary(context) }

    @Test
    fun `finds by line, by author and title, and ignores yo`() = runTest {
        val parus = library.search("белеет парус одинок").first()
        assertEquals("Парус" to "Михаил Лермонтов", parus.title to parus.author)
        assertEquals("Зимнее утро", library.search("пушкин зимнее утро").first().title)
        assertEquals("Зимнее утро", library.search("Ещё ты дремлешь, друг прелестный").first().title)
        assertEquals(library.search("ещё ты дремлешь"), library.search("еще ты дремлешь"))
    }

    @Test
    fun `title that starts with the query goes first`() = runTest {
        assertTrue(library.search("парус").first().title.startsWith("Парус"))
    }

    @Test
    fun `searches titles and authors, and texts only when those find nothing`() = runTest {
        val found = library.search("парус")
        assertEquals(emptyList<LibraryItem>(), found.filterNot { "парус" in "${it.title} ${it.author}".lowercase() })
        assertTrue(library.search("лермонтов парус").all { it.author == "Михаил Лермонтов" })
        assertEquals("Парус", library.search("белеет парус одинокой").first().title)
    }

    @Test
    fun `query without words finds nothing and does not fail`() = runTest {
        for (q in listOf("", "\"*-", "*", "  ")) assertEquals(emptyList<LibraryItem>(), library.search(q))
        assertEquals(emptyList<LibraryItem>(), library.search("абракадаброид"))
        library.search("OR AND NOT NEAR\"")
    }

    @Test
    fun `every author has a portrait`() = runTest {
        val files = context.assets.list("portraits")!!.toSet()
        val without = library.authors().map { it.name }.filter { "%08x.webp".format(it.hashCode()) !in files }
        assertEquals(emptyList<String>(), without)
        assertEquals("a file for each, and credits.txt", library.authors().size + 1, files.size)
    }

    @Test
    fun `results are limited`() = runTest { assertEquals(100, library.search("и").size) }

    @Test
    fun `authors are sorted by surname`() = runTest {
        val authors = library.authors()
        assertEquals(80, authors.size)
        assertEquals("Иннокентий Анненский", authors.first().name)
        assertEquals("Николай Языков", authors.last().name)
        val fet = authors.first { it.name == "Афанасий Фет" }
        assertEquals("1820–1892", fet.years)
        assertTrue(authors.all { Regex("\\d{4}–\\d{4}").matches(it.years) })
        assertTrue("Шеншин" in fet.bio)
        assertTrue("Shenshin" in fet.bioEn)
        assertEquals(fet.count, library.byAuthor("Афанасий Фет").size)
    }

    @Test
    fun `searches among the poems of one author`() = runTest {
        val pushkin = "Александр Пушкин"
        assertEquals("Зимнее утро", library.byAuthor(pushkin, "зимнее").first().title)
        assertEquals("Зимнее утро", library.byAuthor(pushkin, "ещё ты дремлешь").first().title)
        assertTrue(library.byAuthor(pushkin, "и").let { found -> found.isNotEmpty() && found.all { it.author == pushkin } })
        assertEquals(emptyList<LibraryItem>(), library.byAuthor(pushkin, "белеет парус одинокой"))
        assertTrue("the name does not match all poems", library.byAuthor(pushkin, "александр пушкин").size < 5)
        assertEquals(library.byAuthor(pushkin), library.byAuthor(pushkin, "*"))
    }

    @Test
    fun `typing a word on only narrows what is found for an author`() = runTest {
        val found = listOf("люб", "любо", "любов", "любовь").map { q -> library.byAuthor("Сергей Есенин", q).map { it.id }.toSet() }
        found.zipWithNext().forEach { (wider, narrower) -> assertTrue(wider.containsAll(narrower)) }
        assertTrue("любов" in library.byAuthor("Сергей Есенин", "любо").first().title.lowercase())
        assertTrue(found.last().size > 1)
    }

    @Test
    fun `every known poem is a poem of the day before any comes again`() = runTest {
        val start = LocalDate.of(2026, 12, 30)
        val known = 737
        val poems = (0L until known).map { library.poemOfTheDay(start.plusDays(it)) }
        assertTrue(poems.all { it.known })
        assertEquals(known, poems.distinctBy { it.id }.size)
        assertEquals(poems.first(), library.poemOfTheDay(start.plusDays(known.toLong())))
        assertTrue("different authors in a row", poems.take(7).distinctBy { it.author }.size > 4)
    }

    @Test
    fun `known poems and years are read`() = runTest {
        val poems = library.byAuthor("Александр Пушкин")
        val morning = poems.first { it.title == "Зимнее утро" }
        assertEquals("1829" to true, morning.year to morning.known)
        assertTrue(poems.count { it.known } in 30..60)
        assertTrue(library.byAuthor("Николай Рерих").none { it.known })
    }

    @Test
    fun `decades of a poem`() {
        fun decades(year: String?) = LibraryItem("", "", "", year).decades
        assertEquals(listOf(1820), decades("1825"))
        assertEquals(listOf(1820), decades("1825–1829"))
        assertEquals(listOf(1820, 1830, 1840), decades("1829–1841"))
        assertEquals(emptyList<Int>(), decades(null))
    }

    @Test
    fun `opens the whole poem`() = runTest {
        val poem = library.poem(library.search("белеет парус одинокой").first().id)!!
        assertEquals("1832", poem.year)
        assertEquals(12, poem.text.lines().size)
        assertNull(library.poem("нет"))
    }

    @Test
    fun `interrupted copy is not used and is repeated`() {
        val broken = object : InputStream() {
            var left = 3
            override fun read(): Int = if (left-- > 0) 1 else throw IOException("no space")
        }
        assertThrows(IOException::class.java) { libraryFile(tmp.root, "v1") { broken } }
        assertFalse(File(tmp.root, "library-v1.db").exists())
        assertEquals("целая", libraryFile(tmp.root, "v1") { "целая".byteInputStream() }.readText())
    }

    @Test
    fun `new version replaces the old file`() {
        libraryFile(tmp.root, "v1") { "старая".byteInputStream() }
        val new = libraryFile(tmp.root, "v2") { "новая".byteInputStream() }
        assertEquals("новая", new.readText())
        assertEquals(listOf(new.name), tmp.root.list()!!.toList())
        libraryFile(tmp.root, "v2") { error("must not be copied twice") }
    }
}
