package app.naizust.ui

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.NotificationManager
import android.os.Build
import androidx.activity.BackEventCompat.Companion.EDGE_RIGHT
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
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
import app.naizust.Settings
import app.naizust.ui.about.AboutScreen
import app.naizust.ui.collections.CollectionScreen
import app.naizust.ui.collections.CollectionsViewModel
import app.naizust.ui.edit.EditScreen
import app.naizust.ui.edit.EditViewModel
import app.naizust.ui.home.HomeScreen
import app.naizust.ui.home.HomeViewModel
import app.naizust.ui.library.AuthorScreen
import app.naizust.ui.library.AuthorViewModel
import app.naizust.ui.library.LibraryScreen
import app.naizust.ui.library.LibraryViewModel
import app.naizust.ui.reading.ReadingScreen
import app.naizust.ui.reading.ReadingViewModel
import app.naizust.ui.settings.SettingsScreen
import app.naizust.ui.writing.WritingScreen
import app.naizust.ui.writing.WritingViewModel
import app.naizust.updateReminder
import java.time.LocalDate
import kotlinx.serialization.Serializable

@Serializable data object Home
@Serializable data object Library
@Serializable data class Collection(val id: Long)
@Serializable data class Author(val name: String)
@Serializable data class LibraryPoem(val id: String)
@Serializable data class MyPoem(val id: Long)
@Serializable data class Writing(val id: Long)
@Serializable data class Edit(val id: Long? = null)
@Serializable data object Preferences
@Serializable data object About

/** The default is 700 ms: the old screen seems to be stuck. */
private const val TRANSITION_MS = 100

/** The page follows the finger, this is the time of the whole way. */
private const val GESTURE_MS = 200

/** During a transition the screen is not RESUMED yet, so a quick second tap is ignored. */
private val NavController.settled get() = currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

private fun NavController.back() { if (settled) popBackStack() }

private fun NavController.open(route: Any) { if (settled) navigate(route) }

/** Tabs replace each other, so that back always leads to the library. */
private fun NavController.openTab(route: Any) {
    if (settled) navigate(route) {
        popUpTo<Library>()
        launchSingleTop = true
    }
}

@Composable
fun NaizustApp(container: AppContainer, openHome: Boolean = false) {
    val nav = rememberNavController()
    NavHost(
        nav,
        startDestination = Library,
        enterTransition = { fadeIn(tween(TRANSITION_MS)) },
        exitTransition = { fadeOut(tween(TRANSITION_MS)) },
        // By default the back gesture shrinks the page into a card over the previous one.
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { edge ->
            slideOutHorizontally(tween(GESTURE_MS, easing = LinearEasing)) { if (edge == EDGE_RIGHT) -it else it }
        },
    ) {
        composable<Home> { HomeRoute(container, nav) }
        composable<Library> { LibraryRoute(container, nav) }
        composable<Collection> { CollectionRoute(container, nav, it.toRoute<Collection>().id) }
        composable<Author> { entry ->
            val author = entry.toRoute<Author>().name
            val vm = viewModel { AuthorViewModel(container.library, container.collections, author, createSavedStateHandle()) }
            val poems by vm.poems.collectAsStateWithLifecycle()
            val details by vm.author.collectAsStateWithLifecycle()
            val favorite by vm.favorite.collectAsStateWithLifecycle()
            val query by vm.query.collectAsStateWithLifecycle()
            AuthorScreen(
                name = author,
                author = details,
                query = query,
                poems = poems,
                favorite = favorite,
                onFavorite = vm::setFavorite,
                onQuery = vm::onQuery,
                onKnown = vm::onKnown,
                onDecade = vm::onDecade,
                onReset = vm::reset,
                onPoem = { nav.open(LibraryPoem(it)) },
                onBack = nav::back,
            )
        }
        composable<LibraryPoem> { ReadingRoute(container, nav, libraryId = it.toRoute<LibraryPoem>().id, myId = null) }
        composable<MyPoem> { ReadingRoute(container, nav, libraryId = null, myId = it.toRoute<MyPoem>().id) }
        composable<Writing> { WritingRoute(container, nav, it.toRoute<Writing>().id) }
        composable<Edit> { EditRoute(container, nav, it.toRoute<Edit>().id) }
        composable<Preferences> { SettingsRoute(nav) }
        composable<About> { AboutScreen(onBack = nav::back) }
    }
    LaunchedEffect(Unit) { if (openHome) nav.navigate(Home) }
}

@Composable
private fun HomeRoute(container: AppContainer, nav: NavController) {
    val vm = viewModel { HomeViewModel(container.poems) }
    val poems by vm.poems.collectAsStateWithLifecycle()
    val collectionsVm = viewModel { CollectionsViewModel(container.collections) }
    val collections by collectionsVm.collections.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(container.clock.instant()) }
    LifecycleResumeEffect(Unit) {
        now = container.clock.instant()
        onPauseOrDispose { }
    }
    val message by vm.message.collectAsStateWithLifecycle()
    val files = LocalContext.current.contentResolver
    val save = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        // "t" truncates the old content when an existing file is picked
        if (uri != null) vm.save { files.openOutputStream(uri, "wt") }
    }
    val load = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) vm.load { files.openInputStream(uri) }
    }
    HomeScreen(
        poems = poems,
        collections = collections,
        now = now,
        zone = container.clock.zone,
        onOpen = { nav.open(MyPoem(it)) },
        onAddFromLibrary = { nav.openTab(Library) },
        onAddOwn = { nav.open(Edit()) },
        onCollection = { nav.open(Collection(it)) },
        onCreateCollection = collectionsVm::create,
        onSave = { save.launch("stihi-${LocalDate.now(container.clock)}.json") },
        onLoad = { load.launch(arrayOf("*/*")) },
        onSettings = { nav.open(Preferences) },
        onAbout = { nav.open(About) },
        message = message,
        onMessageShown = vm::messageShown,
    )
}

