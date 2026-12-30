package com.example.buildit.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * The user's own goals for one week or one month, beside the plan's quarter goals. The key is kept
 * where a quarter goal keeps its quarter. They are not carried into the next week, month or year.
 */
object ShortGoals {
    private const val WEEK = "week:"
    private const val MONTH = "month:"

    fun weekKey(date: LocalDate): String = WEEK + date.with(DayOfWeek.MONDAY)
    fun monthKey(date: LocalDate): String = MONTH + YearMonth.from(date)
    fun isShort(key: String?): Boolean = key != null && (key.startsWith(WEEK) || key.startsWith(MONTH))

    /** True when there is at least one goal and all are ticked. */
    fun allDone(completed: List<Boolean>): Boolean = completed.isNotEmpty() && completed.all { it }
}
