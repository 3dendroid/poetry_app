package app.naizust.ui.collections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.poems.PoemCollection
import app.naizust.ui.SecondaryButton

@Composable
fun NameDialog(title: Int, taken: List<String>, onConfirm: (String) -> Unit, onDismiss: () -> Unit, initial: String = "") {
    var name by rememberSaveable { mutableStateOf(initial) }
    val repeated = taken.any { it.equals(name.trim(), ignoreCase = true) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.edit_name)) },
                singleLine = true,
                isError = repeated,
                supportingText = if (repeated) ({ Text(stringResource(R.string.collection_taken)) }) else null,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        dismissButton = { SecondaryButton(R.string.cancel, onDismiss) },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, enabled = name.isNotBlank() && !repeated) { Text(stringResource(R.string.save)) }
        },
    )
}

/** Every tap is saved at once. Without any collections yet, asks for the name of the first one. */
@Composable
fun CollectionPicker(
    collections: List<PoemCollection>,
    chosen: Set<Long>,
    onChoose: (Long, Boolean) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(collections.isEmpty()) }
    if (naming) {
        NameDialog(
            R.string.collection_new,
            taken = collections.map { it.name },
            onConfirm = { naming = false; onCreate(it) },
            onDismiss = { naming = false; if (collections.isEmpty()) onDismiss() },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.to_collection)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                collections.forEach { collection ->
                    val checked = collection.id in chosen
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(checked, role = Role.Checkbox) { onChoose(collection.id, it) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked, onCheckedChange = null)
                        Text(collection.name, Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        dismissButton = { SecondaryButton(R.string.collection_new, { naming = true }) },
        confirmButton = { Button(onClick = onDismiss) { Text(stringResource(R.string.writing_done)) } },
    )
}
