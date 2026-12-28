package app.naizust.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.library.LibraryAuthor
import app.naizust.library.LibraryItem
import app.naizust.library.SEARCH_LIMIT
import app.naizust.ui.Portrait
import app.naizust.ui.Tabs
import app.naizust.ui.TopBar

private const val PORTRAIT_RATIO = 3f / 4

@Composable
fun LibraryScreen(
    query: String,
    content: LibraryContent,
    favorites: Set<String>,
    onQuery: (String) -> Unit,
    onRetry: () -> Unit,
    onAuthor: (String) -> Unit,
    onPoem: (String) -> Unit,
    onAddOwn: () -> Unit,
    onHome: () -> Unit,
    onCollections: () -> Unit,
) {
    Scaffold(
        topBar = { TopBar(stringResource(R.string.library_title)) },
        bottomBar = { Tabs(onHome = onHome, onCollections = onCollections, onLibrary = null) },
    ) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()) {
            SearchField(query, onQuery)
            when (content) {
                LibraryContent.Loading -> Unit
                LibraryContent.Failed ->
                    Message(stringResource(R.string.library_failed), stringResource(R.string.retry), onRetry)
                is LibraryContent.Authors -> AuthorTiles(content.authors, favorites, onAuthor)
                is LibraryContent.Found ->
                    if (content.authors.isEmpty() && content.items.isEmpty()) {
                        Message(stringResource(R.string.library_nothing), stringResource(R.string.add_own), onAddOwn)
                    } else {
                        Found(content, onAuthor, onPoem)
                    }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(stringResource(R.string.library_search)) },
        singleLine = true,
        shape = CircleShape,
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) {
                    Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.library_clear))
                }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun AuthorTiles(authors: List<LibraryAuthor>, favorites: Set<String>, onAuthor: (String) -> Unit) {
    LazyVerticalGrid(
        GridCells.Adaptive(104.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val chosen = authors.filter { it.name in favorites }
        if (chosen.isNotEmpty()) {
            header(R.string.authors_favorite)
            items(chosen) { AuthorTile(it, onAuthor) }
            header(R.string.authors_all)
        }
        items(authors) { AuthorTile(it, onAuthor) }
    }
}

private fun LazyGridScope.header(title: Int) = item(span = { GridItemSpan(maxLineSpan) }) {
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun AuthorTile(author: LibraryAuthor, onAuthor: (String) -> Unit) {
    Column(
        Modifier.clip(MaterialTheme.shapes.medium).clickable { onAuthor(author.name) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Portrait(author.name, Modifier.fillMaxWidth().aspectRatio(PORTRAIT_RATIO), MaterialTheme.shapes.medium)
        Text(
            author.name,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            author.years,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }
}

@Composable
private fun Found(content: LibraryContent.Found, onAuthor: (String) -> Unit, onPoem: (String) -> Unit) {
    LazyColumn {
        items(content.authors) { AuthorRow(it, onAuthor) }
        items(content.items) { PoemRow(it, showAuthor = true, onPoem) }
        if (content.items.size == SEARCH_LIMIT) {
            item { Text(stringResource(R.string.library_limited, SEARCH_LIMIT), Modifier.padding(16.dp)) }
        }
    }
}

@Composable
private fun AuthorRow(author: LibraryAuthor, onAuthor: (String) -> Unit) {
    val count = stringResource(R.string.author_poems, author.count)
    ListItem(
        leadingContent = { Portrait(author.name, Modifier.size(48.dp), CircleShape) },
        supportingContent = { Text(author.years) },
        trailingContent = { Text(author.count.toString(), Modifier.semantics { contentDescription = count }) },
        modifier = Modifier.clickable { onAuthor(author.name) },
    ) { Text(author.name) }
    HorizontalDivider()
}

@Composable
private fun PoemRow(poem: LibraryItem, showAuthor: Boolean, onPoem: (String) -> Unit) {
    ListItem(
        supportingContent = if (showAuthor) ({ Text(poem.author) }) else null,
        modifier = Modifier.clickable { onPoem(poem.id) },
    ) { Text(poem.title) }
    HorizontalDivider()
}

@Composable
private fun Message(text: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center)
        Button(onClick = onAction) { Text(action) }
    }
}

@Composable
fun AuthorScreen(
    name: String,
    author: LibraryAuthor?,
    poems: List<LibraryItem>,
    favorite: Boolean,
    onFavorite: (Boolean) -> Unit,
    onPoem: (String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(topBar = { TopBar("", onBack) { Heart(favorite, onFavorite) } }) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { AuthorHeader(name, author) }
            items(poems) { PoemRow(it, showAuthor = false, onPoem) }
        }
    }
}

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
