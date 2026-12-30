package app.naizust.core

import java.time.LocalDate

/** The days when at least one line was written correctly. */
data class Practice(val today: LocalDate, val days: Set<LocalDate>) {
    /** Days in a row up to today, or up to yesterday if there was no practice today. */
    val streak: Int
        get() = generateSequence(if (today in days) today else today.minusDays(1)) { it.minusDays(1) }
            .takeWhile { it in days }.count()

    /** The last seven days, today is the last. */
    val week: List<LocalDate> get() = (6L downTo 0L).map(today::minusDays)
}
