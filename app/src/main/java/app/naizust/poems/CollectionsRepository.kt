package app.naizust.poems

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.withTransaction
import app.naizust.core.searchForm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "favorite_authors")
data class FavoriteRow(@PrimaryKey val author: String)

@Entity(tableName = "collections", indices = [Index("name", unique = true)])
data class CollectionRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

/** Exactly one of [libraryId] and [poemId] (an own poem) is set. The title and author are copied from the library. */
@Entity(
    tableName = "collection_poems",
    foreignKeys = [
        ForeignKey(CollectionRow::class, ["id"], ["collectionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(PoemRow::class, ["id"], ["poemId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("collectionId", "libraryId", unique = true), Index("collectionId", "poemId", unique = true), Index("poemId")],
)
data class CollectionPoemRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionId: Long,
    val libraryId: String?,
    val poemId: Long?,
    val title: String,
    val author: String,
)

/** [covers] are the authors, or the titles of own poems without one, in the order of adding. */
data class PoemCollection(
    val id: Long,
    val name: String,
    val count: Int,
    val learned: Int = 0,
    val covers: List<String> = emptyList(),
)

/** A poem of a collection, or an empty collection. A poem is learned if it is being learned and all its lines are clean. */
data class CollectedRow(val id: Long, val name: String, val cover: String?, val learned: Boolean)

/** A poem of a collection: from the library, even if it is being learned, or an own one. */
data class PoemRef(val libraryId: String?, val poemId: Long?, val title: String, val author: String)

@Dao
interface CollectionsDao {
    @Query("SELECT author FROM favorite_authors ORDER BY author")
    fun favorites(): Flow<List<String>>

    @Query("SELECT author FROM favorite_authors ORDER BY author")
    suspend fun allFavorites(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(row: FavoriteRow)

    @Query("DELETE FROM favorite_authors WHERE author = :author")
    suspend fun removeFavorite(author: String)

    @Query(
        """
        SELECT c.id, c.name,
            COALESCE(NULLIF(COALESCE(p.author, cp.author), ''), p.title, cp.title) AS cover,
            p.id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM lines l WHERE l.poemId = p.id AND NOT l.clean) AS learned
        FROM collections c
        LEFT JOIN collection_poems cp ON cp.collectionId = c.id
        LEFT JOIN poems p ON p.id = cp.poemId OR p.libraryId = cp.libraryId
        ORDER BY cp.id
        """,
    )
    fun collected(): Flow<List<CollectedRow>>

    @Query("SELECT * FROM collections ORDER BY id")
    suspend fun allCollections(): List<CollectionRow>

    @Query("SELECT id FROM collections WHERE name = :name")
    suspend fun idByName(name: String): Long?

    @Insert
    suspend fun insert(row: CollectionRow): Long

    @Query("UPDATE collections SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        """
        SELECT c.libraryId, c.poemId, COALESCE(p.title, c.title) AS title, COALESCE(p.author, c.author) AS author
        FROM collection_poems c LEFT JOIN poems p ON p.id = c.poemId
        WHERE c.collectionId = :id ORDER BY c.id
        """,
    )
    fun poems(id: Long): Flow<List<PoemRef>>

    @Query("SELECT * FROM collection_poems ORDER BY id")
    suspend fun allPoems(): List<CollectionPoemRow>

    @Query("SELECT collectionId FROM collection_poems WHERE libraryId = :libraryId OR poemId = :poemId")
    fun containing(libraryId: String?, poemId: Long?): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addPoem(row: CollectionPoemRow)

    @Query("DELETE FROM collection_poems WHERE collectionId = :id AND (libraryId = :libraryId OR poemId = :poemId)")
    suspend fun removePoem(id: Long, libraryId: String?, poemId: Long?)
}

class CollectionsRepository(private val db: PoemsDatabase) {
    private val dao = db.collections()

    fun favorites(): Flow<Set<String>> = dao.favorites().map { it.toSet() }

    suspend fun setFavorite(author: String, favorite: Boolean) =
        if (favorite) dao.addFavorite(FavoriteRow(author)) else dao.removeFavorite(author)

    /** By name. */
    fun list(): Flow<List<PoemCollection>> = dao.collected().map { rows ->
        rows.groupBy { it.id }.map { (id, poems) ->
            val covers = poems.mapNotNull { it.cover }
            PoemCollection(id, poems.first().name, covers.size, poems.count { it.learned }, covers.distinct())
        }.sortedBy { searchForm(it.name) }
    }

    fun poems(id: Long): Flow<List<PoemRef>> = dao.poems(id)

    fun containing(poem: PoemRef): Flow<Set<Long>> = dao.containing(poem.libraryId, poem.poemId).map { it.toSet() }

    /** Returns the existing collection if there is one with this name. */
    suspend fun create(name: String): Long = db.withTransaction {
        dao.idByName(name.trim()) ?: dao.insert(CollectionRow(name = name.trim()))
    }

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim())

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun setContains(id: Long, poem: PoemRef, contains: Boolean) =
        if (contains) dao.addPoem(CollectionPoemRow(0, id, poem.libraryId, poem.poemId, poem.title, poem.author))
        else dao.removePoem(id, poem.libraryId, poem.poemId)
}
