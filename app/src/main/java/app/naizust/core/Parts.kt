package app.naizust.core

const val LONG_POEM_LINES = 16
private const val CHUNK = 8
private const val MIN_TAIL = 4

/** Части длинного стихотворения: номера строк в [writingLines]. У короткого частей нет. */
fun parts(text: String): List<IntRange> {
    val stanzas = stanzaSizes(text)
    val total = stanzas.sum()
    if (total <= LONG_POEM_LINES) return emptyList()
    val sizes = if (stanzas.size > 1 && stanzas.any { it > 1 }) stanzas else chunkSizes(total)
    var start = 0
    return sizes.map { size -> (start until start + size).also { start += size } }
}

private fun stanzaSizes(text: String): List<Int> {
    val sizes = mutableListOf(0)
    for (line in text.lines()) {
        if (line.isBlank()) sizes += 0
        else if (words(line).isNotEmpty()) sizes[sizes.lastIndex]++
    }
    return sizes.filter { it > 0 }
}

private fun chunkSizes(total: Int): List<Int> {
    val sizes = MutableList(total / CHUNK) { CHUNK }
    val tail = total % CHUNK
    if (tail >= MIN_TAIL) sizes += tail else sizes[sizes.lastIndex] += tail
    return sizes
}
