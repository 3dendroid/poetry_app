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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** The database file as the version 3 of the app left it. */
    private fun old(name: String, fill: SQLiteDatabase.() -> Unit) {
        val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/app.naizust.poems.PoemsDatabase/3.json").readText())
            .jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            schema["entities"]!!.jsonArray.map { it.jsonObject }.forEach { entity ->
                val table = entity["tableName"]!!.jsonPrimitive.content
                val indices = entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject }
                (listOf(entity) + indices).forEach {
                    db.execSQL(it["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.version = 3
            db.fill()
        }
    }

    @Test
    fun `poems of version 3 stay, and learned ones get a day of repetition`() = runTest {
        val day = LocalDate.of(2026, 12, 1).toEpochDay() * 86_400_000
        old("old.db") {
            execSQL("INSERT INTO poems VALUES (1, NULL, 'Выучено', 'Я', NULL, 'Раз', 1, $day), (2, NULL, 'Учу', 'Я', NULL, 'Два', 1, $day)")
            execSQL("INSERT INTO lines VALUES (1, 0, 'Раз', 1), (2, 0, 'Два', 0)")
        }
        val db = Room.databaseBuilder(context, PoemsDatabase::class.java, "old.db").build()
        val poems = PoemsRepository(db, TestClock()).list().first().associate { it.title to it.nextReview }
        db.close()
        assertEquals(mapOf("Выучено" to LocalDate.of(2026, 12, 2), "Учу" to null), poems)
    }
}
