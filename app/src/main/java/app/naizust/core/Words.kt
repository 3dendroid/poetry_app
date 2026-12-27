package app.naizust.core

import java.text.Normalizer

/** Слово строки: [range] — место в исходной строке, [normalized] — вид для сравнения. */
data class Word(val range: IntRange, val normalized: String)

private const val WORD_CHARS = "[\\p{L}\\p{M}\\p{N}]"
private const val APOSTROPHES = "['’ʼ`]"
private val WORD = Regex("$WORD_CHARS+(?:$APOSTROPHES$WORD_CHARS+)*")
private val APOSTROPHE = Regex(APOSTROPHES)
private val STRESS = Regex("[\u0300\u0301]")

fun words(line: String): List<Word> = WORD.findAll(line).map { Word(it.range, normalize(it.value)) }.toList()

private fun normalize(word: String): String {
    val bare = Normalizer.normalize(word.replace(APOSTROPHE, ""), Normalizer.Form.NFD).replace(STRESS, "")
    return Normalizer.normalize(bare, Normalizer.Form.NFC).lowercase().replace('ё', 'е')
}

fun searchForm(text: String): String = words(text).joinToString(" ") { it.normalized }

/** Строки, которые пишут по памяти: пустые и состоящие из одних знаков пропускаются. */
fun writingLines(text: String): List<String> =
    text.lines().filter { words(it).isNotEmpty() }.map { line -> line.trim { it.isWhitespace() || it == '\u00A0' } }

private val INVISIBLE = Regex("\\p{Cf}")

/** Убирает мягкие переносы и другие невидимые знаки: они приходят с веб-страниц и рвут слова. */
fun String.withoutInvisible(): String = replace(INVISIBLE, "")
