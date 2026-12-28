package app.naizust.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.naizust.R

/** A question about losing something with everything centered: AlertDialog itself puts the buttons at the right edge. */
@Composable
fun Question(title: Int, text: Int, confirm: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        text = { Text(stringResource(text), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        confirmButton = {
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                SecondaryButton(R.string.cancel, onDismiss)
                SecondaryButton(confirm, onConfirm, color = MaterialTheme.colorScheme.error)
            }
        },
    )
}
