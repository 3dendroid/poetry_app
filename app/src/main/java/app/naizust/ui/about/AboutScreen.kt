package app.naizust.ui.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.ui.TopBar

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val assets = LocalContext.current.assets
    val texts = remember {
        listOf("portraits/credits.txt", "corpus-LICENSE.txt", "literata-OFL.txt").map { file ->
            assets.open(file).use { it.reader().readText() }
        }
    }
    Scaffold(topBar = { TopBar(stringResource(R.string.about_title), onBack) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(stringResource(R.string.about_text))
            texts.forEach { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 24.dp)) }
        }
    }
}
