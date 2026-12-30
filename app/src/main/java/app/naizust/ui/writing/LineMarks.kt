package app.naizust.ui.writing

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import app.naizust.core.Mark
import app.naizust.core.words

private const val GAP = "＿＿"

/** Highlights mistakes in the typed line. They are not shown by colour alone: a wrong word is struck out, a missing one leaves a gap. */
data class LineMarks(private val marks: List<Mark>, private val wrong: SpanStyle) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val typed = words(asCharSequence().toString()).map { it.range }
        // The text may already be newer than the marks
        if (marks.count { it != Mark.Missing } != typed.size) return
        val styles = mutableListOf<Triple<SpanStyle, Int, Int>>()
        var next = 0
        var inserted = 0
        for (mark in marks) {
            if (mark == Mark.Missing) {
                val word = typed.getOrNull(next)
                val place = if (word == null) length else word.first + inserted
                val space = if (word == null && place > 0 && !asCharSequence()[place - 1].isWhitespace()) " " else ""
                val gap = space + GAP + if (word == null) "" else " "
                insert(place, gap)
                inserted += gap.length
                val start = place + space.length
                styles += Triple(SpanStyle(wrong.color), start, start + GAP.length)
            } else {
                val word = typed[next++]
                val style = when (mark) {
                    is Mark.Wrong -> wrong.copy(textDecoration = TextDecoration.LineThrough)
                    is Mark.Typo -> SpanStyle(textDecoration = TextDecoration.Underline)
                    else -> continue
                }
                styles += Triple(style, word.first + inserted, word.last + 1 + inserted)
            }
        }
        for ((style, start, end) in styles) addStyle(style, start, end)
    }
}

/** The word that has just been hinted. */
data class HintedWord(private val word: IntRange, private val background: Color) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        if (word.last < length) addStyle(SpanStyle(background = background), word.first, word.last + 1)
    }
}
