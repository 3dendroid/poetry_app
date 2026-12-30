package app.naizust.poems

import androidx.room.withTransaction
import app.naizust.core.LineState
import app.naizust.core.Practice
import app.naizust.core.Review
import app.naizust.core.carryProgress
import app.naizust.core.firstReview
import app.naizust.core.repeated
import app.naizust.core.withoutInvisible
import app.naizust.core.writingLines
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class NewPoem(
    val libraryId: String?,
    val title: String,
    val author: String,
    val year: String?,
    val text: String,
)

data class PoemSummary(
    val id: Long,
    val title: String,
    val author: String,
    val clean: Int,
    val total: Int,
    val lastAcceptedAt: Instant?,
    val nextReview: LocalDate? = null,
) {
    val learned: Boolean get() = clean == total

    fun isDue(today: LocalDate): Boolean = nextReview != null && nextReview <= today
}

data class Attempt(val lines: IntRange, val current: Int, val currentDirty: Boolean)

data class Poem(
    val id: Long,
    val libraryId: String?,
    val title: String,
    val author: String,
    val year: String?,
    val text: String,
    val lines: List<LineState>,
    val attempt: Attempt?,
)

class PoemsRepository(private val db: PoemsDatabase, private val clock: Clock) {
    private val dao = db.poems()
    private val collections = db.collections()

    fun list(): Flow<List<PoemSummary>> = dao.summaries().map { rows ->
        rows.map {
            PoemSummary(
                it.id, it.title, it.author, it.clean, it.total,
                it.lastAcceptedAt?.let(Instant::ofEpochMilli), it.nextReview?.let(LocalDate::ofEpochDay),
            )
        }
    }

    /** Learned poems it is time to write again. */
    suspend fun due(): List<PoemSummary> = LocalDate.now(clock).let { today -> list().first().filter { it.isDue(today) } }

    fun poem(id: Long): Flow<Poem?> = dao.observe(id).map { it?.toPoem() }

    fun idByLibraryId(libraryId: String): Flow<Long?> = dao.observeIdByLibraryId(libraryId)

    suspend fun add(poem: NewPoem): Long = db.withTransaction {
        poem.libraryId?.let { dao.idByLibraryId(it) } ?: run {
            val text = cleanText(poem.text)
            insert(
                PoemRow(
                    libraryId = poem.libraryId,
                    title = titleOrFirstLine(poem.title, text),
                    author = poem.author.trim(),
                    year = poem.year,
                    text = text,
                    addedAt = clock.millis(),
                    lastAcceptedAt = null,
                ),
                writingLines(text).map { LineState(it, clean = false) },
            )
        }
    }

