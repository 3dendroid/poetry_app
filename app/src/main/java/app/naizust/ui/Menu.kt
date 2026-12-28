package app.naizust.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.naizust.R

@Composable
fun Menu(button: @Composable (open: () -> Unit) -> Unit, vararg items: Pair<Int, () -> Unit>) {
    var open by remember { mutableStateOf(false) }
    Box {
        button { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { (title, action) ->
                DropdownMenuItem(text = { Text(stringResource(title)) }, onClick = { open = false; action() })
            }
        }
    }
}

/** The three dots of the top bar. */
@Composable
fun MoreMenu(vararg items: Pair<Int, () -> Unit>) = Menu(
    button = { open ->
        IconButton(onClick = open) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.menu)) }
    },
    *items,
)
