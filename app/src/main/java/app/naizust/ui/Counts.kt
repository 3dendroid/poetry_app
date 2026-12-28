package app.naizust.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.naizust.R
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
fun linesOf(clean: Int, total: Int): String = pluralStringResource(R.plurals.lines_of, total, clean, total)

@Composable
fun lineCount(n: Int): String = pluralStringResource(R.plurals.lines, n, n)

@Composable
fun poemCount(n: Int): String = count(R.plurals.poems, n)

@Composable
fun ago(then: Instant, now: Instant, zone: ZoneId): String {
    val days = ChronoUnit.DAYS.between(then.atZone(zone).toLocalDate(), now.atZone(zone).toLocalDate()).toInt()
    return when {
        days <= 0 -> stringResource(R.string.today)
        days == 1 -> stringResource(R.string.yesterday)
        days < 14 -> count(R.plurals.days_ago, days)
        days < 30 -> count(R.plurals.weeks_ago, days / 7)
        days < 365 -> count(R.plurals.months_ago, days / 30)
        else -> count(R.plurals.years_ago, days / 365)
    }
}

@Composable
private fun count(plurals: Int, n: Int) = pluralStringResource(plurals, n, n)
