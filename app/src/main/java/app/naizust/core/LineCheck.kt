package app.naizust.core

sealed interface Mark {
    data class Ok(val text: String) : Mark
    data class Typo(val text: String) : Mark
    data class Wrong(val text: String) : Mark
    data object Missing : Mark
}

data class LineCheck(val accepted: Boolean, val marks: List<Mark>)

private const val TYPO_MIN_LETTERS = 5

/** A word of the original and the typed word in its place. One of them is null for an extra or a missing word. */
private data class WordPair(val want: Word?, val got: Word?) {
    val same get() = want != null && got != null && matches(want.normalized, got.normalized)
}

/** Pairs the words so that there are as few mistakes as possible. */
private fun align(want: List<Word>, got: List<Word>): List<WordPair> {
    // cost[i][j] is the smallest number of mistakes between want from i and got from j
    val cost = Array(want.size + 1) { IntArray(got.size + 1) }
    for (i in want.size downTo 0) for (j in got.size downTo 0) {
        cost[i][j] = when {
            i == want.size -> got.size - j
            j == got.size -> want.size - i
            else -> minOf(
                cost[i + 1][j + 1] + if (WordPair(want[i], got[j]).same) 0 else 1,
                cost[i + 1][j] + 1,
                cost[i][j + 1] + 1,
            )
        }
    }
    val pairs = mutableListOf<WordPair>()
    var i = 0
    var j = 0
    while (i < want.size || j < got.size) {
        val both = WordPair(want.getOrNull(i), got.getOrNull(j))
        pairs += when {
            i < want.size && j < got.size && cost[i][j] == cost[i + 1][j + 1] + (if (both.same) 0 else 1) -> both
            j < got.size && cost[i][j] == cost[i][j + 1] + 1 -> both.copy(want = null)
            else -> both.copy(got = null)
        }
        if (pairs.last().want != null) i++
        if (pairs.last().got != null) j++
    }
    return pairs
}

fun checkLine(expected: String, typed: String): LineCheck {
    val marks = align(words(expected), words(typed)).map { pair ->
        val text = pair.got?.let { typed.substring(it.range) }
        when {
            text == null -> Mark.Missing
            !pair.same -> Mark.Wrong(text)
            pair.want?.normalized == pair.got.normalized -> Mark.Ok(text)
            else -> Mark.Typo(text)
        }
    }
    return LineCheck(marks.all { it is Mark.Ok || it is Mark.Typo }, marks)
}

private fun matches(want: String, got: String) =
    want == got || want.length >= TYPO_MIN_LETTERS && isOneEditApart(want, got)

private fun isOneEditApart(a: String, b: String): Boolean {
    if (a.length < b.length) return isOneEditApart(b, a)
    if (a.length - b.length > 1) return false
    val start = a.commonPrefixWith(b).length
    return a.substring(start + 1) == b.substring(if (a.length == b.length) start + 1 else start)
}

/** [word] is the place of the new word in [text]; null if no word was added. */
data class Hint(val text: String, val word: IntRange?)

/** Corrects the first mistake: puts the right word in place of a wrong or missing one or drops an extra one. The rest stays. */
fun hint(expected: String, typed: String): Hint {
    val pairs = align(words(expected), words(typed))
    val first = pairs.indexOfFirst { !it.same }
    val pair = pairs.getOrNull(first) ?: return Hint(expected, null)
    val next = pairs.drop(first + 1).firstNotNullOfOrNull { it.got }
    val want = pair.want
    return when {
        // Nothing is typed after this place: the line so far is taken from the original with its punctuation
        next == null && want == null -> Hint(expected, null)
        next == null -> Hint(expected.substring(0, want!!.range.last + 1), want.range)
        want == null -> Hint(typed.removeRange(pair.got!!.range.first, next.range.first), null)
        else -> {
            val word = expected.substring(want.range)
            val start = pair.got?.range?.first ?: next.range.first
            val text = if (pair.got == null) typed.replaceRange(start, start, "$word ") else typed.replaceRange(pair.got.range, word)
            Hint(text, start until start + word.length)
        }
    }
}
