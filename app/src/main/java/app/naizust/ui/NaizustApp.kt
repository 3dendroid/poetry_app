package app.naizust.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.naizust.AppContainer
import app.naizust.ui.home.HomeScreen
import app.naizust.ui.home.HomeViewModel
import app.naizust.ui.library.AuthorScreen
import app.naizust.ui.library.AuthorViewModel
import app.naizust.ui.library.LibraryScreen
import app.naizust.ui.library.LibraryViewModel
import app.naizust.ui.reading.ReadingScreen
import app.naizust.ui.reading.ReadingViewModel
import app.naizust.ui.writing.WritingScreen
import app.naizust.ui.writing.WritingViewModel
import kotlinx.serialization.Serializable

@Serializable data object Home
@Serializable data object Library
@Serializable data class Author(val name: String)
@Serializable data class LibraryPoem(val id: String)
@Serializable data class MyPoem(val id: Long)
@Serializable data class Writing(val id: Long)
@Serializable data class Edit(val id: Long? = null)

@Composable
fun NaizustApp(container: AppContainer) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Home) {
        composable<Home> { HomeRoute(container, nav) }
        composable<Library> { LibraryRoute(container, nav) }
        composable<Author> { entry ->
            val author = entry.toRoute<Author>().name
            val vm = viewModel { AuthorViewModel(container.library, author) }
            val poems by vm.poems.collectAsStateWithLifecycle()
            AuthorScreen(author, poems, onPoem = { nav.navigate(LibraryPoem(it)) }, onBack = nav::popBackStack)
        }
        composable<LibraryPoem> { ReadingRoute(container, nav, libraryId = it.toRoute<LibraryPoem>().id, myId = null) }
        composable<MyPoem> { ReadingRoute(container, nav, libraryId = null, myId = it.toRoute<MyPoem>().id) }
        composable<Writing> { WritingRoute(container, nav, it.toRoute<Writing>().id) }
        composable<Edit> { }
    }
}

@Composable
private fun HomeRoute(container: AppContainer, nav: NavController) {
    val vm = viewModel { HomeViewModel(container.poems) }
    val poems by vm.poems.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(container.clock.instant()) }
    LifecycleResumeEffect(Unit) {
        now = container.clock.instant()
        onPauseOrDispose { }
    }
    HomeScreen(
        poems = poems,
        now = now,
        zone = container.clock.zone,
        onOpen = { nav.navigate(MyPoem(it)) },
        onAddFromLibrary = { nav.navigate(Library) },
        onAddOwn = { nav.navigate(Edit()) },
    )
}

@Composable
private fun LibraryRoute(container: AppContainer, nav: NavController) {
    val vm = viewModel { LibraryViewModel(container.library, createSavedStateHandle()) }
    val query by vm.query.collectAsStateWithLifecycle()
    val content by vm.content.collectAsStateWithLifecycle()
    LibraryScreen(
        query = query,
        content = content,
        onQuery = vm::onQuery,
        onRetry = vm::retry,
        onAuthor = { nav.navigate(Author(it)) },
        onPoem = { nav.navigate(LibraryPoem(it)) },
        onAddOwn = { nav.navigate(Edit()) },
        onBack = nav::popBackStack,
    )
}

@Composable
private fun ReadingRoute(container: AppContainer, nav: NavController, libraryId: String?, myId: Long?) {
    val vm = viewModel { ReadingViewModel(container.poems, container.library, libraryId, myId) }
    val state by vm.state.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state != null) shown = true
        else if (shown) nav.popBackStack()
    }
    ReadingScreen(
        state = state,
        onLearn = vm::learn,
        onWrite = { nav.navigate(Writing(it)) },
        onEdit = { nav.navigate(Edit(it)) },
        onDelete = vm::delete,
        onBack = nav::popBackStack,
    )
}

@Composable
private fun WritingRoute(container: AppContainer, nav: NavController, id: Long) {
    val vm = viewModel { WritingViewModel(container.poems, id, createSavedStateHandle()) }
    val state by vm.state.collectAsStateWithLifecycle()
    val input by vm.input.collectAsStateWithLifecycle()
    val title by vm.title.collectAsStateWithLifecycle()
    WritingScreen(title, state, input, actions = vm, onBack = nav::popBackStack)
}
