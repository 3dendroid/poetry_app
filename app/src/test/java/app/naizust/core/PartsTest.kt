package app.naizust.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PartsTest {
    private fun poem(lines: Int) = (1..lines).joinToString("\n") { "строка $it" }

    @Test
    fun `short poem has no parts`() = assertEquals(emptyList<IntRange>(), parts(poem(16)))

    @Test
    fun `short tail joins the last part`() = assertEquals(listOf(0..7, 8..16), parts(poem(17)))

    @Test
    fun `tail of four lines is its own part`() = assertEquals(listOf(0..7, 8..15, 16..19), parts(poem(20)))

    @Test
    fun `blank lines define parts`() = assertEquals(
        listOf(0..5, 6..11, 12..17),
        parts("\n" + poem(6) + "\n\n" + poem(6) + "\n \n\n" + poem(6) + "\n"),
    )

    @Test
    fun `blank line after every line does not make one-line parts`() =
        assertEquals(listOf(0..7, 8..16), parts(poem(17).replace("\n", "\n\n")))
}
