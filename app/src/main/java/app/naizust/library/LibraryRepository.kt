package app.naizust.library

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import app.naizust.core.searchForm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class LibraryAuthor(val name: String, val count: Int, val years: String)

data class LibraryItem(val id: String, val title: String, val author: String)

data class LibraryPoem(val id: String, val title: String, val author: String, val year: String?, val text: String)

const val SEARCH_LIMIT = 100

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
        query("SELECT author, COUNT(*), years FROM poems JOIN authors ON name = author GROUP BY author ORDER BY author_sort") {
            LibraryAuthor(it.getString(0), it.getInt(1), it.getString(2))
        }

    /** Poems are already stored in title order. */
    suspend fun byAuthor(name: String): List<LibraryItem> =
        query("SELECT id, title, author FROM poems WHERE author = ? ORDER BY rowid", name, row = ::item)

    /** Looks in titles and authors; only if nothing is there, in the texts, so a poem can be found by its first line. */
    suspend fun search(query: String): List<LibraryItem> {
        val form = searchForm(query)
        if (form.isEmpty()) return emptyList()
        return searchTitles(form).ifEmpty { searchTexts(form) }
    }

    /** Titles starting with the query go first. */
    private suspend fun searchTitles(form: String): List<LibraryItem> {
        val words = "$form*".split(' ')
        val sql = "SELECT id, title, author FROM poems WHERE " +
            words.joinToString(" AND ") { "rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?)" } + " ORDER BY rowid"
        val found = query(sql, *words.map { "title:$it OR author:$it" }.toTypedArray(), row = ::item)
        return withContext(Dispatchers.Default) {
            found.sortedBy { !searchForm(it.title).startsWith(form) }.take(SEARCH_LIMIT)
        }
    }

    /** Texts with the words in a row go first. */
    private suspend fun searchTexts(form: String): List<LibraryItem> {
        val sql = "SELECT id, title, author FROM poems " +
            "WHERE rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?) " +
            "ORDER BY rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?) DESC, rowid LIMIT $SEARCH_LIMIT"
        return query(sql, "$form*", "\"$form*\"", row = ::item)
    }

    suspend fun poem(id: String): LibraryPoem? =
        query("SELECT id, title, author, year, body FROM poems WHERE id = ?", id) {
            LibraryPoem(it.getString(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4))
        }.firstOrNull()

    private fun item(c: Cursor) = LibraryItem(c.getString(0), c.getString(1), c.getString(2))
}
