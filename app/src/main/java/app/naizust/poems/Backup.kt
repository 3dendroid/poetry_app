package app.naizust.poems

import app.naizust.core.searchForm
import app.naizust.core.withoutInvisible
import app.naizust.core.writingLines
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val FORMAT = 1

@Serializable
data class BackupPoem(
    val libraryId: String?,
    val title: String,
    val author: String,
    val year: String?,
    val text: String,
    val addedAt: Long,
    val lastAcceptedAt: Long?,
    /** Номера чистых строк, с нуля. */
    val cleanLines: List<Int>,
)

@Serializable
data class BackupFile(
    @OptIn(ExperimentalSerializationApi::class) @EncodeDefault val format: Int = FORMAT,
    val poems: List<BackupPoem>,
)

class BadBackupException(cause: Throwable? = null) : Exception("Файл не похож на сохранённые стихи", cause)

internal fun encodeBackup(poems: List<BackupPoem>): String = Json.encodeToString(BackupFile(poems = poems))

/** Проверяет файл целиком, прежде чем что-либо попадёт в базу. */
internal fun decodeBackup(json: String): List<BackupPoem> {
    val file = try {
        Json.decodeFromString<BackupFile>(json)
    } catch (e: SerializationException) {
        throw BadBackupException(e)
    }
    val valid = file.format == FORMAT && file.poems.all { poem ->
        val lines = writingLines(poem.text).indices
        !lines.isEmpty() && poem.cleanLines.all { it in lines }
    }
    if (!valid) throw BadBackupException()
    return file.poems.map { it.copy(text = it.text.withoutInvisible()) }
}

/** Одно и то же стихотворение: из библиотеки — по её номеру, своё — по содержанию. */
internal fun sameness(libraryId: String?, author: String, title: String, text: String): String =
    libraryId ?: listOf(author, title, text).joinToString("|", transform = ::searchForm)
