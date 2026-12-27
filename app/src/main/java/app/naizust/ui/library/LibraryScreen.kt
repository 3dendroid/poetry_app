package app.naizust.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.library.LibraryAuthor
import app.naizust.library.LibraryItem
import app.naizust.library.SEARCH_LIMIT
import app.naizust.ui.TopBar

@Composable
fun LibraryScreen(
    query: String,
    content: LibraryContent,
    onQuery: (String) -> Unit,
    onRetry: () -> Unit,
    onAuthor: (String) -> Unit,
    onPoem: (String) -> Unit,
    onAddOwn: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(topBar = { TopBar(stringResource(R.string.library_title), onBack) }) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()) {
            SearchField(query, onQuery)
            when (content) {
                LibraryContent.Loading -> Unit
                LibraryContent.Failed ->
                    Message(stringResource(R.string.library_failed), stringResource(R.string.retry), onRetry)
                is LibraryContent.Authors -> LazyColumn {
                    items(content.authors) { AuthorRow(it, onAuthor) }
                }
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
    ListItem(
        trailingContent = { Text(author.count.toString()) },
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
fun AuthorScreen(author: String, poems: List<LibraryItem>, onPoem: (String) -> Unit, onBack: () -> Unit) {
    Scaffold(topBar = { TopBar(author, onBack) }) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            items(poems) { PoemRow(it, showAuthor = false, onPoem) }
        }
    }
}
