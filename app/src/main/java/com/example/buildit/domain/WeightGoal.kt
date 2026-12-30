package com.example.buildit.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Where the dashed weight target line starts and ends inside the shown days, in kilograms. */
data class WeightGoalLine(val fromDate: LocalDate, val fromKg: Float, val toDate: LocalDate, val toKg: Float)

object WeightGoal {
    /**
     * The dashed target line, clipped to the shown days.
     * With a goal date after [anchor], it runs from the start weight on [anchor] to the goal weight on the goal date.
     * Without a goal date it slopes across the shown days. A goal date on or before [anchor] is shown flat at the goal.
     */
    fun line(
        startWeightKg: Float?,
        goalWeightKg: Float?,
        goalDate: LocalDate?,
        anchor: LocalDate,
        shownStart: LocalDate,
        shownEnd: LocalDate
    ): WeightGoalLine? {
        if (goalWeightKg == null) return null
        val startKg = startWeightKg ?: goalWeightKg
        if (goalDate == null) return WeightGoalLine(shownStart, startKg, shownEnd, goalWeightKg)
        if (goalDate <= anchor) return WeightGoalLine(shownStart, goalWeightKg, shownEnd, goalWeightKg)
        val fromDay = maxOf(shownStart, anchor)
        val toDay = minOf(shownEnd, goalDate)
        if (fromDay > toDay) return null
        val totalDays = ChronoUnit.DAYS.between(anchor, goalDate).toFloat()
        fun kgOn(day: LocalDate) =
            startKg + (goalWeightKg - startKg) * (ChronoUnit.DAYS.between(anchor, day) / totalDays)
        return WeightGoalLine(fromDay, kgOn(fromDay), toDay, kgOn(toDay))
    }
}
