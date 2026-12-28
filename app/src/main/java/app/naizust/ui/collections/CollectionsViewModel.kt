package app.naizust.ui.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.naizust.poems.CollectionsRepository
import app.naizust.poems.PoemCollection
import app.naizust.poems.PoemRef
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The list of collections and, if [id] is set, the poems of one of them. */
class CollectionsViewModel(private val repository: CollectionsRepository, private val id: Long? = null) : ViewModel() {
    /** null until loaded. */
    val collections: StateFlow<List<PoemCollection>?> =
        repository.list().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val poems: StateFlow<List<PoemRef>?> =
        repository.poems(id ?: 0).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun create(name: String) { viewModelScope.launch { repository.create(name) } }

    fun rename(name: String) { viewModelScope.launch { repository.rename(id!!, name) } }

    fun delete() { viewModelScope.launch { repository.delete(id!!) } }
}
