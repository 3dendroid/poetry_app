package app.naizust.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PracticeTest {
    private val today = LocalDate.of(2027, 1, 2)
    private fun streak(vararg daysAgo: Long) = Practice(today, daysAgo.map(today::minusDays).toSet()).streak

    @Test
    fun `days in a row are counted up to a gap`() {
        assertEquals(0, streak())
        assertEquals(1, streak(0))
        assertEquals(3, streak(0, 1, 2, 4, 5))
        assertEquals("today is not over yet", 2, streak(1, 2))
        assertEquals(0, streak(2, 3))
    }

    @Test
    fun `week ends today`() {
        assertEquals((27..31).map { LocalDate.of(2026, 12, it) } + listOf(today.minusDays(1), today), Practice(today, emptySet()).week)
    }
}
