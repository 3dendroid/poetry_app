package app.naizust.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.naizust.library.LibraryRepository
import app.naizust.poems.NewPoem
import app.naizust.poems.PoemsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReadingState(
    val title: String,
    val author: String,
    val year: String?,
    val text: String,
    /** Id in the personal list, null if not added yet. */
    val myId: Long?,
    val own: Boolean,
)

/** Exactly one of [libraryId] and [myId] is set. */
class ReadingViewModel(
    private val poems: PoemsRepository,
    private val library: LibraryRepository,
    private val libraryId: String?,
    private val myId: Long?,
) : ViewModel() {
    /** null if not loaded yet or already deleted. */
    val state: StateFlow<ReadingState?> =
        (if (libraryId != null) fromLibrary(libraryId) else mine(myId!!))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun fromLibrary(id: String): Flow<ReadingState?> = flow {
        val poem = library.poem(id) ?: return@flow
        emitAll(
            poems.idByLibraryId(id).map { ReadingState(poem.title, poem.author, poem.year, poem.text, it, own = false) },
        )
    }

    private fun mine(id: Long): Flow<ReadingState?> = poems.poem(id).map { poem ->
        poem?.let { ReadingState(it.title, it.author, it.year, it.text, it.id, own = it.libraryId == null) }
    }

    fun learn() {
        val poem = state.value ?: return
        viewModelScope.launch { poems.add(NewPoem(libraryId, poem.title, poem.author, poem.year, poem.text)) }
    }

    fun delete() {
        val id = state.value?.myId ?: return
        viewModelScope.launch { poems.delete(id) }
    }
}
