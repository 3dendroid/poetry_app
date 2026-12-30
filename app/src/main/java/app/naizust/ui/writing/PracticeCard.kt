package app.naizust.ui.writing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.core.Practice
import app.naizust.ui.SecondaryButton
import java.time.LocalDate
import java.time.format.TextStyle

/** Missed days are only left empty: nobody is blamed for them. */
@Composable
fun PracticeCard(practice: Practice, onAgain: () -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(24.dp)) {
            // On a small screen the text is scrolled, but the buttons are always visible
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.practice_title), style = MaterialTheme.typography.titleLarge)
                val streak = practice.streak
                if (streak > 1 || practice.today in practice.days) {
                    Text(
                        if (streak > 1) pluralStringResource(R.plurals.practice_streak, streak, streak)
                        else stringResource(R.string.practice_today),
                        Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Week(practice, Modifier.padding(vertical = 20.dp))
            }
            Button(onAgain, Modifier.fillMaxWidth()) { Text(stringResource(R.string.writing_again)) }
            SecondaryButton(R.string.writing_done, onDone, Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@Composable
private fun Week(practice: Practice, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    fun name(day: LocalDate, style: TextStyle) = day.dayOfWeek.getDisplayName(style, locale)
    val spoken = stringResource(
        R.string.practice_week,
        practice.week.filter { it in practice.days }.joinToString { name(it, TextStyle.FULL) },
    )
    Row(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
        for (day in practice.week) Day(name(day, TextStyle.SHORT), day in practice.days, Modifier.weight(1f))
    }
}

@Composable
private fun Day(name: String, practised: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Box(
            Modifier.size(32.dp).then(
                if (practised) Modifier.background(colors.primary, CircleShape) else Modifier.border(1.dp, colors.outline, CircleShape),
            ),
            contentAlignment = Alignment.Center,
        ) {
            // The circle does not grow with the font of the phone, neither does the tick
            val size = with(LocalDensity.current) { 16.dp.toSp() }
            if (practised) Text("✓", color = colors.onPrimary, fontSize = size, lineHeight = size)
        }
        Text(name, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1)
    }
}
