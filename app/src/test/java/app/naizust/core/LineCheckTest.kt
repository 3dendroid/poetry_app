package app.naizust.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LineCheckTest {
    @Test
    fun `ignores case punctuation yo hyphen and spaces`() =
        assertTrue(checkLine("Кто-то, \u00ABёлка\u00BB!", "кто то\u00A0 елка").accepted)

    @Test
    fun `forgives one letter in words of five or more`() {
        val r = checkLine("И мачта гнется и скрыпит...", "и мачта гнется и скрипит")
        assertTrue(r.accepted)
        assertEquals(Mark.Typo("скрипит"), r.marks[4])
        assertTrue(checkLine("далекой", "далекоой").accepted)
        assertTrue(checkLine("далекой", "далеко").accepted)
        assertFalse(checkLine("буря", "бура").accepted)
        assertFalse(checkLine("далекой", "делекай").accepted)
    }

    @Test
    fun `marks missing word without revealing it`() = assertEquals(
        LineCheck(false, listOf(Mark.Ok("Белеет"), Mark.Missing, Mark.Ok("одинокой"))),
        checkLine("Белеет парус одинокой", "Белеет одинокой"),
    )

    @Test
    fun `marks extra and wrong words`() {
        assertEquals(
            LineCheck(false, listOf(Mark.Ok("Белеет"), Mark.Wrong("мой"), Mark.Ok("парус"))),
            checkLine("Белеет парус", "Белеет мой парус"),
        )
        assertEquals(
            LineCheck(false, listOf(Mark.Ok("Белеет"), Mark.Wrong("дом"))),
            checkLine("Белеет парус", "Белеет дом"),
        )
    }

    @Test
    fun `hint opens next word and drops the rest`() {
        val e = "Что ищет он в стране далекой?"
        assertEquals(Hint("Что", 0..2), hint(e, ""))
        assertEquals(Hint("Что ищет он", 9..10), hint(e, "что ищет она"))
        assertEquals("Что ищет он в стране далекой", hint(e, "что ищет он в стране дал").text)
        assertEquals(Hint(e, null), hint(e, "что ищет он в стране далекой"))
    }

    @Test
    fun `hint keeps words with a forgiven typo`() =
        assertEquals("Скрыпит под снегом старый дом", hint("Скрыпит под снегом старый дом", "Скрипит под снегом старый").text)

    @Test
    fun `hint corrects the first mistake and keeps the rest`() {
        val e = "Играют волны - ветер свищет,"
        assertEquals(Hint("играют волны, ветер свистит", 7..11), hint(e, "играют тучи, ветер свистит"))
        assertEquals(Hint("играют волны ветер", 7..11), hint(e, "играют ветер"))
        assertEquals(Hint("Играют волны ветер", 0..5), hint(e, "волны ветер"))
        assertEquals(Hint("играют волны ветер свищет", null), hint(e, "играют синие волны ветер свищет"))
        assertEquals(Hint(e, null), hint(e, "играют волны ветер свищет вдали"))
    }

    @Test
    fun `repeated hints lead to the whole line`() {
        val e = "Играют волны - ветер свищет,"
        for (typed in listOf("", "ветер", "а б в г д е", "свищет ветер волны играют")) {
            assertTrue(typed, checkLine(e, generateSequence(typed) { hint(e, it).text }.elementAt(8)).accepted)
        }
    }
}
