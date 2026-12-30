package app.naizust.ui.collections

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.poems.PoemCollection
import app.naizust.poems.PoemRef
import app.naizust.ui.MoreMenu
import app.naizust.ui.Portrait
import app.naizust.ui.Question
import app.naizust.ui.Tabs
import app.naizust.ui.TopBar
import app.naizust.ui.poemCount

/** Lets the last row be scrolled out from under the button. */
private val ButtonSpace = 88.dp

@Composable
fun CollectionsScreen(
    collections: List<PoemCollection>?,
    onOpen: (Long) -> Unit,
    onCreate: (String) -> Unit,
    onHome: () -> Unit,
    onLibrary: () -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = { TopBar(stringResource(R.string.collections_title)) },
        floatingActionButton = { if (!collections.isNullOrEmpty()) CreateButton { naming = true } },
        bottomBar = { Tabs(onHome = onHome, onCollections = null, onLibrary = onLibrary) },
    ) { padding ->
        when {
            collections == null -> Unit
            collections.isEmpty() -> Hint(R.string.collections_empty, Modifier.padding(padding)) {
                Button(onClick = { naming = true }) { Text(stringResource(R.string.collection_create)) }
            }
            else -> LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = ButtonSpace)) {
                items(collections, key = { it.id }) { collection ->
                    ListItem(
                        leadingContent = { Covers(collection.covers) },
                        supportingContent = { if (collection.count == 0) Text(poemCount(0)) else Learned(collection) },
                        modifier = Modifier.clickable { onOpen(collection.id) },
                    ) { Text(collection.name) }
                    HorizontalDivider()
                }
            }
        }
    }
    if (naming) {
        NameDialog(
            R.string.collection_new,
            taken = collections.orEmpty().map { it.name },
            onConfirm = { naming = false; onCreate(it) },
            onDismiss = { naming = false },
        )
    }
}

/** Up to three portraits, each partly under the previous one. The width is the same, for the names to be in line. */
@Composable
private fun Covers(covers: List<String>) {
    Box(Modifier.width(104.dp).height(58.dp)) {
        covers.take(3).withIndex().reversed().forEach { (i, cover) ->
            val shape = RoundedCornerShape(10.dp)
            Portrait(
                cover,
                Modifier.padding(start = 28.dp * i).size(48.dp, 58.dp).border(2.dp, MaterialTheme.colorScheme.surface, shape),
                shape,
            )
        }
    }
}

@Composable
private fun Learned(collection: PoemCollection) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.collection_learned, poemCount(collection.count), collection.learned))
        LinearProgressIndicator(
            progress = { collection.learned.toFloat() / collection.count },
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        )
    }
}

@Composable
private fun CreateButton(onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
        Text(stringResource(R.string.collection_create), Modifier.padding(start = 12.dp))
    }
}

@Composable
fun CollectionScreen(
    id: Long,
    collections: List<PoemCollection>?,
    poems: List<PoemRef>?,
    onPoem: (PoemRef) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val name = collections?.find { it.id == id }?.name.orEmpty()
    Scaffold(
        topBar = {
            TopBar(name, onBack) {
                MoreMenu(R.string.collection_rename to { naming = true }, R.string.collection_delete to { deleting = true })
            }
        },
    ) { padding ->
        when {
            poems == null -> Unit
            poems.isEmpty() -> Hint(R.string.collection_empty, Modifier.padding(padding))
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                items(poems) { poem ->
                    ListItem(
                        leadingContent = { Portrait(poem.author.ifEmpty { poem.title }, Modifier.size(48.dp), CircleShape) },
                        supportingContent = if (poem.author.isEmpty()) null else ({ Text(poem.author) }),
                        modifier = Modifier.clickable { onPoem(poem) },
                    ) { Text(poem.title) }
                    HorizontalDivider()
                }
            }
        }
    }
    if (naming) {
        NameDialog(
            R.string.collection_rename,
            initial = name,
            taken = collections.orEmpty().filter { it.id != id }.map { it.name },
            onConfirm = { naming = false; onRename(it) },
            onDismiss = { naming = false },
        )
    }
    if (deleting) {
        Question(
            R.string.collection_delete_question,
            R.string.collection_delete_explanation,
            R.string.delete_confirm,
            onConfirm = { deleting = false; onDelete() },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun Hint(text: Int, modifier: Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(text), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        action()
    }
}
