package app.naizust.library

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import app.naizust.core.searchForm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class LibraryAuthor(val name: String, val count: Int)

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
        query("SELECT author, COUNT(*) FROM poems GROUP BY author ORDER BY author_sort") {
            LibraryAuthor(it.getString(0), it.getInt(1))
        }

    /** Poems are already stored in title order. */
    suspend fun byAuthor(name: String): List<LibraryItem> =
        query("SELECT id, title, author FROM poems WHERE author = ? ORDER BY rowid", name, row = ::item)

    /** Titles starting with the query first, then the words in a row, then everything else. */
    suspend fun search(query: String): List<LibraryItem> {
        val form = searchForm(query)
        if (form.isEmpty()) return emptyList()
        val sql = "SELECT id, title, author, rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?) FROM poems " +
            "WHERE rowid IN (SELECT docid FROM poems_fts WHERE poems_fts MATCH ?) ORDER BY rowid"
        val found = query(sql, "\"$form*\"", "$form*") { item(it) to (it.getInt(3) == 1) }
        return withContext(Dispatchers.Default) {
            val byRank = found.groupBy { (item, inARow) ->
                if (searchForm(item.title).startsWith(form)) 0 else if (inARow) 1 else 2
            }
            (0..2).flatMap { byRank[it].orEmpty() }.take(SEARCH_LIMIT).map { it.first }
        }
    }

    suspend fun poem(id: String): LibraryPoem? =
        query("SELECT id, title, author, year, body FROM poems WHERE id = ?", id) {
            LibraryPoem(it.getString(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4))
        }.firstOrNull()

    private fun item(c: Cursor) = LibraryItem(c.getString(0), c.getString(1), c.getString(2))
}
