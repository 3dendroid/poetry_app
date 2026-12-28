package app.naizust.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.naizust.R

/** A question with everything centered: AlertDialog itself puts the buttons at the right edge. */
@Composable
fun Question(title: Int, text: Int, confirm: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        text = { Text(stringResource(text), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        confirmButton = {
            Row(Modifier.fillMaxWidth(), Arrangement.Center) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                TextButton(onClick = onConfirm) { Text(stringResource(confirm)) }
            }
        },
    )
}
