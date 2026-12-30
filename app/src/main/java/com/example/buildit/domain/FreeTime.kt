package com.example.buildit.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** A stretch of free time on a weekday: 1 is Monday, 7 is Sunday. */
@Serializable
data class FreeBlock(val day: Int, val from: String, val to: String)

object FreeTime {
    private const val STEP_MIN = 5
    private val wholeDay = 5 * 60..23 * 60

    /** A weekday with no blocks was never filled in, so nothing is warned about. */
    fun isOutside(date: LocalDate, at: String, min: Int, blocks: List<FreeBlock>): Boolean {
        val today = blocks.filter { it.day == date.dayOfWeek.value }
        if (today.isEmpty()) return false
        val start = PlanEdits.minuteOfDay(at)
        return today.none { start >= PlanEdits.minuteOfDay(it.from) && start + min <= PlanEdits.minuteOfDay(it.to) }
    }

    /** The start time closest to [at] that fits the free time and overlaps no other task, or null. */
    fun nearestSlot(date: LocalDate, tasks: List<PlannedTask>, taskId: String?, at: String, min: Int, blocks: List<FreeBlock>): String? {
        val wanted = PlanEdits.minuteOfDay(at)
        val ranges = blocks.filter { it.day == date.dayOfWeek.value }
            .map { PlanEdits.minuteOfDay(it.from)..PlanEdits.minuteOfDay(it.to) }
            .ifEmpty { listOf(wholeDay) }
        return ranges.flatMap { range -> (range.first..range.last - min step STEP_MIN).toList() }
            .sortedBy { kotlin.math.abs(it - wanted) }
            .asSequence()
            .map { "%02d:%02d".format(java.util.Locale.ROOT, it / 60, it % 60) }
            .firstOrNull { PlanEdits.overlap(tasks, taskId, it, min) == null }
    }
}
