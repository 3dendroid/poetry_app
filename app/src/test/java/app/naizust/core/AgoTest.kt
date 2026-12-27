package app.naizust.core

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class AgoTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val now = Instant.parse("2026-12-27T09:00:00Z")
    private fun daysAgo(n: Long) = ago(now.minus(n, ChronoUnit.DAYS), now, zone)

    @Test
    fun `counts in days weeks months and years`() = assertEquals(
        listOf("сегодня", "вчера", "2 дня назад", "6 дней назад", "13 дней назад", "2 недели назад", "3 недели назад", "1 месяц назад", "2 месяца назад", "1 год назад"),
        listOf<Long>(0, 1, 2, 6, 13, 14, 21, 30, 60, 400).map(::daysAgo),
    )

    @Test
    fun `yesterday is a calendar day`() =
        assertEquals("вчера", ago(Instant.parse("2026-12-26T20:59:00Z"), Instant.parse("2026-12-26T21:01:00Z"), zone))
}
