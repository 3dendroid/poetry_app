package app.naizust.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.naizust.poems.BadBackupException
import app.naizust.poems.PoemSummary
import app.naizust.poems.PoemsRepository
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface HomeMessage {
    data object Saved : HomeMessage
    data object SaveFailed : HomeMessage
    data object BadFile : HomeMessage
    data class Loaded(val count: Int) : HomeMessage
}

private const val MAX_BACKUP_BYTES = 20_000_000

class HomeViewModel(private val repository: PoemsRepository) : ViewModel() {
    /** null until the list is loaded; otherwise the empty state would flash. */
    val poems: StateFlow<List<PoemSummary>?> =
        repository.list().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableStateFlow<HomeMessage?>(null)
    val message: StateFlow<HomeMessage?> = _message

    fun messageShown() { _message.value = null }

    fun save(open: () -> OutputStream?) {
        viewModelScope.launch {
            _message.value = try {
                val json = repository.exportJson()
                withContext(Dispatchers.IO) {
                    (open() ?: throw IOException("Could not open the file")).use { it.write(json.toByteArray()) }
                }
                HomeMessage.Saved
            } catch (_: IOException) {
                HomeMessage.SaveFailed
            }
        }
    }

    fun load(open: () -> InputStream?) {
        viewModelScope.launch {
            _message.value = try {
                HomeMessage.Loaded(repository.importJson(withContext(Dispatchers.IO) { read(open()) }))
            } catch (_: IOException) {
                HomeMessage.BadFile
            } catch (_: BadBackupException) {
                HomeMessage.BadFile
            }
        }
    }

    /** Any file can be picked, so files that are too big are not read to the end. */
    private fun read(stream: InputStream?): String = (stream ?: throw IOException("Could not open the file")).use { input ->
        val buffer = ByteArray(MAX_BACKUP_BYTES + 1)
        var size = 0
        while (size < buffer.size) {
            val n = input.read(buffer, size, buffer.size - size)
            if (n < 0) break
            size += n
        }
        if (size > MAX_BACKUP_BYTES) throw IOException("The file is too big")
        String(buffer, 0, size)
    }
}
