package com.example.buildit.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

data class TargetValues(
    val goodDays: Int = 0,
    val strength: Int = 0,
    val stepDays: Int = 0,
    val studyHours: Int = 0,
    val dsa: Int = 0,
    val sql: Int = 0
)

/** Targets as the plan states them. [dsaTotalByEnd] and [sqlTotalByEnd] count from the plan's day 1. */
data class QuarterTarget(
    val id: String,
    val title: String,
    val start: LocalDate,
    val end: LocalDate,
    val goodDays: Int,
    val strength: Int,
    val dsaTotalByEnd: Int,
    val sqlTotalByEnd: Int
)

/** Targets for January to June or July to December, built from the quarters in that half. */
data class HalfYearTarget(
    val firstHalf: Boolean,
    val start: LocalDate,
    val end: LocalDate,
    val goodDays: Int,
    val strength: Int,
    val dsaTotalByEnd: Int,
    val sqlTotalByEnd: Int
)

sealed interface Pace {
    data object Done : Pace
    data object OnPace : Pace
    data class Behind(val by: Int) : Pace
}

class TargetsCalculator {
    /** Weeks starting up to 30 June of the plan's year use the first set. */
    fun weeklyTargets(
        weekStart: LocalDate,
        planYear: Int,
        untilJune30: TargetValues,
        afterJune30: TargetValues
    ): TargetValues = if (weekStart <= LocalDate.of(planYear, 6, 30)) untilJune30 else afterJune30

    fun quarterFor(date: LocalDate, quarters: List<QuarterTarget>): QuarterTarget? =
        quarters.firstOrNull { date >= it.start && date <= it.end }

    /** The half of the calendar year that [date] falls in, adding up the quarters that fall in it. */
    fun halfYearFor(date: LocalDate, quarters: List<QuarterTarget>): HalfYearTarget? {
        val firstHalf = date.monthValue <= 6
        val inHalf = quarters.filter { (it.start.monthValue <= 6) == firstHalf }.sortedBy { it.start }
        val first = inHalf.firstOrNull() ?: return null
        val last = inHalf.last()
        return HalfYearTarget(
            firstHalf = firstHalf,
            start = first.start,
            end = last.end,
            goodDays = inHalf.sumOf { it.goodDays },
            strength = inHalf.sumOf { it.strength },
            dsaTotalByEnd = last.dsaTotalByEnd,
            sqlTotalByEnd = last.sqlTotalByEnd
        )
    }

    /**
     * Where [done] should be by now if the target is spread evenly over start..end.
     * Today is not counted as elapsed, so an unfinished today never shows as behind.
     */
    fun pace(done: Int, target: Int, start: LocalDate, end: LocalDate, today: LocalDate, startValue: Int = 0): Pace {
        if (done >= target) return Pace.Done
        val total = ChronoUnit.DAYS.between(start, end) + 1
        val elapsed = ChronoUnit.DAYS.between(start, today).coerceIn(0, total)
        val expected = startValue + (target - startValue) * elapsed.toDouble() / total
        val behind = ceil(expected - done - 1e-9).toInt()
        // One unit of slack: targets are not spread perfectly evenly across a week.
        return if (behind <= 1 && today <= end) Pace.OnPace else Pace.Behind(behind.coerceAtLeast(1))
    }
}
