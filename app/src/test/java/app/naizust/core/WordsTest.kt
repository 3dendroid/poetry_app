package app.naizust.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WordsTest {
    @Test
    fun `ignores case punctuation yo and stress marks`() =
        assertEquals(listOf("еще", "ты", "дремлешь"), words("Ещё ты дре\u0301млешь,").map { it.normalized })

    @Test
    fun `short i survives normalization`() = assertEquals("мой", searchForm("Мой"))

    @Test
    fun `apostrophe joins and hyphen splits`() =
        assertEquals("дартаньян кто то", searchForm("д'Артаньян — кто-то"))

    @Test
    fun `range points at the word in the original line`() {
        val line = "«Ёлка», ме\u0301сяц!"
        assertEquals(listOf("Ёлка", "ме\u0301сяц"), words(line).map { line.substring(it.range) })
    }

    @Test
    fun `splits pasted text`() =
        assertEquals(listOf("Раз", "Два"), writingLines("Раз\r\n\t\r\n***\r\n\u00A0Два "))
}
