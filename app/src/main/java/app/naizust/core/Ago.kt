package app.naizust.core

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

fun ago(then: Instant, now: Instant, zone: ZoneId): String {
    val days = ChronoUnit.DAYS.between(then.atZone(zone).toLocalDate(), now.atZone(zone).toLocalDate()).toInt()
    return when {
        days <= 0 -> "сегодня"
        days == 1 -> "вчера"
        days < 14 -> count(days, "день", "дня", "дней")
        days < 30 -> count(days / 7, "неделю", "недели", "недель")
        days < 365 -> count(days / 30, "месяц", "месяца", "месяцев")
        else -> count(days / 365, "год", "года", "лет")
    }
}

private fun count(n: Int, one: String, few: String, many: String) = "$n ${plural(n, one, few, many)} назад"

/** Своя функция, а не ресурс plurals: тот выбирает форму по языку телефона, а интерфейс всегда русский. */
internal fun plural(n: Int, one: String, few: String, many: String): String = when {
    n % 100 in 11..14 -> many
    n % 10 == 1 -> one
    n % 10 in 2..4 -> few
    else -> many
}
