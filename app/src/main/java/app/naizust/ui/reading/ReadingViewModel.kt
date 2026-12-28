package app.naizust.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.naizust.library.LibraryRepository
import app.naizust.poems.CollectionsRepository
import app.naizust.poems.NewPoem
import app.naizust.poems.PoemCollection
import app.naizust.poems.PoemRef
import app.naizust.poems.PoemsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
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
    /** null for an own poem. */
    val libraryId: String?,
) {
    val own: Boolean get() = libraryId == null
    val ref: PoemRef get() = PoemRef(libraryId, myId.takeIf { own }, title, author)
}

/** Exactly one of [libraryId] and [myId] is set. */
class ReadingViewModel(
    private val poems: PoemsRepository,
    private val collections: CollectionsRepository,
    private val library: LibraryRepository,
    private val libraryId: String?,
    private val myId: Long?,
) : ViewModel() {
    /** null if not loaded yet or already deleted. */
    val state: StateFlow<ReadingState?> =
        (if (libraryId != null) fromLibrary(libraryId) else mine(myId!!))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** null until loaded. */
    val allCollections: StateFlow<List<PoemCollection>?> =
        collections.list().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val chosenCollections: StateFlow<Set<Long>> = state.filterNotNull().map { it.ref }.distinctUntilChanged()
        .flatMapLatest(collections::containing)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private fun fromLibrary(id: String): Flow<ReadingState?> = flow {
        val poem = library.poem(id) ?: return@flow
        emitAll(
            poems.idByLibraryId(id).map { ReadingState(poem.title, poem.author, poem.year, poem.text, it, id) },
        )
    }

    private fun mine(id: Long): Flow<ReadingState?> = poems.poem(id).map { poem ->
        poem?.let { ReadingState(it.title, it.author, it.year, it.text, it.id, it.libraryId) }
    }

    fun learn() {
        val poem = state.value ?: return
        viewModelScope.launch { poems.add(NewPoem(libraryId, poem.title, poem.author, poem.year, poem.text)) }
    }

    fun collect(collection: Long, contains: Boolean) {
        val poem = state.value?.ref ?: return
        viewModelScope.launch { collections.setContains(collection, poem, contains) }
    }

    fun collectInNew(name: String) {
        val poem = state.value?.ref ?: return
        viewModelScope.launch { collections.setContains(collections.create(name), poem, true) }
    }

    fun delete() {
        val id = state.value?.myId ?: return
        viewModelScope.launch { poems.delete(id) }
    }
}
