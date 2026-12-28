package app.naizust.ui.library

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.naizust.core.searchForm
import app.naizust.core.words
import app.naizust.library.LibraryAuthor
import app.naizust.library.LibraryItem
import app.naizust.library.LibraryRepository
import app.naizust.poems.CollectionsRepository
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LibraryContent {
    data object Loading : LibraryContent
    data object Failed : LibraryContent
    data class Authors(val authors: List<LibraryAuthor>) : LibraryContent
    data class Found(val query: String, val authors: List<LibraryAuthor>, val items: List<LibraryItem>) : LibraryContent
}

private const val PAUSE_MS = 250L

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val library: LibraryRepository,
    collections: CollectionsRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val favorites: StateFlow<Set<String>> =
        collections.favorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val query: StateFlow<String> = saved.getStateFlow("query", "")
    private val attempts = MutableStateFlow(0)

    val content: StateFlow<LibraryContent> =
        combine(query.debounce { if (it.isEmpty()) 0 else PAUSE_MS }, attempts) { q, _ -> q }
            .mapLatest(::load)
            .stateIn(viewModelScope, SharingStarted.Lazily, LibraryContent.Loading)

    fun onQuery(text: String) { saved["query"] = text }

    fun retry() { attempts.value++ }

    private suspend fun load(query: String): LibraryContent = try {
        val authors = library.authors()
        if (words(query).isEmpty()) LibraryContent.Authors(authors)
        else LibraryContent.Found(query, authors.filter { it.matches(query) }, library.search(query))
    } catch (_: IOException) {
        LibraryContent.Failed
    } catch (_: SQLException) {
        LibraryContent.Failed
    }
}

/** Every word of the query starts one of the words of the name. */
private fun LibraryAuthor.matches(query: String): Boolean {
    val name = searchForm(name).split(' ')
    return searchForm(query).split(' ').all { part -> name.any { it.startsWith(part) } }
}

class AuthorViewModel(
    library: LibraryRepository,
    private val collections: CollectionsRepository,
    private val name: String,
) : ViewModel() {
    val favorite: StateFlow<Boolean> =
        collections.favorites().map { name in it }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setFavorite(favorite: Boolean) { viewModelScope.launch { collections.setFavorite(name, favorite) } }

    val poems: StateFlow<List<LibraryItem>> =
        flow { emit(library.byAuthor(name)) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val author: StateFlow<LibraryAuthor?> =
        flow { emit(library.authors().find { it.name == name }) }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)
}
