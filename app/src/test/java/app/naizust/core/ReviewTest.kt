package app.naizust.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewTest {
    @Test
    fun `pauses grow and the last one is repeated`() {
        val reviews = generateSequence(firstReview(LocalDate.of(2026, 12, 1))) { it.repeated(it.next) }.take(6).toList()
        val pauses = reviews.zipWithNext { a, b -> ChronoUnit.DAYS.between(a.next, b.next) }
        assertEquals(LocalDate.of(2026, 12, 2), reviews.first().next)
        assertEquals(listOf(7L, 30L, 90L, 90L, 90L), pauses)
    }
}
