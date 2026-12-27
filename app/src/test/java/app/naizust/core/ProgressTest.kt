package app.naizust.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressTest {
    private fun flags(old: List<LineState>, text: String) = carryProgress(old, text).map { it.clean }

    @Test
    fun `unchanged lines keep progress`() {
        val old = listOf(LineState("Ветер", true), LineState("Буря", true), LineState("Море", false))
        assertEquals(listOf(true, false, true, false), flags(old, "Ветер\nНовая\nБуря\nМоре"))
    }

    @Test
    fun `punctuation edit keeps progress`() =
        assertEquals(listOf(true), flags(listOf(LineState("Ветер", true)), "ветер,"))

    @Test
    fun `refrain is matched in order`() {
        val old = listOf(LineState("Припев", true), LineState("Куплет", false), LineState("Припев", false))
        assertEquals(listOf(true, false, false), flags(old, "Припев\nКуплет\nПрипев"))
    }

    @Test
    fun `one edited line in a very long text`() {
        val old = List(40_000) { LineState("строка $it", true) }
        val text = old.map { it.text }.toMutableList().also { it[19_999] = "другая" }.joinToString("\n")
        assertEquals(listOf(19_999), flags(old, text).withIndex().filter { !it.value }.map { it.index })
    }

    @Test
    fun `line counter agrees with the number`() {
        assertEquals(listOf("21 строка", "33 строки", "12 строк"), listOf(21, 33, 12).map(::lineCount))
        assertEquals("14 из 20 строк", linesOf(14, 20))
        assertEquals("1 из 21 строки", linesOf(1, 21))
        assertEquals("0 из 11 строк", linesOf(0, 11))
    }
}
