package app.naizust.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.naizust.R

/** The bar of the three main screens; the tab without an action is the current one. */
@Composable
fun Tabs(onHome: (() -> Unit)?, onCollections: (() -> Unit)?, onLibrary: (() -> Unit)?) {
    NavigationBar {
        Tab(R.string.home_title, R.drawable.ic_bookmark, onHome)
        Tab(R.string.collections_title, R.drawable.ic_collections, onCollections)
        Tab(R.string.library_title, R.drawable.ic_book, onLibrary)
    }
}

@Composable
private fun RowScope.Tab(@StringRes title: Int, @DrawableRes icon: Int, onClick: (() -> Unit)?) {
    NavigationBarItem(
        selected = onClick == null,
        onClick = { onClick?.invoke() },
        icon = { Icon(painterResource(icon), contentDescription = null) },
        label = { Text(stringResource(title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
    )
}
