package app.naizust.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.ui.PoemText
import app.naizust.ui.TopBar

@Composable
fun EditScreen(
    state: EditState?,
    onTitle: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onText: (String) -> Unit,
    onSave: () -> Unit,
    onLeave: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state?.changed == true) asking = true else onLeave() }
    BackHandler(enabled = state?.changed == true) { asking = true }
    Scaffold(
        topBar = {
            TopBar(stringResource(R.string.edit_title), leave) {
                TextButton(onClick = onSave, enabled = state?.canSave == true) { Text(stringResource(R.string.save)) }
            }
        },
    ) { padding ->
        if (state != null) {
            Column(
                Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Field(state.title, onTitle, R.string.edit_name)
                Field(state.author, onAuthor, R.string.edit_author)
                OutlinedTextField(
                    value = state.text,
                    onValueChange = onText,
                    label = { Text(stringResource(R.string.edit_text)) },
                    textStyle = PoemText,
                    minLines = 8,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            text = { Text(stringResource(R.string.edit_leave_question)) },
            confirmButton = {
                TextButton(onClick = { asking = false; onLeave() }) { Text(stringResource(R.string.edit_leave)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Field(value: String, onValue: (String) -> Unit, label: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}
