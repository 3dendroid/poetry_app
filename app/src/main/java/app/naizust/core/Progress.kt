package app.naizust.core

data class LineState(val text: String, val clean: Boolean)

/** Carries progress over to an edited text: lines whose words have not changed keep their mark. */
fun carryProgress(old: List<LineState>, newText: String): List<LineState> {
    val new = writingLines(newText)
    val oldForms = old.map { searchForm(it.text) }
    val newForms = new.map(::searchForm)
    // Usually only a few lines are edited: the equal head and tail are matched without the table
    val head = oldForms.zip(newForms).takeWhile { (a, b) -> a == b }.size
    val tail = oldForms.drop(head).asReversed().zip(newForms.drop(head).asReversed()).takeWhile { (a, b) -> a == b }.size
    val source = arrayOfNulls<Int>(new.size)
    for (j in 0 until head) source[j] = j
    for (k in 1..tail) source[new.size - k] = old.size - k
    commonLines(oldForms.subList(head, old.size - tail), newForms.subList(head, new.size - tail))
        .forEach { (i, j) -> source[head + j] = head + i }
    return new.mapIndexed { j, text -> LineState(text, source[j]?.let { old[it].clean } ?: false) }
}

/** Longest common subsequence as pairs of an index in a and an index in b. */
private fun commonLines(a: List<String>, b: List<String>): List<Pair<Int, Int>> {
    val length = Array(a.size + 1) { IntArray(b.size + 1) }
    for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
        length[i][j] = if (a[i] == b[j]) length[i + 1][j + 1] + 1 else maxOf(length[i + 1][j], length[i][j + 1])
    }
    val pairs = mutableListOf<Pair<Int, Int>>()
    var i = 0
    var j = 0
    while (i < a.size && j < b.size) {
        when {
            a[i] == b[j] -> pairs += i++ to j++
            length[i + 1][j] >= length[i][j + 1] -> i++
            else -> j++
        }
    }
    return pairs
}

fun linesOf(clean: Int, total: Int): String =
    "$clean из $total ${if (total % 10 == 1 && total % 100 != 11) "строки" else "строк"}"

fun lineCount(n: Int): String = "$n ${plural(n, "строка", "строки", "строк")}"
