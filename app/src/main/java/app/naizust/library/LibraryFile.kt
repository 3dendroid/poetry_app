package app.naizust.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Библиотека лежит вне резервной копии: она и так приходит вместе с приложением. */
suspend fun openLibrary(context: Context): SQLiteDatabase = withContext(Dispatchers.IO) {
    val version = context.assets.open("library.version").use { it.reader().readText().trim() }
    val file = libraryFile(context.noBackupFilesDir, version) { context.assets.open("library.db") }
    SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
}

internal fun libraryFile(dir: File, version: String, open: () -> InputStream): File {
    val file = File(dir, "library-$version.db")
    if (!file.exists()) {
        dir.listFiles { f -> f.name.startsWith("library") }?.forEach { it.delete() }
        val partial = File(dir, "library.partial")
        open().use { input -> partial.outputStream().use { input.copyTo(it) } }
        check(partial.renameTo(file)) { "Не удалось сохранить библиотеку" }
    }
    return file
}
