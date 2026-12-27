package app.naizust.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import java.io.InputStream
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
    fun `every author but Bagritsky has a portrait`() = runTest {
        val files = context.assets.list("portraits")!!.toSet()
        val without = library.authors().map { it.name }.filter { "%08x.webp".format(it.hashCode()) !in files }
        assertEquals(listOf("Эдуард Багрицкий"), without)
        assertEquals("a file for each of the others, and credits.txt", library.authors().size, files.size)
    }

    @Test
    fun `results are limited`() = runTest { assertEquals(100, library.search("и").size) }

    @Test
    fun `authors are sorted by surname`() = runTest {
        val authors = library.authors()
        assertEquals(81, authors.size)
        assertEquals("Иннокентий Анненский", authors.first().name)
        assertEquals("Николай Языков", authors.last().name)
        val fet = authors.first { it.name == "Афанасий Фет" }
        assertEquals("1820–1892", fet.years)
        assertTrue(authors.all { Regex("\\d{4}–\\d{4}").matches(it.years) })
        assertEquals(fet.count, library.byAuthor("Афанасий Фет").size)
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
