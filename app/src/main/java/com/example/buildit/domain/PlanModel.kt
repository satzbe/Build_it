package com.example.buildit.domain

import java.time.LocalDate

data class PlannedTask(
    val id: String,
    val at: String,
    val min: Int,
    val title: String,
    val sub: String? = null,
    val steps: List<String> = emptyList(),
    val kind: String? = null,
    val studyMin: Int? = null,
    val dsa: Int? = null,
    val sql: Int? = null,
    val meal: String? = null
) {
    val isStrength: Boolean get() = kind == "strength"
}

data class PlannedDay(
    val date: LocalDate,
    val tasks: List<PlannedTask>,
    val need: Int = 6,
    val warmup: Boolean = false
)

enum class EditScope(val key: String) {
    THIS_DAY("day"), FUTURE("future"), WEEKDAY("weekday");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: THIS_DAY
    }
}

/** A user's change to one task on one day. The imported plan itself is never changed. */
data class TaskEdit(
    val date: LocalDate,
    val taskId: String,
    val at: String? = null,
    val min: Int? = null,
    val title: String? = null,
    val sub: String? = null,
    val skipped: Boolean = false,
    val isAdded: Boolean = false,
    val scope: EditScope = EditScope.THIS_DAY
)

object PlanEdits {
    fun apply(tasks: List<PlannedTask>, edits: List<TaskEdit>): List<PlannedTask> {
        val byId = edits.associateBy { it.taskId }
        val changed = tasks.mapNotNull { task ->
            val edit = byId[task.id] ?: return@mapNotNull task
            if (edit.skipped) null else task.with(edit)
        }
        val known = tasks.map { it.id }.toSet()
        val added = edits.filter { it.isAdded && !it.skipped && it.taskId !in known }.mapNotNull { it.toTask() }
        return (changed + added).sortedBy { it.at }
    }

    /** Dates that an edit made on [from] applies to. Days before [from] are never touched. */
    fun datesFor(scope: EditScope, from: LocalDate, planEnd: LocalDate): List<LocalDate> = when (scope) {
        EditScope.THIS_DAY -> listOf(from)
        EditScope.FUTURE -> generateSequence(from) { it.plusDays(1) }.takeWhile { it <= planEnd }.toList()
        EditScope.WEEKDAY -> generateSequence(from) { it.plusWeeks(1) }.takeWhile { it <= planEnd }.toList()
    }

    /** The first other task that overlaps this time, or null. */
    fun overlap(tasks: List<PlannedTask>, taskId: String?, at: String, min: Int): PlannedTask? {
        val start = minuteOfDay(at)
        val end = start + min
        return tasks.firstOrNull {
            it.id != taskId && minuteOfDay(it.at) < end && minuteOfDay(it.at) + it.min > start
        }
    }

    fun minuteOfDay(at: String): Int = at.substringBefore(':').toInt() * 60 + at.substringAfter(':').toInt()

    internal fun PlannedTask.with(edit: TaskEdit) = copy(
        at = edit.at ?: at,
        min = edit.min ?: min,
        title = edit.title ?: title,
        sub = edit.sub ?: sub
    )

    internal fun TaskEdit.toTask(): PlannedTask? {
        return PlannedTask(id = taskId, at = at ?: return null, min = min ?: return null, title = title ?: return null, sub = sub)
    }
}
