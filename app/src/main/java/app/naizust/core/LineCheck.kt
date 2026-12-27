package app.naizust.core

sealed interface Mark {
    data class Ok(val text: String) : Mark
    data class Typo(val text: String) : Mark
    data class Wrong(val text: String) : Mark
    data object Missing : Mark
}

data class LineCheck(val accepted: Boolean, val marks: List<Mark>)

private const val TYPO_MIN_LETTERS = 5

fun checkLine(expected: String, typed: String): LineCheck {
    val want = words(expected).map { it.normalized }
    val got = words(typed)
    // cost[i][j] is the smallest number of mistakes between want from i and got from j
    val cost = Array(want.size + 1) { IntArray(got.size + 1) }
    for (i in want.size downTo 0) for (j in got.size downTo 0) {
        cost[i][j] = when {
            i == want.size -> got.size - j
            j == got.size -> want.size - i
            else -> minOf(
                cost[i + 1][j + 1] + if (matches(want[i], got[j].normalized)) 0 else 1,
                cost[i + 1][j] + 1,
                cost[i][j + 1] + 1,
            )
        }
    }
    val marks = mutableListOf<Mark>()
    var i = 0
    var j = 0
    while (i < want.size || j < got.size) {
        val text = got.getOrNull(j)?.let { typed.substring(it.range) }
        val same = i < want.size && j < got.size && matches(want[i], got[j].normalized)
        when {
            same && cost[i][j] == cost[i + 1][j + 1] -> {
                marks += if (want[i] == got[j].normalized) Mark.Ok(text!!) else Mark.Typo(text!!)
                i++
                j++
            }
            i < want.size && j < got.size && cost[i][j] == cost[i + 1][j + 1] + 1 -> {
                marks += Mark.Wrong(text!!)
                i++
                j++
            }
            j < got.size && cost[i][j] == cost[i][j + 1] + 1 -> {
                marks += Mark.Wrong(text!!)
                j++
            }
            else -> {
                marks += Mark.Missing
                i++
            }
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

/** Adds the next word after a correct beginning; everything typed after that is dropped. */
fun hint(expected: String, typed: String): String {
    val want = words(expected)
    val correct = want.zip(words(typed)).takeWhile { (w, t) -> matches(w.normalized, t.normalized) }.size
    return if (correct == want.size) expected else expected.substring(0, want[correct].range.last + 1)
}
