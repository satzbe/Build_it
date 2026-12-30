package com.example.buildit.domain

import com.example.buildit.domain.PlanEdits.toTask
import com.example.buildit.domain.PlanEdits.with
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

enum class RenewalMode {
    /** Week 1 of the new plan is week 1 of the old one. */
    START_OVER,

    /** Repeats the last 13 full weeks of the old plan, for someone already at that level. */
    KEEP_GOING
}

/** Copies one year's plan into the next. Weekdays always match, so a Monday task stays on Mondays. */
object PlanRenewal {
    private const val CYCLE_WEEKS = 13

    /** Right after the old plan, or today if that has already passed. */
    fun defaultStart(oldEnd: LocalDate, today: LocalDate): LocalDate = maxOf(oldEnd.plusDays(1), today)

    fun endFor(start: LocalDate): LocalDate = LocalDate.of(start.year, 12, 31)

    fun sourceDate(
        date: LocalDate,
        newStart: LocalDate,
        oldStart: LocalDate,
        oldEnd: LocalDate,
        mode: RenewalMode
    ): LocalDate? {
        val week = ChronoUnit.WEEKS.between(firstWeek(newStart), monday(date))
        val dayOffset = (date.dayOfWeek.value - 1).toLong()
        val firstMonday = monday(oldStart)
        var source = when (mode) {
            RenewalMode.START_OVER -> firstMonday.plusWeeks(week).plusDays(dayOffset)
            RenewalMode.KEEP_GOING -> {
                val lastMonday = monday(oldEnd.plusDays(1)).minusWeeks(1)
                val fullWeeks = ChronoUnit.WEEKS.between(firstMonday, lastMonday) + 1
                val cycle = fullWeeks.coerceIn(1, CYCLE_WEEKS.toLong())
                lastMonday.minusWeeks(cycle - 1).plusWeeks(Math.floorMod(week, cycle)).plusDays(dayOffset)
            }
        }
        while (source > oldEnd) source = source.minusWeeks(1)
        while (source < oldStart) source = source.plusWeeks(1)
        return source.takeIf { it <= oldEnd }
    }

    fun renew(
        oldDays: List<PlannedDay>,
        oldStart: LocalDate,
        oldEnd: LocalDate,
        newStart: LocalDate,
        newEnd: LocalDate,
        mode: RenewalMode,
        edits: List<TaskEdit>
    ): List<PlannedDay> {
        val byDate = oldDays.filter { !it.warmup }.associateBy { it.date }
        val lasting = lastingEdits(edits)
        return generateSequence(newStart) { it.plusDays(1) }.takeWhile { it <= newEnd }.mapNotNull { date ->
            val source = sourceDate(date, newStart, oldStart, oldEnd, mode)?.let { byDate[it] } ?: return@mapNotNull null
            val forDay = lasting[date.dayOfWeek].orEmpty()
            val kept = source.tasks.mapNotNull { task ->
                val edit = forDay.firstOrNull { it.taskId == task.id } ?: return@mapNotNull task
                if (edit.skipped) null else task.with(edit)
            }
            val added = forDay.filter { it.isAdded && !it.skipped }.mapNotNull { it.toTask() }
            source.copy(date = date, tasks = (kept + added).distinctBy { it.id }.sortedBy { it.at })
        }.toList()
    }

    /** Changes made for "every Friday" or "from now on" carry over. One-day changes do not. */
    private fun lastingEdits(edits: List<TaskEdit>): Map<DayOfWeek, List<TaskEdit>> =
        edits.filter { it.scope != EditScope.THIS_DAY }
            .groupBy { it.date.dayOfWeek }
            .mapValues { (_, list) -> list.groupBy { it.taskId }.map { (_, same) -> same.maxBy { it.date } } }

    /** Calendar quarters of the new year. Problem totals come from the new days, so they are reachable. */
    fun quarters(
        old: List<QuarterTarget>,
        newDays: List<PlannedDay>,
        newStart: LocalDate,
        newEnd: LocalDate,
        mode: RenewalMode
    ): List<QuarterTarget> = (1..4).mapNotNull { number ->
        val first = LocalDate.of(newStart.year, number * 3 - 2, 1)
        val last = first.plusMonths(3).minusDays(1)
        val start = maxOf(first, newStart)
        val end = minOf(last, newEnd)
        if (start > end) return@mapNotNull null
        val template = (if (mode == RenewalMode.KEEP_GOING) old.lastOrNull() else old.getOrNull(number - 1) ?: old.lastOrNull())
            ?: return@mapNotNull null
        val oldLength = ChronoUnit.DAYS.between(template.start, template.end) + 1
        val share = ((ChronoUnit.DAYS.between(start, end) + 1).toDouble() / oldLength).coerceAtMost(1.0)
        val tasksSoFar = newDays.filter { it.date <= end }.flatMap { it.tasks }
        QuarterTarget(
            id = "q$number",
            title = "Quarter $number",
            start = start,
            end = end,
            goodDays = (template.goodDays * share).roundToInt(),
            strength = (template.strength * share).roundToInt(),
            dsaTotalByEnd = tasksSoFar.sumOf { it.dsa ?: 0 },
            sqlTotalByEnd = tasksSoFar.sumOf { it.sql ?: 0 }
        )
    }

    /** The Monday of week 1. A year that starts on Friday to Sunday gets a full first week after it. */
    fun firstWeek(start: LocalDate): LocalDate =
        if (start.dayOfWeek <= DayOfWeek.THURSDAY) monday(start) else monday(start).plusWeeks(1)

    private fun monday(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)
}
