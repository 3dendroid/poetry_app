package app.naizust.core

import java.time.LocalDate

/** Days between repetitions of a learned poem; the last pause is repeated. */
private val PAUSES = listOf(1L, 7, 30, 90)

/** When a learned poem should be written again. [step] is the number of repetitions already done. */
data class Review(val step: Int, val next: LocalDate)

fun firstReview(today: LocalDate) = Review(0, today.plusDays(PAUSES.first()))

fun Review.repeated(today: LocalDate) = (step + 1).let { Review(it, today.plusDays(PAUSES[minOf(it, PAUSES.lastIndex)])) }
