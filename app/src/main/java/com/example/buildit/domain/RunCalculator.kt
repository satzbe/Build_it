package com.example.buildit.domain

import java.time.LocalDate

class RunCalculator {
    /**
     * Good days going back from [today]. One missed day does not break the run, two in a row do.
     * Time off is skipped: it neither counts nor breaks. The run continues from one yearly plan
     * into the next. [firstDay] is the first real day of the first plan.
     */
    fun calculateRun(
        today: LocalDate,
        firstDay: LocalDate,
        isTimeOff: (LocalDate) -> Boolean = { false },
        isGoodDay: (LocalDate) -> Boolean
    ): Int {
        var run = if (today >= firstDay && isGoodDay(today)) 1 else 0
        var misses = 0
        var date = today.minusDays(1)
        while (date >= firstDay) {
            when {
                isGoodDay(date) -> {
                    run++
                    misses = 0
                }
                isTimeOff(date) -> Unit
                else -> if (++misses >= 2) return run
            }
            date = date.minusDays(1)
        }
        return run
    }
}
