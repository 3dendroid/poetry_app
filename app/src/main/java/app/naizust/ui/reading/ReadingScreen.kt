package app.naizust.ui.reading

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.core.Step
import app.naizust.core.hideWords
import app.naizust.poems.PoemCollection
import app.naizust.ui.PoemText
import app.naizust.ui.Question
import app.naizust.ui.SecondaryButton
import app.naizust.ui.TopBar
import app.naizust.ui.collections.CollectionPicker

@Composable
fun ReadingScreen(
    state: ReadingState?,
    collections: List<PoemCollection>?,
    chosen: Set<Long>,
    onLearn: () -> Unit,
    onWrite: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: () -> Unit,
    onCollect: (Long, Boolean) -> Unit,
    onCollectInNew: (String) -> Unit,
    onBack: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopBar("", onBack) {
                val id = state?.myId ?: return@TopBar
                if (state.own) SecondaryButton(R.string.edit, { onEdit(id) }, Modifier.padding(end = 8.dp))
                SecondaryButton(R.string.delete, { asking = true }, Modifier.padding(end = 8.dp), MaterialTheme.colorScheme.error)
            }
        },
        bottomBar = { if (state != null) MainButton(state, onLearn, onWrite) },
    ) { padding ->
        if (state != null) PoemPage(state, onPick = { picking = true }, Modifier.padding(padding))
    }
    if (picking && collections != null) {
        CollectionPicker(collections, chosen, onCollect, onCollectInNew, onDismiss = { picking = false })
    }
    if (asking) {
        Question(
            R.string.delete_question,
            R.string.delete_explanation,
            R.string.delete_confirm,
            onConfirm = { asking = false; onDelete() },
            onDismiss = { asking = false },
        )
    }
}

@Composable
private fun PoemPage(state: ReadingState, onPick: () -> Unit, modifier: Modifier) {
    var step by rememberSaveable { mutableStateOf(Step.Whole) }
    SelectionContainer(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text(state.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            val signature = listOfNotNull(state.author.ifEmpty { null }, state.year).joinToString(", ")
            if (signature.isNotEmpty()) {
                Text(
                    signature,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            DisableSelection { SecondaryButton(R.string.to_collection, onPick, Modifier.padding(top = 8.dp)) }
            if (state.myId != null) DisableSelection { Steps(step) { step = it } }
            if (step == Step.Whole) Text(state.text, style = PoemText, modifier = Modifier.padding(top = 16.dp, bottom = 24.dp))
            else DisableSelection { key(step) { HiddenText(state.text, step) } }
        }
    }
}

@Composable
private fun Steps(current: Step, onStep: (Step) -> Unit) {
    FlowRow(Modifier.padding(top = 8.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Step.entries.forEach { step ->
            val name = when (step) {
                Step.Whole -> R.string.step_whole
                Step.Gaps -> R.string.step_gaps
                Step.Letters -> R.string.step_letters
            }
            FilterChip(step == current, { onStep(step) }, { Text(stringResource(name)) })
        }
    }
}

/** A tap on a line shows it, another one hides it again. */
@Composable
private fun HiddenText(text: String, step: Step) {
    var shown by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    val open = stringResource(R.string.step_show)
    Text(
        stringResource(R.string.step_hint),
        Modifier.padding(top = 8.dp, bottom = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(Modifier.padding(bottom = 24.dp)) {
        text.lines().forEachIndexed { i, line ->
            val visible = i in shown
            Text(
                if (visible) line else hideWords(line, i, step),
                style = PoemText,
                color = if (visible) MaterialTheme.colorScheme.primary else Color.Unspecified,
                modifier = if (line.isBlank()) Modifier
                else Modifier.fillMaxWidth().clickable(onClickLabel = open) { shown = if (visible) shown - i else shown + i },
            )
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
