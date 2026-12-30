package com.example.buildit.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class ReviewType(val key: String, val openDays: Long) {
    YEAR("year", 60), QUARTER("quarter", 30), MONTH("month", 14), WEEK("week", 6)
}

data class ReviewPeriod(val type: ReviewType, val start: LocalDate, val end: LocalDate) {
    val id: String get() = "${type.key}:$end"
}

object ReviewSchedule {
    /** The latest period of this type that has reached its last day. */
    fun latest(type: ReviewType, today: LocalDate): ReviewPeriod = when (type) {
        ReviewType.WEEK -> {
            val end = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
            ReviewPeriod(type, end.minusDays(6), end)
        }
        ReviewType.MONTH -> months(type, today, 1)
        ReviewType.QUARTER -> months(type, today, 3)
        ReviewType.YEAR -> months(type, today, 12)
    }

    /** One review at a time on Today: the longest period first. [firstDay] is day 1 of the first plan. */
    fun due(today: LocalDate, firstDay: LocalDate, doneIds: Set<String>): ReviewPeriod? =
        available(today, firstDay).firstOrNull { it.id !in doneIds && today <= it.end.plusDays(it.type.openDays) }

    fun available(today: LocalDate, firstDay: LocalDate): List<ReviewPeriod> =
        ReviewType.entries.map { latest(it, today) }.filter { it.end >= firstDay }

    private fun months(type: ReviewType, today: LocalDate, length: Int): ReviewPeriod {
        val blockStart = LocalDate.of(today.year, ((today.monthValue - 1) / length) * length + 1, 1)
        val blockEnd = blockStart.plusMonths(length.toLong()).minusDays(1)
        return if (today >= blockEnd) ReviewPeriod(type, blockStart, blockEnd)
        else ReviewPeriod(type, blockStart.minusMonths(length.toLong()), blockStart.minusDays(1))
    }
}