/** The settings are applied when the activity starts, so a change restarts it; the open screens are kept. */
@Composable
private fun SettingsRoute(nav: NavController) {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val settings = Settings(context)
    val notifications = context.getSystemService(NotificationManager::class.java)
    var reminder by remember { mutableStateOf(settings.reminder && notifications.areNotificationsEnabled()) }
    var refused by remember { mutableStateOf(false) }
    fun remind(on: Boolean) {
        reminder = on && notifications.areNotificationsEnabled()
        refused = on && !reminder
        settings.reminder = reminder
        updateReminder(context)
    }
    val permission = rememberLauncherForActivityResult(RequestPermission()) { remind(true) }
    SettingsScreen(
        theme = settings.theme,
        language = settings.language,
        textSize = settings.textSize,
        reminder = reminder,
        reminderRefused = refused,
        onTheme = { settings.theme = it; activity?.recreate() },
        onLanguage = { settings.language = it; activity?.recreate() },
        onTextSize = { settings.textSize = it; activity?.recreate() },
        onReminder = { on ->
            if (on && !notifications.areNotificationsEnabled() && Build.VERSION.SDK_INT >= 33) permission.launch(POST_NOTIFICATIONS)
            else remind(on)
        },
        onBack = nav::back,
    )
}

@Composable
private fun LibraryRoute(container: AppContainer, nav: NavController) {
    val vm = viewModel { LibraryViewModel(container.library, container.collections, createSavedStateHandle(), container.clock) }
    val query by vm.query.collectAsStateWithLifecycle()
    val content by vm.content.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val poemOfTheDay by vm.poemOfTheDay.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.updateDay()
        onPauseOrDispose { }
    }
    LibraryScreen(
        query = query,
        content = content,
        favorites = favorites,
        poemOfTheDay = poemOfTheDay,
        onQuery = vm::onQuery,
        onRetry = vm::retry,
        onAuthor = { nav.open(Author(it)) },
        onPoem = { nav.open(LibraryPoem(it)) },
        onAddOwn = { nav.open(Edit()) },
        onHome = { nav.openTab(Home) },
    )
}

@Composable
private fun CollectionRoute(container: AppContainer, nav: NavController, id: Long) {
    val vm = viewModel { CollectionsViewModel(container.collections, id) }
    val collections by vm.collections.collectAsStateWithLifecycle()
    val poems by vm.poems.collectAsStateWithLifecycle()
    val deleted = collections?.none { it.id == id } == true
    LaunchedEffect(deleted) { if (deleted) nav.popBackStack() }
    CollectionScreen(
        id,
        collections,
        poems,
        onPoem = { poem -> nav.open(poem.libraryId?.let(::LibraryPoem) ?: MyPoem(poem.poemId!!)) },
        onRename = vm::rename,
        onDelete = vm::delete,
        onBack = nav::back,
    )
}

@Composable
private fun ReadingRoute(container: AppContainer, nav: NavController, libraryId: String?, myId: Long?) {
    val vm = viewModel { ReadingViewModel(container.poems, container.collections, container.library, libraryId, myId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val collections by vm.allCollections.collectAsStateWithLifecycle()
    val chosen by vm.chosenCollections.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state != null) shown = true
        else if (shown) nav.popBackStack()
    }
    ReadingScreen(
        state = state,
        collections = collections,
        chosen = chosen,
        onLearn = vm::learn,
        onWrite = { nav.open(Writing(it)) },
        onEdit = { nav.open(Edit(it)) },
        onDelete = vm::delete,
        onCollect = vm::collect,
        onCollectInNew = vm::collectInNew,
        onBack = nav::back,
    )
}

@Composable
private fun WritingRoute(container: AppContainer, nav: NavController, id: Long) {
    val vm = viewModel { WritingViewModel(container.poems, id, createSavedStateHandle()) }
    val state by vm.state.collectAsStateWithLifecycle()
    val input by vm.input.collectAsStateWithLifecycle()
    val title by vm.title.collectAsStateWithLifecycle()
    WritingScreen(title, state, input, actions = vm, onBack = nav::back)
}

@Composable
private fun EditRoute(container: AppContainer, nav: NavController, id: Long?) {
    val vm = viewModel { EditViewModel(container.poems, id, createSavedStateHandle()) }
    val state by vm.state.collectAsStateWithLifecycle()
    val savedId by vm.savedId.collectAsStateWithLifecycle()
    LaunchedEffect(savedId) {
        val new = savedId ?: return@LaunchedEffect
        nav.popBackStack()
        if (id == null) nav.navigate(MyPoem(new))
    }
    EditScreen(state, vm::onTitle, vm::onAuthor, vm::onText, vm::save, onLeave = nav::back)
}
