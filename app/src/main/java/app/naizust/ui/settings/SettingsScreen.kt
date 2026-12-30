package app.naizust.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.naizust.Language
import app.naizust.R
import app.naizust.TextSize
import app.naizust.Theme
import app.naizust.ui.TopBar

@Composable
fun SettingsScreen(
    theme: Theme,
    language: Language,
    textSize: TextSize,
    reminder: Boolean,
    reminderRefused: Boolean,
    onTheme: (Theme) -> Unit,
    onLanguage: (Language) -> Unit,
    onTextSize: (TextSize) -> Unit,
    onReminder: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(topBar = { TopBar(stringResource(R.string.settings_title), onBack) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Choice(R.string.settings_theme, Theme.entries, theme, onTheme) {
                when (it) {
                    Theme.System -> R.string.theme_system
                    Theme.Light -> R.string.theme_light
                    Theme.Dark -> R.string.theme_dark
                }
            }
            Choice(R.string.settings_language, Language.entries, language, onLanguage) {
                when (it) {
                    Language.Russian -> R.string.language_russian
                    Language.English -> R.string.language_english
                }
            }
            Choice(R.string.settings_text_size, TextSize.entries, textSize, onTextSize) {
                when (it) {
                    TextSize.Small -> R.string.text_small
                    TextSize.Normal -> R.string.text_normal
                    TextSize.Large -> R.string.text_large
                    TextSize.Huge -> R.string.text_huge
                }
            }
            Reminder(reminder, reminderRefused, onReminder)
        }
    }
}

@Composable
private fun Reminder(on: Boolean, refused: Boolean, onChange: (Boolean) -> Unit) {
    Title(R.string.settings_reminder)
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.reminder_text))
            if (refused) {
                Text(
                    stringResource(R.string.reminder_refused),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Switch(on, onCheckedChange = null)
    }
}

@Composable
private fun Title(title: Int) = Text(
    stringResource(title),
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
)

@Composable
private fun <T> Choice(title: Int, options: List<T>, current: T, onChoose: (T) -> Unit, name: (T) -> Int) {
    Title(title)
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            Row(
                Modifier.fillMaxWidth()
                    .selectable(option == current, role = Role.RadioButton) { if (option != current) onChoose(option) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(option == current, onClick = null)
                Text(stringResource(name(option)))
            }
        }
    }
}
