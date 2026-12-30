package app.naizust.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.library.LibraryAuthor
import app.naizust.ui.Portrait
import app.naizust.ui.TopBar

/** The place of the search field in the list, after the header. */
private const val SEARCH = 1

/** The poems must stay in sight, the rest of the biography is opened with a button. */
private const val BIOGRAPHY_LINES = 3

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthorScreen(
    name: String,
    author: LibraryAuthor?,
    query: String,
    poems: AuthorPoems?,
    favorite: Boolean,
    onFavorite: (Boolean) -> Unit,
    onQuery: (String) -> Unit,
    onKnown: (Boolean) -> Unit,
    onDecade: (Int?) -> Unit,
    onReset: () -> Unit,
    onPoem: (String) -> Unit,
    onBack: () -> Unit,
) {
    val list = rememberLazyListState()
    // Not by how much is found: the search field must not move while typing
    val searching = query.isNotEmpty() || WindowInsets.isImeVisible
    // New results are shown from the beginning
    val toStart = { if (list.firstVisibleItemIndex > 0) list.requestScrollToItem(SEARCH) }
    Scaffold(topBar = { TopBar("", onBack) { Heart(favorite, onFavorite) } }) { padding ->
        LazyColumn(
            Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize().imePadding(),
            list,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
        ) {
            item {
                // An item without height is skipped by the list, and the header would come back out of sight
                Box(Modifier.heightIn(min = 1.dp)) {
                    AnimatedVisibility(!searching) {
                        Column {
                            AuthorHeader(name, author)
                            if (author != null) Biography(if (booleanResource(R.bool.english)) author.bioEn else author.bio)
                        }
                    }
                }
            }
            stickyHeader {
                Surface(Modifier.fillMaxWidth()) {
                    Column {
                        SearchField(query, { list.requestScrollToItem(0); onQuery(it) }, R.string.author_search)
                        if (poems != null) Filters(poems, { toStart(); onKnown(it) }, { toStart(); onDecade(it) })
                    }
                }
            }
            if (poems != null && poems.items.isEmpty()) {
                item { Message(stringResource(R.string.author_nothing), stringResource(R.string.filter_reset), onReset) }
            }
            items(poems?.items.orEmpty()) { PoemRow(it, it.year, onPoem) }
        }
    }
}

@Composable
private fun Filters(poems: AuthorPoems, onKnown: (Boolean) -> Unit, onDecade: (Int?) -> Unit) {
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (poems.hasKnown) {
            FilterChip(poems.known, { onKnown(!poems.known) }, { Text(stringResource(R.string.filter_known)) })
        }
        if (poems.decades.size > 1) Decades(poems, onDecade)
    }
}

@Composable
private fun Decades(poems: AuthorPoems, onDecade: (Int?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = poems.decade != null,
            onClick = { open = true },
            label = { Text(poems.decade?.let { decadeName(it) } ?: stringResource(R.string.filter_years)) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_expand), contentDescription = null) },
        )
        DropdownMenu(open, onDismissRequest = { open = false }) {
            for (decade in listOf(null) + poems.decades) {
                DropdownMenuItem(
                    text = { Text(decade?.let { decadeName(it) } ?: stringResource(R.string.filter_any_year)) },
                    onClick = { open = false; onDecade(decade) },
                )
            }
        }
    }
}

@Composable
private fun decadeName(decade: Int) =
    if (decade == NO_DATE) stringResource(R.string.filter_no_date) else stringResource(R.string.filter_decade, decade)

@Composable
private fun Heart(favorite: Boolean, onFavorite: (Boolean) -> Unit) {
    IconButton(onClick = { onFavorite(!favorite) }) {
        Icon(
            painterResource(if (favorite) R.drawable.ic_favorite_on else R.drawable.ic_favorite_off),
            stringResource(if (favorite) R.string.favorite_remove else R.string.favorite_add),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun Biography(text: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    Text(
        text,
        maxLines = if (open) Int.MAX_VALUE else BIOGRAPHY_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    TextButton(onClick = { open = !open }, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(stringResource(if (open) R.string.author_bio_less else R.string.author_bio_more))
    }
}

@Composable
private fun AuthorHeader(name: String, author: LibraryAuthor?) {
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Portrait(name, Modifier.width(112.dp).aspectRatio(PORTRAIT_RATIO), MaterialTheme.shapes.medium)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            if (author != null) {
                val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                Text(author.years, color = quiet)
                Text(stringResource(R.string.author_poems, author.count), color = quiet)
            }
        }
    }
}
