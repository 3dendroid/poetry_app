package app.naizust.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.core.ago
import app.naizust.core.linesOf
import app.naizust.poems.PoemSummary
import app.naizust.ui.TopBar
import java.time.Instant
import java.time.ZoneId

@Composable
fun HomeScreen(
    poems: List<PoemSummary>?,
    now: Instant,
    zone: ZoneId,
    onOpen: (Long) -> Unit,
    onAddFromLibrary: () -> Unit,
    onAddOwn: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopBar(stringResource(R.string.home_title)) {
                if (!poems.isNullOrEmpty()) AddMenu(onAddFromLibrary, onAddOwn)
            }
        },
    ) { padding ->
        when {
            poems == null -> Unit
            poems.isEmpty() -> Empty(Modifier.padding(padding), onAddFromLibrary, onAddOwn)
            else -> PoemList(poems, now, zone, onOpen, padding)
        }
    }
}

@Composable
private fun PoemList(poems: List<PoemSummary>, now: Instant, zone: ZoneId, onOpen: (Long) -> Unit, padding: PaddingValues) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        items(poems, key = { it.id }) { poem ->
            ListItem(
                overlineContent = poem.author.takeIf { it.isNotEmpty() }?.let { { Text(it) } },
                supportingContent = { Text(status(poem, now, zone)) },
                modifier = Modifier.clickable { onOpen(poem.id) },
            ) { Text(poem.title) }
            HorizontalDivider()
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
private fun AddMenu(onAddFromLibrary: () -> Unit, onAddOwn: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) { Text(stringResource(R.string.add)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_from_library)) },
                onClick = { open = false; onAddFromLibrary() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_own)) },
                onClick = { open = false; onAddOwn() },
            )
        }
    }
}

@Composable
private fun Empty(modifier: Modifier, onAddFromLibrary: () -> Unit, onAddOwn: () -> Unit) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.home_empty),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Button(onClick = onAddFromLibrary) { Text(stringResource(R.string.add_from_library)) }
        OutlinedButton(onClick = onAddOwn) { Text(stringResource(R.string.add_own)) }
    }
}
