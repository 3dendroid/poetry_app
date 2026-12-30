package app.naizust.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.poems.PoemCollection
import app.naizust.poems.PoemSummary
import app.naizust.ui.Menu
import app.naizust.ui.MoreMenu
import app.naizust.ui.Portrait
import app.naizust.ui.SecondaryButton
import app.naizust.ui.Tabs
import app.naizust.ui.TopBar
import app.naizust.ui.ago
import app.naizust.ui.collections.Collections
import app.naizust.ui.linesOf
import java.time.Instant
import java.time.ZoneId

@Composable
fun HomeScreen(
    poems: List<PoemSummary>?,
    collections: List<PoemCollection>?,
    now: Instant,
    zone: ZoneId,
    onOpen: (Long) -> Unit,
    onAddFromLibrary: () -> Unit,
    onAddOwn: () -> Unit,
    onCollection: (Long) -> Unit,
    onCreateCollection: (String) -> Unit,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    message: HomeMessage?,
    onMessageShown: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val text = message?.text()
    LaunchedEffect(message) {
        if (text != null) {
            snackbar.showSnackbar(text)
            onMessageShown()
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopBar(stringResource(R.string.home_title)) {
                MoreMenu(
                    R.string.backup_save to onSave,
                    R.string.backup_load to onLoad,
                    R.string.settings_title to onSettings,
                    R.string.about_title to onAbout,
                )
            }
        },
        floatingActionButton = { if (!poems.isNullOrEmpty()) AddMenu(onAddFromLibrary, onAddOwn) },
        bottomBar = { Tabs(onLibrary = onAddFromLibrary, onHome = null) },
    ) { padding ->
        if (poems != null && collections != null) {
            LazyColumn(
                Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(bottom = ButtonSpace),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Collections(collections, onCollection, onCreateCollection) }
                if (poems.isEmpty()) {
                    item { Empty(onAddFromLibrary, onAddOwn) }
                } else {
                    val today = now.atZone(zone).toLocalDate()
                    val (due, rest) = poems.partition { it.isDue(today) }
                    section(R.string.home_due, due) { PoemCard(it, status(it, now, zone), onOpen) }
                    section(R.string.home_learning, rest) { PoemCard(it, status(it, now, zone), onOpen) }
                }
            }
        }
    }
}

private fun LazyListScope.section(title: Int, poems: List<PoemSummary>, card: @Composable (PoemSummary) -> Unit) {
    if (poems.isEmpty()) return
    item {
        Text(
            stringResource(title),
            Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
    }
    items(poems, key = { it.id }) { card(it) }
}

/** Lets the last card be scrolled out from under the add button. */
private val ButtonSpace = 88.dp

@Composable
private fun PoemCard(poem: PoemSummary, status: String, onOpen: (Long) -> Unit) {
    Card(
        onClick = { onOpen(poem.id) },
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Portrait(poem.author.ifEmpty { poem.title }, Modifier.size(60.dp, 80.dp), MaterialTheme.shapes.small)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(poem.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                if (poem.author.isNotEmpty()) Text(poem.author, style = MaterialTheme.typography.bodyMedium, color = quiet)
                LinearProgressIndicator(
                    progress = { poem.clean.toFloat() / poem.total },
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).clearAndSetSemantics { },
                )
                Text(status, style = MaterialTheme.typography.bodySmall, color = quiet)
            }
        }
    }
}

@Composable
private fun status(poem: PoemSummary, now: Instant, zone: ZoneId): String {
    val progress =
        if (poem.learned) stringResource(R.string.learned)
        else stringResource(R.string.learning, linesOf(poem.clean, poem.total))
    return listOfNotNull(progress, poem.lastAcceptedAt?.let { ago(it, now, zone) }).joinToString(" · ")
}

@Composable
private fun HomeMessage.text(): String = when (this) {
    HomeMessage.Saved -> stringResource(R.string.backup_saved)
    HomeMessage.SaveFailed -> stringResource(R.string.backup_save_failed)
    HomeMessage.BadFile -> stringResource(R.string.backup_bad)
    is HomeMessage.Loaded -> stringResource(R.string.backup_loaded, count)
}

@Composable
private fun AddMenu(onAddFromLibrary: () -> Unit, onAddOwn: () -> Unit) {
    Menu(
        button = { open ->
            ExtendedFloatingActionButton(
                onClick = open,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                Text(stringResource(R.string.add), Modifier.padding(start = 12.dp))
            }
        },
        R.string.add_from_library to onAddFromLibrary,
        R.string.add_own to onAddOwn,
    )
}

@Composable
private fun Empty(onAddFromLibrary: () -> Unit, onAddOwn: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 72.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.home_empty),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Button(onClick = onAddFromLibrary) { Text(stringResource(R.string.add_from_library)) }
        SecondaryButton(R.string.add_own, onAddOwn)
    }
}
