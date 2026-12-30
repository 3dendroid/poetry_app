package app.naizust.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StepsTest {
    @Test
    fun `whole text is not changed`() = assertEquals("Белеет парус", hideWords("Белеет парус", 0, Step.Whole))

    @Test
    fun `gaps are as long as words and move from line to line`() {
        val line = "Что ищет он в стране далёкой?"
        assertEquals("Что ____ он в ______ далёкой?", hideWords(line, 0, Step.Gaps))
        assertEquals("___ ищет он _ стране далёкой?", hideWords(line, 1, Step.Gaps))
        assertEquals("Что ищет __ в стране _______?", hideWords(line, 2, Step.Gaps))
    }

    @Test
    fun `first letters keep punctuation`() {
        assertEquals("В т м г!..", hideWords("В тумане моря голубом!..", 0, Step.Letters))
        assertEquals("К-т", hideWords("Кто-то", 0, Step.Letters))
        assertEquals("", hideWords("", 0, Step.Letters))
    }
}
