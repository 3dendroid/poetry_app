package app.naizust.poems

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "poems", indices = [Index("libraryId", unique = true)])
data class PoemRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val libraryId: String?,
    val title: String,
    val author: String,
    val year: String?,
    val text: String,
    val addedAt: Long,
    val lastAcceptedAt: Long?,
    /** The day of the next repetition, only for a learned poem, see [app.naizust.core.Review]. */
    val nextReview: Long? = null,
    @ColumnInfo(defaultValue = "0") val reviewStep: Int = 0,
)

@Entity(
    tableName = "lines",
    primaryKeys = ["poemId", "number"],
    foreignKeys = [ForeignKey(PoemRow::class, ["id"], ["poemId"], onDelete = ForeignKey.CASCADE)],
)
data class LineRow(
    val poemId: Long,
    val number: Int,
    val text: String,
    val clean: Boolean,
    /** The last day when the line was written correctly. */
    val acceptedOn: Long? = null,
)

/** An unfinished writing attempt, at most one per poem. */
@Entity(
    tableName = "attempts",
    foreignKeys = [ForeignKey(PoemRow::class, ["id"], ["poemId"], onDelete = ForeignKey.CASCADE)],
)
data class AttemptRow(
    @PrimaryKey val poemId: Long,
    val firstLine: Int,
    val lastLine: Int,
    val current: Int,
    val currentDirty: Boolean,
)

/** A day when a line was written correctly, see [java.time.LocalDate.toEpochDay]. */
@Entity(tableName = "practice_days")
data class PracticeDayRow(@PrimaryKey val day: Long)

data class PoemWithLines(
    @Embedded val poem: PoemRow,
    @Relation(parentColumn = "id", entityColumn = "poemId") val lines: List<LineRow>,
    @Relation(parentColumn = "id", entityColumn = "poemId") val attempt: AttemptRow?,
)

data class SummaryRow(
    val id: Long,
    val title: String,
    val author: String,
    val clean: Int,
    val total: Int,
    val lastAcceptedAt: Long?,
    val nextReview: Long?,
)

@Dao
interface PoemsDao {
    @Query(
        """
        SELECT p.id, p.title, p.author, p.lastAcceptedAt, p.nextReview, SUM(l.clean) AS clean, COUNT(*) AS total
        FROM poems p JOIN lines l ON l.poemId = p.id
        GROUP BY p.id
        ORDER BY p.lastAcceptedAt IS NOT NULL, p.lastAcceptedAt, p.addedAt, p.id
        """,
    )
    fun summaries(): Flow<List<SummaryRow>>

    @Transaction
    @Query("SELECT * FROM poems WHERE id = :id")
    fun observe(id: Long): Flow<PoemWithLines?>

    @Transaction
    @Query("SELECT * FROM poems WHERE id = :id")
    suspend fun get(id: Long): PoemWithLines?

    @Transaction
    @Query("SELECT * FROM poems ORDER BY id")
    suspend fun all(): List<PoemWithLines>

    @Query("SELECT id FROM poems WHERE libraryId = :libraryId")
    fun observeIdByLibraryId(libraryId: String): Flow<Long?>

    @Query("SELECT id FROM poems WHERE libraryId = :libraryId")
    suspend fun idByLibraryId(libraryId: String): Long?

    @Insert
    suspend fun insert(poem: PoemRow): Long

    @Insert
    suspend fun insertLines(lines: List<LineRow>)

    @Query("UPDATE poems SET title = :title, author = :author, text = :text WHERE id = :id")
    suspend fun update(id: Long, title: String, author: String, text: String)

    @Query("UPDATE poems SET lastAcceptedAt = :at WHERE id = :id")
    suspend fun touch(id: Long, at: Long)

    @Query("UPDATE lines SET clean = :clean WHERE poemId = :id AND number = :number")
    suspend fun setClean(id: Long, number: Int, clean: Boolean)

    @Query("UPDATE lines SET clean = :clean, acceptedOn = :day WHERE poemId = :id AND number = :number")
    suspend fun acceptLine(id: Long, number: Int, clean: Boolean, day: Long)

    @Query("UPDATE poems SET nextReview = :next, reviewStep = :step WHERE id = :id")
    suspend fun setReview(id: Long, next: Long?, step: Int)

    @Query("DELETE FROM lines WHERE poemId = :id")
    suspend fun deleteLines(id: Long)

    @Query("DELETE FROM poems WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM attempts WHERE poemId = :id")
    suspend fun attempt(id: Long): AttemptRow?

    @Upsert
    suspend fun saveAttempt(attempt: AttemptRow)

    @Query("DELETE FROM attempts WHERE poemId = :id")
    suspend fun deleteAttempt(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addPracticeDay(row: PracticeDayRow)

    @Query("SELECT day FROM practice_days ORDER BY day")
    suspend fun practiceDays(): List<Long>
}

@Database(
    entities = [
        PoemRow::class, LineRow::class, AttemptRow::class, PracticeDayRow::class,
        FavoriteRow::class, CollectionRow::class, CollectionPoemRow::class,
    ],
    version = 4,
    autoMigrations = [AutoMigration(1, 2), AutoMigration(2, 3), AutoMigration(3, 4, ScheduleLearned::class)],
)
abstract class PoemsDatabase : RoomDatabase() {
    abstract fun poems(): PoemsDao
    abstract fun collections(): CollectionsDao
}

/** Poems learned before repetitions appeared are to be repeated the day after they were written. */
class ScheduleLearned : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) = db.execSQL(
        """
        UPDATE poems SET nextReview = lastAcceptedAt / 86400000 + 1
        WHERE NOT EXISTS (SELECT 1 FROM lines WHERE poemId = poems.id AND NOT clean)
        """,
    )
}
