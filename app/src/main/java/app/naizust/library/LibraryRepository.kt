package app.naizust.library

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import app.naizust.core.searchForm
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class LibraryAuthor(val name: String, val count: Int, val years: String, val bio: String, val bioEn: String)

/** [known] poems are listed in tools/library/known.txt. */
data class LibraryItem(
    val id: String,
    val title: String,
    val author: String,
    val year: String? = null,
    val known: Boolean = false,
) {
    /** The decades of writing: 1820 for 1825, both 1820 and 1830 for 1829–1831, nothing without a date. */
    val decades: List<Int>
        get() = year?.split('–')?.map { it.toInt() / 10 * 10 }?.let { (it.first()..it.last() step 10).toList() }.orEmpty()
}

data class LibraryPoem(val id: String, val title: String, val author: String, val year: String?, val text: String)

const val SEARCH_LIMIT = 100

/** A prime number, so that no poem comes twice before all the others. */
private const val DAILY_STEP = 331L

private const val ITEM = "id, title, author, year, known"

class LibraryRepository(private val open: suspend () -> SQLiteDatabase) {
    private val mutex = Mutex()
    private var opened: SQLiteDatabase? = null

    private suspend fun db() = mutex.withLock { opened ?: open().also { opened = it } }

    private suspend fun <T> query(sql: String, vararg args: String, row: (Cursor) -> T): List<T> {
        val db = db()
        return withContext(Dispatchers.IO) {
            db.rawQuery(sql, args).use { c -> buildList { while (c.moveToNext()) add(row(c)) } }
        }
    }

    suspend fun authors(): List<LibraryAuthor> =
        query("SELECT author, COUNT(*), years, bio, bio_en FROM poems JOIN authors ON name = author GROUP BY author ORDER BY author_sort") {
            LibraryAuthor(it.getString(0), it.getInt(1), it.getString(2), it.getString(3), it.getString(4))
        }

    /** Poems are already stored in title order. With a query, the ones found by title go first, then those found by text. */
    suspend fun byAuthor(name: String, query: String = ""): List<LibraryItem> {
        val form = searchForm(query)
        if (form.isEmpty()) return query("SELECT $ITEM FROM poems WHERE author = ? ORDER BY rowid", name, row = ::item)
        return (searchTitles(form, name) + searchTexts(form, name)).distinctBy { it.id }
    }

    /** Looks in titles and authors; only if nothing is there, in the texts, so a poem can be found by its first line. */
    suspend fun search(query: String): List<LibraryItem> {
        val form = searchForm(query)
        if (form.isEmpty()) return emptyList()
        return searchTitles(form).ifEmpty { searchTexts(form) }.take(SEARCH_LIMIT)
    }

    /** Titles starting with the query go first. */
    private suspend fun searchTitles(form: String, author: String? = null): List<LibraryItem> {
        val words = "$form*".split(' ')
        val sql = "SELECT $ITEM FROM poems WHERE " +
            words.joinToString(" AND ") { "rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?)" } +
            (if (author == null) "" else " AND author = ?") + " ORDER BY rowid"
        val matches = words.map { if (author == null) "title:$it OR author:$it" else "title:$it" }
        val found = query(sql, *(matches + listOfNotNull(author)).toTypedArray(), row = ::item)
        return withContext(Dispatchers.Default) {
            found.sortedBy { !searchForm(it.title).startsWith(form) }
        }
    }

    /** Texts with the words in a row go first. */
    private suspend fun searchTexts(form: String, author: String? = null): List<LibraryItem> {
        val sql = "SELECT $ITEM FROM poems " +
            "WHERE rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?) " +
            (if (author == null) "" else "AND author = ? ") +
            "ORDER BY rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?) DESC, rowid"
        val match = if (author == null) form else form.split(' ').joinToString(" ") { "body:$it" }
        return query(sql, *listOfNotNull("$match*", author, "\"$form*\"").toTypedArray(), row = ::item)
    }

    /** One of the well-known poems; all of them take turns, and neighbours in the list are far apart. */
    suspend fun poemOfTheDay(day: LocalDate): LibraryItem {
        val known = query("SELECT $ITEM FROM poems WHERE known ORDER BY rowid", row = ::item)
        return known[Math.floorMod(day.toEpochDay() * DAILY_STEP, known.size)]
    }

    suspend fun poem(id: String): LibraryPoem? =
        query("SELECT id, title, author, year, body FROM poems WHERE id = ?", id) {
            LibraryPoem(it.getString(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4))
        }.firstOrNull()

    private fun item(c: Cursor) =
        LibraryItem(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getInt(4) == 1)
}
