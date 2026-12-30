package app.naizust.poems

import app.naizust.core.searchForm
import app.naizust.core.withoutInvisible
import app.naizust.core.writingLines
import java.time.LocalDate
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val FORMAT = 1
private val DAYS = 0..LocalDate.MAX.toEpochDay()

@Serializable
data class BackupPoem(
    val libraryId: String?,
    val title: String,
    val author: String,
    val year: String?,
    val text: String,
    val addedAt: Long,
    val lastAcceptedAt: Long?,
    /** Zero-based numbers of the clean lines. */
    val cleanLines: List<Int>,
    /** The day of the next repetition, counted from 1970-01-01. Files saved by older versions do not have it. */
    val nextReview: Long? = null,
    val reviewStep: Int = 0,
)

/** Exactly one of [libraryId] and [own], the place of an own poem in [BackupFile.poems], is set. */
@Serializable
data class BackupRef(val libraryId: String? = null, val own: Int? = null, val title: String, val author: String)

@Serializable
data class BackupCollection(val name: String, val poems: List<BackupRef>)

/** Files saved by the first versions have only poems. [practiceDays] are counted from 1970-01-01. */
@Serializable
data class BackupFile(
    @OptIn(ExperimentalSerializationApi::class) @EncodeDefault val format: Int = FORMAT,
    val poems: List<BackupPoem>,
    val favoriteAuthors: List<String> = emptyList(),
    val collections: List<BackupCollection> = emptyList(),
    val practiceDays: List<Long> = emptyList(),
)

class BadBackupException(cause: Throwable? = null) : Exception("Not a file with saved poems", cause)

internal fun encodeBackup(file: BackupFile): String = Json.encodeToString(file)

/** Validates the whole file before anything reaches the database. */
internal fun decodeBackup(json: String): BackupFile {
    val file = try {
        Json.decodeFromString<BackupFile>(json)
    } catch (e: SerializationException) {
        throw BadBackupException(e)
    }
    val valid = file.format == FORMAT && file.poems.all { poem ->
        val lines = writingLines(poem.text).indices
        !lines.isEmpty() && poem.cleanLines.all { it in lines } && poem.reviewStep in 0..<Int.MAX_VALUE &&
            (poem.nextReview == null || poem.nextReview in DAYS)
    } && file.collections.all { collection ->
        collection.name.isNotBlank() &&
            collection.poems.all { if (it.own == null) it.libraryId != null else it.libraryId == null && it.own in file.poems.indices }
    } && file.practiceDays.all { it in DAYS }
    if (!valid) throw BadBackupException()
    return file.copy(poems = file.poems.map { it.copy(text = it.text.withoutInvisible()) })
}

/** Identity of a poem: a library poem by its id, an own one by its content. */
internal fun sameness(libraryId: String?, author: String, title: String, text: String): String =
    libraryId ?: listOf(author, title, text).joinToString("|", transform = ::searchForm)
