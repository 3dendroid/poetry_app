package app.naizust.poems

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

private val PARUS = PoemRef("abc", null, "Парус", "Михаил Лермонтов")

@RunWith(AndroidJUnit4::class)
class CollectionsRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val opened = mutableListOf<PoemsDatabase>()

    private inner class Phone {
        val db = Room.inMemoryDatabaseBuilder(context, PoemsDatabase::class.java).build().also { opened += it }
        val poems = PoemsRepository(db, TestClock())
        val collections = CollectionsRepository(db)
        suspend fun own(title: String) = PoemRef(null, poems.add(NewPoem(null, title, "Я", null, "Раз $title")), title, "Я")
        suspend fun content() = collections.list().first().associate { c -> c.name to collections.poems(c.id).first().map { it.title } }
    }

    private val phone = Phone()

    @After
    fun close() = opened.forEach { it.close() }

    @Test
    fun `favorite author is added once and removed`() = runTest {
        repeat(2) { phone.collections.setFavorite("Афанасий Фет", true) }
        assertEquals(setOf("Афанасий Фет"), phone.collections.favorites().first())
        phone.collections.setFavorite("Афанасий Фет", false)
        assertEquals(emptySet<String>(), phone.collections.favorites().first())
    }

    @Test
    fun `a poem can be in several collections, once in each`() = runTest {
        val winter = phone.collections.create(" О зиме ")
        val love = phone.collections.create("О любви")
        assertEquals(winter, phone.collections.create("О зиме"))
        val own = phone.own("Моё")
        for (poem in listOf(PARUS, own, PARUS)) phone.collections.setContains(winter, poem, true)
        phone.collections.setContains(love, PARUS, true)
        assertEquals(mapOf("О зиме" to listOf("Парус", "Моё"), "О любви" to listOf("Парус")), phone.content())
        assertEquals(listOf(2, 1), phone.collections.list().first().map { it.count })
        assertEquals(setOf(winter, love), phone.collections.containing(PARUS).first())
        assertEquals(setOf(winter), phone.collections.containing(own).first())
        phone.collections.setContains(winter, PARUS, false)
        assertEquals(setOf(love), phone.collections.containing(PARUS).first())
        assertEquals(listOf("Моё"), phone.content()["О зиме"])
    }

    @Test
    fun `an edited own poem has the new title and a deleted one leaves the collection`() = runTest {
        val id = phone.collections.create("Свои")
        val own = phone.own("Старое")
        phone.collections.setContains(id, own, true)
        phone.poems.edit(own.poemId!!, "Новое", "Я", "Раз")
        assertEquals(listOf("Новое"), phone.content()["Свои"])
        phone.poems.delete(own.poemId)
        assertEquals(emptyList<String>(), phone.content()["Свои"])
    }

    @Test
    fun `deleting a collection keeps the poems`() = runTest {
        val id = phone.collections.create("Свои")
        phone.collections.setContains(id, phone.own("Моё"), true)
        phone.collections.rename(id, "Мои")
        assertEquals(setOf("Мои"), phone.content().keys)
        phone.collections.delete(id)
        assertEquals(emptyMap<String, List<String>>(), phone.content())
        assertEquals(1, phone.poems.list().first().size)
    }

    @Test
    fun `favorites and collections come back from a file and join those already there`() = runTest {
        phone.own("Лишнее")
        val winter = phone.collections.create("О зиме")
        for (poem in listOf(PARUS, phone.own("Моё"))) phone.collections.setContains(winter, poem, true)
        phone.collections.setFavorite("Афанасий Фет", true)
        val json = phone.poems.exportJson()

        val other = Phone()
        val there = other.collections.create("О зиме")
        other.collections.setContains(there, PoemRef("xyz", null, "Зима", "Фет"), true)
        assertEquals(2, other.poems.importJson(json))
        assertEquals(0, other.poems.importJson(json))
        assertEquals(mapOf("О зиме" to listOf("Зима", "Парус", "Моё")), other.content())
        assertEquals(setOf("Афанасий Фет"), other.collections.favorites().first())
    }

    @Test
    fun `file with a broken collection changes nothing`() {
        val bad = listOf("""{"own":0,"title":"","author":""}""", """{"title":"","author":""}""")
        for (ref in bad) {
            assertThrows(BadBackupException::class.java) {
                kotlinx.coroutines.runBlocking {
                    phone.poems.importJson("""{"format":1,"poems":[],"collections":[{"name":"А","poems":[$ref]}]}""")
                }
            }
        }
        runTest { assertEquals(emptyMap<String, List<String>>(), phone.content()) }
    }

    @Test
    fun `learned poems are counted and covers are different authors in the order of adding`() = runTest {
        val id = phone.collections.create("О море")
        val empty = phone.collections.create("Пустая")
        val untitled = PoemRef(null, phone.poems.add(NewPoem(null, "Моё море", "", null, "Раз\nДва")), "Моё море", "")
        val other = PoemRef("xyz", null, "Волны", "Михаил Лермонтов")
        for (poem in listOf(PARUS, untitled, other)) phone.collections.setContains(id, poem, true)
        suspend fun sea() = phone.collections.list().first().first()
        val covers = listOf("Михаил Лермонтов", "Моё море")
        assertEquals(PoemCollection(id, "О море", 3, 0, covers), sea())
        assertEquals(PoemCollection(empty, "Пустая", 0), phone.collections.list().first().last())

        phone.poems.startAttempt(untitled.poemId!!, 0..1)
        phone.poems.acceptLine(untitled.poemId, 0)
        assertEquals("half is not enough", 0, sea().learned)
        phone.poems.acceptLine(untitled.poemId, 1)
        assertEquals(1, sea().learned)
        val parus = phone.poems.add(NewPoem("abc", "Парус", "Михаил Лермонтов", null, "Раз"))
        assertEquals(1, sea().learned)
        phone.poems.startAttempt(parus, 0..0)
        phone.poems.acceptLine(parus, 0)
        assertEquals(PoemCollection(id, "О море", 3, 2, covers), sea())
    }

    /** The database of an old version is made from its saved schema. */
    private fun old(version: Int, vararg more: String) {
        val file = context.getDatabasePath("old$version.db").apply { parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/app.naizust.poems.PoemsDatabase/$version.json").readText())
            .jsonObject.getValue("database").jsonObject
        fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
                val sql = listOf(entity.text("createSql")) + entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject.text("createSql") }
                sql.forEach { old.execSQL(it.replace("\${TABLE_NAME}", entity.text("tableName"))) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
            old.execSQL("INSERT INTO poems VALUES(7, 'abc', 'Парус', 'Лермонтов', '1832', 'Раз\nДва', 5, 6)")
            old.execSQL("INSERT INTO lines VALUES(7, 0, 'Раз', 1), (7, 1, 'Два', 0)")
            old.execSQL("INSERT INTO attempts VALUES(7, 0, 1, 1, 1)")
            more.forEach(old::execSQL)
            old.version = version
        }
    }

    private suspend fun checkUpdated(version: Int): PoemsDatabase {
        val db = Room.databaseBuilder(context, PoemsDatabase::class.java, "old$version.db").build().also { opened += it }
        val poem = PoemsRepository(db, TestClock()).poem(7).first()!!
        assertEquals("Парус", poem.title)
        assertEquals(listOf(true, false), poem.lines.map { it.clean })
        assertEquals(Attempt(0..1, 1, true), poem.attempt)
        assertEquals(emptySet<LocalDate>(), PoemsRepository(db, TestClock()).practice().days)
        return db
    }

    @Test
    fun `poems and progress survive the update from version 1`() = runTest {
        old(1)
        val collections = CollectionsRepository(checkUpdated(1))
        collections.setContains(collections.create("А"), PARUS, true)
        assertEquals(1, collections.list().first().single().count)
    }

    @Test
    fun `collections and favorites survive the update from version 2`() = runTest {
        old(
            2,
            "INSERT INTO favorite_authors VALUES('Афанасий Фет')",
            "INSERT INTO collections VALUES(3, 'О море')",
            "INSERT INTO collection_poems VALUES(1, 3, 'abc', NULL, 'Парус', 'Лермонтов'), (2, 3, NULL, 7, 'Парус', 'Лермонтов')",
        )
        val collections = CollectionsRepository(checkUpdated(2))
        assertEquals(PoemCollection(3, "О море", 2, 0, listOf("Лермонтов")), collections.list().first().single())
        assertEquals(setOf("Афанасий Фет"), collections.favorites().first())
    }
}
