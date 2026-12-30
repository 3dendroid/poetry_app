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
import java.time.Clock
import java.time.LocalDate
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
    private val clock: Clock,
) : ViewModel() {
    private val attempts = MutableStateFlow(0)
    private val day = MutableStateFlow(LocalDate.now(clock))

    /** Null while loading and when the library cannot be opened. */
    val poemOfTheDay: StateFlow<LibraryItem?> = combine(day, attempts) { day, _ -> day }.mapLatest {
        try {
            library.poemOfTheDay(it)
        } catch (_: IOException) {
            null
        } catch (_: SQLException) {
            null
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    /** The app may have stayed open since yesterday. */
    fun updateDay() { day.value = LocalDate.now(clock) }

    val favorites: StateFlow<Set<String>> =
        collections.favorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val query: StateFlow<String> = saved.getStateFlow("query", "")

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

/** Stands for poems without a date among the decades. */
const val NO_DATE = 0

/** [decades] and [hasKnown] are what can be chosen for this author, [decade] and [known] are what is chosen. */
data class AuthorPoems(
    val items: List<LibraryItem>,
    val decades: List<Int>,
    val hasKnown: Boolean,
    val decade: Int?,
    val known: Boolean,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class AuthorViewModel(
    library: LibraryRepository,
    private val collections: CollectionsRepository,
    private val name: String,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val favorite: StateFlow<Boolean> =
        collections.favorites().map { name in it }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setFavorite(favorite: Boolean) { viewModelScope.launch { collections.setFavorite(name, favorite) } }

    val query: StateFlow<String> = saved.getStateFlow("query", "")
    private val known = saved.getStateFlow("known", false)
    private val decade = saved.getStateFlow<Int?>("decade", null)

    fun onQuery(text: String) { saved["query"] = text }
    fun onKnown(only: Boolean) { saved["known"] = only }
    fun onDecade(decade: Int?) { saved["decade"] = decade }
    fun reset() { onQuery(""); onKnown(false); onDecade(null) }

    private val all = flow { emit(library.byAuthor(name)) }
    private val found = query.debounce { if (it.isEmpty()) 0 else PAUSE_MS }.mapLatest { library.byAuthor(name, it) }

    /** Null while loading. */
    val poems: StateFlow<AuthorPoems?> =
        combine(all, found, known, decade) { all, found, known, decade ->
            val items = found.filter { (!known || it.known) && (decade == null || decade in it.shownDecades) }
            AuthorPoems(
                items = if (decade == null) items else items.sortedBy { it.year },
                decades = all.flatMap { it.shownDecades }.distinct().sortedBy { if (it == NO_DATE) Int.MAX_VALUE else it },
                hasKnown = all.any { it.known },
                decade = decade,
                known = known,
            )
        }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    private val LibraryItem.shownDecades get() = decades.ifEmpty { listOf(NO_DATE) }

    val author: StateFlow<LibraryAuthor?> =
        flow { emit(library.authors().find { it.name == name }) }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)
}
