package app.naizust.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class CountsTest {
    @get:Rule
    val compose = createComposeRule()

    private val zone = ZoneId.of("Europe/Moscow")
    private val now = Instant.parse("2026-12-27T09:00:00Z")

    private fun check(vararg expected: String, texts: @Composable () -> List<String>) {
        var actual = emptyList<String>()
        compose.setContent { actual = texts() }
        compose.waitForIdle()
        assertEquals(expected.toList(), actual)
    }

    @Composable
    private fun daysAgo(vararg days: Long) = days.map { ago(now.minus(it, ChronoUnit.DAYS), now, zone) }

    @Test
    fun `counts in days weeks months and years`() = check(
        "сегодня", "вчера", "2 дня назад", "6 дней назад", "13 дней назад", "2 недели назад", "3 недели назад",
        "1 месяц назад", "2 месяца назад", "1 год назад", "5 лет назад",
    ) { daysAgo(0, 1, 2, 6, 13, 14, 21, 30, 60, 400, 2000) }

    @Test
    @Config(qualifiers = "+en")
    fun `counts in English`() = check(
        "today", "yesterday", "2 days ago", "2 weeks ago", "1 month ago", "1 year ago", "1 line", "14 of 20 lines",
    ) { daysAgo(0, 1, 2, 14, 30, 400) + lineCount(1) + linesOf(14, 20) }

    @Test
    fun `yesterday is a calendar day`() = check("вчера") {
        listOf(ago(Instant.parse("2026-12-26T20:59:00Z"), Instant.parse("2026-12-26T21:01:00Z"), zone))
    }

    @Test
    fun `line counter agrees with the number`() =
        check("21 строка", "33 строки", "12 строк", "14 из 20 строк", "1 из 21 строки", "0 из 11 строк") {
            listOf(lineCount(21), lineCount(33), lineCount(12), linesOf(14, 20), linesOf(1, 21), linesOf(0, 11))
        }
}
