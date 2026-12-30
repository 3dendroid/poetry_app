package app.naizust.ui.writing

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.naizust.core.Mark
import app.naizust.core.Practice
import app.naizust.core.checkLine
import app.naizust.core.hint as nextWord
import app.naizust.core.parts
import app.naizust.core.words
import app.naizust.poems.Poem
import app.naizust.poems.PoemsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface WritingState {
    data object Loading : WritingState

    /** There is an unfinished attempt: resume it or start over. */
    data class Resume(val line: Int, val total: Int) : WritingState
    data class ChoosePart(val parts: List<PoemPart>, val total: Int) : WritingState
    
    /** [hinted] is the place of the word that has just been hinted. */
    data class Line(
        val done: List<DoneLine>,
        val number: Int,
        val total: Int,
        val marks: List<Mark>?,
        val hinted: IntRange? = null,
    ) : WritingState
    data class Summary(val clean: Int, val total: Int, val notClean: List<String>, val practice: Practice) :
        WritingState
}

data class PoemPart(val lines: IntRange, val firstLine: String)

/** [typos] are the places of forgiven typos in the original line. */
data class DoneLine(val text: String, val typos: List<IntRange>, val clean: Boolean)

interface WritingActions {
    fun onInput(text: String)
    fun submit()
    fun hint()
    fun resume()
    fun restart()
    fun choose(lines: IntRange)
    fun again()
}

class WritingViewModel(
    private val poems: PoemsRepository,
    private val id: Long,
    private val saved: SavedStateHandle,
) : ViewModel(), WritingActions {
    private val _state = MutableStateFlow<WritingState>(WritingState.Loading)
    val state: StateFlow<WritingState> = _state

    /** The unfinished line survives rotation and process death. */
    val input: StateFlow<String> = saved.getStateFlow(INPUT, "")
    val title = MutableStateFlow("")

    private val typos = mutableMapOf<Int, List<IntRange>>()
    private val queue = Mutex()

    init {
        act {
            val poem = poem() ?: return@act
            title.value = poem.title
            val finished = saved.get<IntArray>(FINISHED)
            when {
                finished != null -> showSummary(poem, finished[0]..finished[1])
                poem.attempt == null -> begin(poem)
                saved.get<Boolean>(ACTIVE) == true -> showLine(poem)
                else -> with(poem.attempt) {
                    _state.value = WritingState.Resume(current - lines.first + 1, lines.count())
                }
            }
        }
    }

    override fun onInput(text: String) {
        saved[INPUT] = text
        val line = _state.value as? WritingState.Line ?: return
        if (line.marks != null || line.hinted != null) _state.value = line.copy(marks = null, hinted = null)
    }

    override fun submit() {
        act {
            val typed = input.value
            if (words(typed).isEmpty()) return@act
            val poem = poem() ?: return@act
            val attempt = poem.attempt ?: return@act
            val line = attempt.current
            val expected = poem.lines[line].text
            val check = checkLine(expected, typed)
            if (check.accepted) {
                saved[INPUT] = ""
                typos[line] = words(expected).filterIndexed { i, _ -> check.marks[i] is Mark.Typo }.map { it.range }
                poems.acceptLine(id, line)
                val updated = poem() ?: return@act
                if (updated.attempt == null) showSummary(updated, attempt.lines) else showLine(updated)
            } else {
                poems.markDirty(id, line)
                if (input.value == typed) showLine(poem, check.marks)
            }
        }
    }

    override fun hint() = act {
        val poem = poem() ?: return@act
        val line = poem.attempt?.current ?: return@act
        poems.markDirty(id, line)
        val expected = poem.lines[line].text
        val hint = nextWord(expected, input.value)
        val checked = (_state.value as? WritingState.Line)?.marks != null
        onInput(hint.text)
        // The other mistakes stay highlighted
        val marks = if (checked) checkLine(expected, hint.text).takeIf { !it.accepted }?.marks else null
        (_state.value as? WritingState.Line)?.let { _state.value = it.copy(marks = marks, hinted = hint.word) }
    }

    override fun resume() = act { poem()?.let { showLine(it) } }

    override fun restart() = act { poem()?.let { begin(it) } }

    override fun choose(lines: IntRange) = act { start(lines) }

    override fun again() = act { saved.get<IntArray>(FINISHED)?.let { start(it[0]..it[1]) } }

    private suspend fun begin(poem: Poem) {
        val parts = parts(poem.text)
        if (parts.isEmpty()) {
            start(poem.lines.indices)
        } else {
            _state.value =
                WritingState.ChoosePart(parts.map { PoemPart(it, poem.lines[it.first].text) }, poem.lines.size)
        }
    }

    private suspend fun start(lines: IntRange) {
        typos.clear()
        saved[INPUT] = ""
        saved.remove<IntArray>(FINISHED)
        poems.startAttempt(id, lines)
        poem()?.let { showLine(it) }
    }

    private fun showLine(poem: Poem, marks: List<Mark>? = null) {
        val attempt = poem.attempt ?: return
        saved[ACTIVE] = true
        val done = (attempt.lines.first until attempt.current).map {
            DoneLine(poem.lines[it].text, typos[it].orEmpty(), poem.lines[it].clean)
        }
        _state.value = WritingState.Line(done, done.size + 1, attempt.lines.count(), marks)
    }

    private suspend fun showSummary(poem: Poem, lines: IntRange) {
        saved[FINISHED] = intArrayOf(lines.first, lines.last)
        val written = poem.lines.slice(lines)
        val notClean = written.filter { !it.clean }.map { it.text }
        _state.value =
            WritingState.Summary(written.size - notClean.size, written.size, notClean, poems.practice())
    }

    private suspend fun poem() = poems.poem(id).first()

    /** Actions run one after another: a second tap already sees the new state. */
    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch { queue.withLock { block() } }
    }

    private companion object {
        const val INPUT = "input"
        const val ACTIVE = "active"
        const val FINISHED = "finished"
    }
}
