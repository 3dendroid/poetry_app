package app.naizust.ui.collections

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
import app.naizust.poems.PoemRef
import app.naizust.ui.MoreMenu
import app.naizust.ui.Portrait
import app.naizust.ui.Question
import app.naizust.ui.TopBar
import app.naizust.ui.poemCount

/** Two cards and an edge of the third one fit a usual screen, so the row is seen to scroll. */
private val CardWidth = 156.dp

/** The collections in a row that scrolls sideways, and a button to create one. */
@Composable
fun Collections(collections: List<PoemCollection>, onOpen: (Long) -> Unit, onCreate: (String) -> Unit) {
    var naming by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.collections_title),
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = { naming = true }) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
                Text(stringResource(R.string.collection_create), Modifier.padding(start = 8.dp))
            }
        }
        if (collections.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (collection in collections) CollectionCard(collection, onOpen)
            }
        }
    }
    if (naming) {
        NameDialog(
            R.string.collection_new,
            taken = collections.map { it.name },
            onConfirm = { naming = false; onCreate(it) },
            onDismiss = { naming = false },
        )
    }
}

@Composable
private fun CollectionCard(collection: PoemCollection, onOpen: (Long) -> Unit) {
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    Card(
        onClick = { onOpen(collection.id) },
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.width(CardWidth * scale).fillMaxHeight(),
    ) {
        Column(Modifier.fillMaxHeight().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Covers(collection.covers)
            Text(
                collection.name,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Learned(collection)
        }
    }
}

/** Up to three portraits, each partly under the previous one; a folder if there are no poems. */
@Composable
private fun Covers(covers: List<String>) {
    Box(Modifier.height(58.dp), contentAlignment = Alignment.CenterStart) {
        if (covers.isEmpty()) {
            Icon(painterResource(R.drawable.ic_collections), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        covers.take(3).withIndex().reversed().forEach { (i, cover) ->
            val shape = RoundedCornerShape(10.dp)
            Portrait(
                cover,
                Modifier.padding(start = 28.dp * i).size(48.dp, 58.dp)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLow, shape),
                shape,
            )
        }
    }
}

@Composable
private fun Learned(collection: PoemCollection) {
    val text =
        if (collection.count == 0) poemCount(0)
        else stringResource(R.string.collection_learned, poemCount(collection.count), collection.learned)
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (collection.count > 0) {
        LinearProgressIndicator(
            progress = { collection.learned.toFloat() / collection.count },
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        )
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
private fun Hint(text: Int, modifier: Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(text), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}
