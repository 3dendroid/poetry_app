package app.naizust.core

data class LineState(val text: String, val clean: Boolean)

/** Переносит прогресс на исправленный текст: строки, слова которых не изменились, сохраняют отметку. */
fun carryProgress(old: List<LineState>, newText: String): List<LineState> {
    val new = writingLines(newText)
    val oldForms = old.map { searchForm(it.text) }
    val newForms = new.map(::searchForm)
    val common = Array(old.size + 1) { IntArray(new.size + 1) }
    for (i in old.indices.reversed()) for (j in new.indices.reversed()) {
        common[i][j] =
            if (oldForms[i] == newForms[j]) common[i + 1][j + 1] + 1 else maxOf(common[i + 1][j], common[i][j + 1])
    }
    var i = 0
    return new.mapIndexed { j, text ->
        while (i < old.size && oldForms[i] != newForms[j] && common[i + 1][j] >= common[i][j + 1]) i++
        val kept = i < old.size && oldForms[i] == newForms[j]
        LineState(text, kept && old[i].clean).also { if (kept) i++ }
    }
}

fun linesOf(clean: Int, total: Int): String =
    "$clean из $total ${if (total % 10 == 1 && total % 100 != 11) "строки" else "строк"}"
