package app.naizust.ui.writing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.naizust.R
import app.naizust.core.Mark
import app.naizust.ui.PoemText
import app.naizust.ui.SecondaryButton
import app.naizust.ui.TopBar
import app.naizust.ui.lineCount
import app.naizust.ui.linesOf

@Composable
fun WritingScreen(title: String, state: WritingState, input: String, actions: WritingActions, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopBar(title, onBack) {
                if (state is WritingState.Line) {
                    Text(
                        stringResource(R.string.writing_line, state.number, state.total),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()
        when (state) {
            WritingState.Loading -> Unit
            is WritingState.Resume -> Resume(state, actions, modifier)
            is WritingState.ChoosePart -> ChoosePart(state, actions, modifier)
            is WritingState.Line -> Lines(state, input, actions, modifier)
            is WritingState.Summary -> Summary(state, actions, onBack, modifier)
        }
    }
}

@Composable
private fun Lines(state: WritingState.Line, input: String, actions: WritingActions, modifier: Modifier) {
    val list = rememberLazyListState()
    LaunchedEffect(state.done.size, state.marks) {
        if (state.done.isNotEmpty()) list.scrollToItem(state.done.lastIndex)
    }
    Column(modifier.imePadding()) {
        LinearProgressIndicator(
            progress = { (state.number - 1f) / state.total },
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).clearAndSetSemantics { },
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, verticalArrangement = Arrangement.Bottom) {
            items(state.done) { Done(it) }
        }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            state.marks?.let { Marks(it) }
            LineField(input, actions)
            SecondaryButton(R.string.writing_hint, actions::hint, Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun Done(line: DoneLine) {
    val notClean = stringResource(R.string.writing_not_clean)
    val text = buildAnnotatedString {
        append(line.text)
        line.typos.forEach { addStyle(SpanStyle(textDecoration = TextDecoration.Underline), it.first, it.last + 1) }
    }
    Row(Modifier.padding(horizontal = 24.dp, vertical = 2.dp)) {
        Text(
            if (line.clean) "✓" else "·",
            style = PoemText,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(24.dp).clearAndSetSemantics { },
        )
        Text(
            text,
            style = PoemText,
            color = if (line.clean) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { if (!line.clean) stateDescription = notClean },
        )
    }
}

@Composable
private fun Marks(marks: List<Mark>) {
    val spoken = marks.map {
        when (it) {
            is Mark.Ok -> it.text
            is Mark.Typo -> stringResource(R.string.writing_typo, it.text)
            is Mark.Wrong -> stringResource(R.string.writing_wrong, it.text)
            Mark.Missing -> stringResource(R.string.writing_missing)
        }
    }.joinToString(", ")
    Text(
        markedText(marks),
        style = PoemText,
        modifier = Modifier.padding(bottom = 8.dp).semantics {
            contentDescription = spoken
            liveRegion = LiveRegionMode.Polite // the result is read out by itself
        },
    )
}

/** Mistakes are not shown by colour alone: a wrong word is struck out, a missing one leaves a gap. */
@Composable
private fun markedText(marks: List<Mark>): AnnotatedString {
    val error = MaterialTheme.colorScheme.error
    return buildAnnotatedString {
        marks.forEachIndexed { i, mark ->
            if (i > 0) append(' ')
            when (mark) {
                is Mark.Ok -> append(mark.text)
                is Mark.Typo -> withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(mark.text) }
                is Mark.Wrong -> withStyle(SpanStyle(error, textDecoration = TextDecoration.LineThrough)) {
                    append(mark.text)
                }
                Mark.Missing -> withStyle(SpanStyle(error)) { append("＿＿") }
            }
        }
    }
}

@Composable
private fun LineField(input: String, actions: WritingActions) {
    var field by remember { mutableStateOf(TextFieldValue(input, TextRange(input.length))) }
    // The text was not changed by the keyboard (a hint, a new line): move the cursor to the end
    if (field.text != input) field = TextFieldValue(input, TextRange(input.length))
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    WithoutSuggestions {
        OutlinedTextField(
            value = field,
            onValueChange = {
                field = it
                if (it.text != input) actions.onInput(it.text)
            },
            placeholder = { Text(stringResource(R.string.writing_field)) },
            textStyle = PoemText,
            shape = MaterialTheme.shapes.medium,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onNext = { actions.submit() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
}

@Composable
private fun Resume(state: WritingState.Resume, actions: WritingActions, modifier: Modifier) {
    Column(
        modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.writing_unfinished, state.line, state.total),
            style = MaterialTheme.typography.titleMedium,
        )
        Button(onClick = actions::resume) { Text(stringResource(R.string.writing_resume)) }
        SecondaryButton(R.string.writing_restart, actions::restart)
    }
}

@Composable
private fun ChoosePart(state: WritingState.ChoosePart, actions: WritingActions, modifier: Modifier) {
    LazyColumn(modifier) {
        item {
            Text(
                stringResource(R.string.writing_choose),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp),
            )
            ListItem(Modifier.clickable { actions.choose(0 until state.total) }) {
                Text(stringResource(R.string.writing_whole, lineCount(state.total)))
            }
            HorizontalDivider()
        }
        items(state.parts) { part ->
            ListItem(
                modifier = Modifier.clickable { actions.choose(part.lines) },
                overlineContent = {
                    Text(stringResource(R.string.writing_part, part.lines.first + 1, part.lines.last + 1))
                },
            ) { Text(part.firstLine) }
            HorizontalDivider()
        }
    }
}

@Composable
private fun Summary(state: WritingState.Summary, actions: WritingActions, onBack: () -> Unit, modifier: Modifier) {
    Column(modifier) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.notClean.isEmpty()) {
                        Text(
                            stringResource(R.string.writing_perfect),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                    Text(
                        stringResource(R.string.writing_summary, linesOf(state.clean, state.total)),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (state.notClean.isNotEmpty()) Text(stringResource(R.string.writing_repeat_these))
                }
            }
            items(state.notClean) { Text(it, Modifier.padding(horizontal = 24.dp, vertical = 2.dp), style = PoemText) }
        }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            Button(onClick = actions::again, Modifier.fillMaxWidth()) { Text(stringResource(R.string.writing_again)) }
            SecondaryButton(R.string.writing_done, onBack, Modifier.fillMaxWidth())
        }
    }
}
