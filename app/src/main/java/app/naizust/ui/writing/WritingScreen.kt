package app.naizust.ui.writing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
            state.marks?.let { Result(it) }
            LineField(input, state.marks, state.hinted, actions)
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { if (!line.clean) stateDescription = notClean },
        )
    }
}

/** The mistakes are highlighted in the field, this is only for the screen reader: the result is read out by itself. */
@Composable
private fun Result(marks: List<Mark>) {
    val spoken = marks.map {
        when (it) {
            is Mark.Ok -> it.text
            is Mark.Typo -> stringResource(R.string.writing_typo, it.text)
            is Mark.Wrong -> stringResource(R.string.writing_wrong, it.text)
            Mark.Missing -> stringResource(R.string.writing_missing)
        }
    }.joinToString(", ")
    Box(
        Modifier.size(1.dp).semantics {
            contentDescription = spoken
            liveRegion = LiveRegionMode.Polite
        },
    )
}

/** The line being written is larger than the ones above it. */
private val CurrentLine = PoemText.copy(fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)

private const val HINT_MS = 1200

@Composable
private fun LineField(input: String, marks: List<Mark>?, hinted: IntRange?, actions: WritingActions) {
    val field = rememberTextFieldState(input)
    // The text was not changed by the keyboard (a hint, a new line): move the cursor to the end
    LaunchedEffect(input) { if (field.text.toString() != input) field.setTextAndPlaceCursorAtEnd(input) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val colors = MaterialTheme.colorScheme
    val glow = remember { Animatable(0f) }
    LaunchedEffect(hinted, input) {
        glow.snapTo(if (hinted == null) 0f else 1f)
        glow.animateTo(0f, tween(HINT_MS))
    }
    val highlight by rememberUpdatedState(
        when {
            marks != null -> LineMarks(marks, SpanStyle(colors.error, background = colors.errorContainer))
            hinted != null -> HintedWord(hinted, colors.primaryContainer.copy(alpha = glow.value))
            else -> null
        },
    )
    // Always the same object: with another one the field restarts the input, and the keyboard closes and opens again
    val look = remember { OutputTransformation { highlight?.run { transformOutput() } } }
    WithoutSuggestions {
        BasicTextField(
            state = field,
            inputTransformation = {
                // A long line is wrapped, so the field has several lines, but Enter must not add one
                val typed = asCharSequence().toString()
                if (typed != originalText.toString() && typed.replace("\n", "") == originalText.toString()) {
                    revertAllChanges()
                    actions.submit()
                } else {
                    if ('\n' in typed) replace(0, length, typed.replace('\n', ' '))
                    actions.onInput(asCharSequence().toString())
                }
            },
            textStyle = CurrentLine.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
            outputTransformation = look,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            onKeyboardAction = { actions.submit() },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            decorator = { text ->
                Column {
                    Box(Modifier.padding(vertical = 8.dp)) {
                        if (input.isEmpty()) {
                            Text(stringResource(R.string.writing_field), style = PoemText, color = colors.onSurfaceVariant)
                        }
                        text()
                    }
                    HorizontalDivider(Modifier.padding(bottom = 8.dp), thickness = 2.dp, color = colors.primary)
                }
            },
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
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    BoxWithConstraints(modifier) {
        val cardHeight = maxHeight * 0.6f
        Column {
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
            AnimatedVisibility(shown, enter = slideInVertically { it }) {
                PracticeCard(state.practice, actions::again, onBack, Modifier.heightIn(max = cardHeight))
            }
        }
    }
}