    suspend fun edit(id: Long, title: String, author: String, text: String) = db.withTransaction {
        val old = dao.get(id) ?: return@withTransaction
        val newText = cleanText(text)
        dao.update(id, titleOrFirstLine(title, newText), author.trim(), newText)
        dao.deleteAttempt(id)
        dao.deleteLines(id)
        dao.insertLines(carryProgress(old.toPoem().lines, newText).toRows(id))
        reschedule(id)
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun startAttempt(id: Long, lines: IntRange) =
        dao.saveAttempt(AttemptRow(id, lines.first, lines.last, lines.first, currentDirty = false))

    /** A mistake or a hint in the current line. */
    suspend fun markDirty(id: Long, line: Int) = db.withTransaction {
        val attempt = dao.attempt(id)?.takeIf { it.current == line } ?: return@withTransaction
        dao.saveAttempt(attempt.copy(currentDirty = true))
        dao.setClean(id, line, false)
        reschedule(id)
    }

    suspend fun acceptLine(id: Long, line: Int) = db.withTransaction {
        val attempt = dao.attempt(id)?.takeIf { it.current == line } ?: return@withTransaction
        val today = LocalDate.now(clock).toEpochDay()
        dao.acceptLine(id, line, !attempt.currentDirty, today)
        dao.touch(id, clock.millis())
        dao.addPracticeDay(PracticeDayRow(today))
        if (line == attempt.lastLine) dao.deleteAttempt(id)
        else dao.saveAttempt(attempt.copy(current = line + 1, currentDirty = false))
        reschedule(id)
    }

    /** A learned poem counts as repeated when all its lines have been written since the day it was due, in one go or in parts. */
    private suspend fun reschedule(id: Long) {
        val (poem, lines) = dao.get(id) ?: return
        val today = LocalDate.now(clock)
        val next = poem.nextReview
        val review = when {
            lines.any { !it.clean } -> null
            next == null -> firstReview(today)
            lines.all { it.acceptedOn != null && it.acceptedOn >= next } -> Review(poem.reviewStep, today).repeated(today)
            else -> return
        }
        dao.setReview(id, review?.next?.toEpochDay(), review?.step ?: 0)
    }

    suspend fun practice() = Practice(LocalDate.now(clock), dao.practiceDays().mapTo(mutableSetOf(), LocalDate::ofEpochDay))

    suspend fun exportJson(): String = db.withTransaction {
        val rows = dao.all()
        val poems = rows.map { row ->
            val clean = row.toPoem().lines.withIndex().filter { it.value.clean }.map { it.index }
            with(row.poem) { BackupPoem(libraryId, title, author, year, text, addedAt, lastAcceptedAt, clean, nextReview, reviewStep) }
        }
        val places = rows.withIndex().associate { (i, row) -> row.poem.id to i }
        val collected = collections.allPoems().groupBy { it.collectionId }
        encodeBackup(
            BackupFile(
                poems = poems,
                favoriteAuthors = collections.allFavorites(),
                collections = collections.allCollections().map { collection ->
                    BackupCollection(
                        collection.name,
                        collected[collection.id].orEmpty().map { BackupRef(it.libraryId, places[it.poemId], it.title, it.author) },
                    )
                },
                practiceDays = dao.practiceDays(),
            ),
        )
    }

    /**
     * Adds what is not there yet and returns the number of new poems. Existing poems are left alone,
     * collections with the same name are joined.
     */
    suspend fun importJson(json: String): Int {
        val file = decodeBackup(json)
        return db.withTransaction {
            val known = dao.all().associateTo(mutableMapOf()) {
                with(it.poem) { sameness(libraryId, author, title, text) to id }
            }
            var added = 0
            val ids = file.poems.map { poem ->
                known.getOrPut(sameness(poem.libraryId, poem.author, poem.title, poem.text)) {
                    added++
                    val lines = writingLines(poem.text).mapIndexed { i, text -> LineState(text, i in poem.cleanLines) }
                    with(poem) {
                        insert(PoemRow(0, libraryId, title, author, year, text, addedAt, lastAcceptedAt, nextReview, reviewStep), lines)
                    }.also { reschedule(it) }
                }
            }
            file.practiceDays.forEach { dao.addPracticeDay(PracticeDayRow(it)) }
            file.favoriteAuthors.forEach { collections.addFavorite(FavoriteRow(it)) }
            file.collections.forEach { collection ->
                val id = collections.idByName(collection.name) ?: collections.insert(CollectionRow(name = collection.name))
                collection.poems.forEach {
                    collections.addPoem(CollectionPoemRow(0, id, it.libraryId, it.own?.let(ids::get), it.title, it.author))
                }
            }
            added
        }
    }

    private suspend fun insert(poem: PoemRow, lines: List<LineState>): Long {
        val id = dao.insert(poem)
        dao.insertLines(lines.toRows(id))
        return id
    }
}

private fun List<LineState>.toRows(poemId: Long) = mapIndexed { i, line -> LineRow(poemId, i, line.text, line.clean) }

private fun PoemWithLines.toPoem() = Poem(
    id = poem.id,
    libraryId = poem.libraryId,
    title = poem.title,
    author = poem.author,
    year = poem.year,
    text = poem.text,
    lines = lines.sortedBy { it.number }.map { LineState(it.text, it.clean) },
    attempt = attempt?.let { Attempt(it.firstLine..it.lastLine, it.current, it.currentDirty) },
)

private fun cleanText(text: String): String {
    require(writingLines(text).isNotEmpty()) { "The text has no words" }
    return text.withoutInvisible().lines().joinToString("\n") { it.trimEnd() }.trim('\n')
}

private fun titleOrFirstLine(title: String, text: String): String =
    title.trim().ifEmpty { writingLines(text).first().trimEnd { !it.isLetterOrDigit() } + "…" }
