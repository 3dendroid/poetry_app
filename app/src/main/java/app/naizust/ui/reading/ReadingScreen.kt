package app.naizust.ui.reading

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.ui.PoemText
import app.naizust.ui.TopBar

@Composable
fun ReadingScreen(
    state: ReadingState?,
    onLearn: () -> Unit,
    onWrite: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopBar("", onBack) {
                val id = state?.myId ?: return@TopBar
                if (state.own) TextButton(onClick = { onEdit(id) }) { Text(stringResource(R.string.edit)) }
                TextButton(onClick = { asking = true }) { Text(stringResource(R.string.delete)) }
            }
        },
        bottomBar = { if (state != null) MainButton(state, onLearn, onWrite) },
    ) { padding ->
        if (state != null) PoemPage(state, Modifier.padding(padding))
    }
    if (asking) {
        DeleteDialog(onConfirm = { asking = false; onDelete() }, onDismiss = { asking = false })
    }
}

@Composable
private fun PoemPage(state: ReadingState, modifier: Modifier) {
    SelectionContainer(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text(state.title, style = MaterialTheme.typography.headlineSmall)
            val signature = listOfNotNull(state.author.ifEmpty { null }, state.year).joinToString(", ")
            if (signature.isNotEmpty()) {
                Text(
                    signature,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(state.text, style = PoemText, modifier = Modifier.padding(vertical = 24.dp))
        }
    }
}

@Composable
private fun MainButton(state: ReadingState, onLearn: () -> Unit, onWrite: (Long) -> Unit) {
    Surface(tonalElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)) {
            val id = state.myId
            Button(onClick = { if (id == null) onLearn() else onWrite(id) }, Modifier.fillMaxWidth()) {
                Text(stringResource(if (id == null) R.string.learn else R.string.write))
            }
        }
    }
}

@Composable
private fun DeleteDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.delete_question)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
