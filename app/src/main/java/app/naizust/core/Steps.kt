package app.naizust.core

/** Steps from reading to writing from memory: less and less of the text is shown. */
enum class Step { Whole, Gaps, Letters }

private const val GAP_EVERY = 3

/** The [number]th line with some words replaced by gaps of the same length, or with only the first letters left. */
fun hideWords(line: String, number: Int, step: Step): String {
    if (step == Step.Whole) return line
    val text = StringBuilder(line)
    words(line).withIndex().reversed().forEach { (i, word) ->
        val shown = line.substring(word.range)
        when {
            step == Step.Letters -> text.setRange(word.range.first, word.range.last + 1, shown.take(1))
            // The place of the gap differs from line to line
            (i + number) % GAP_EVERY == 1 -> text.setRange(word.range.first, word.range.last + 1, "_".repeat(shown.length))
        }
    }
    return text.toString()
}
