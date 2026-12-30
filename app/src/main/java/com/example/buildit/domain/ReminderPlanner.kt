package com.example.buildit.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

enum class ReminderStyle(val key: String) {
    ALL("all"), KEY_ONES("key"), OFF("off");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: KEY_ONES
    }
}

/**
 * [endedTaskId] is the task that should be finished by now, [nextTaskId] the one coming up.
 * Both are set when the two reminders were joined into one.
 */
data class Reminder(
    val key: String,
    val at: LocalDateTime,
    val date: LocalDate,
    val endedTaskId: String? = null,
    val nextTaskId: String? = null
)

object ReminderPlanner {
    const val MINUTES_BEFORE = 10L
    const val JOIN_WITHIN_MINUTES = 15L
    const val HOURS_AHEAD = 48L
    const val ALARM_MARK = "/alarm/"
    private val keyIds = setOf("train", "learn", "prep", "close")

    fun isKeyTask(task: PlannedTask, isFirst: Boolean): Boolean =
        isFirst || task.id in keyIds || task.isStrength || task.dsa != null || task.sql != null

    fun forDay(
        date: LocalDate,
        tasks: List<PlannedTask>,
        tickedIds: Set<String>,
        style: ReminderStyle,
        lastReminderAt: String?,
        alarmIds: Set<String> = emptySet()
    ): List<Reminder> {
        if (style == ReminderStyle.OFF || tasks.isEmpty()) return emptyList()
        val sorted = tasks.sortedBy { it.at }
        val chosen = sorted.filterIndexed { i, task -> style == ReminderStyle.ALL || isKeyTask(task, i == 0) }
            .filter { it.id !in tickedIds }
        val result = mutableListOf<Reminder>()
        chosen.forEachIndexed { i, task ->
            val start = date.atTime(LocalTime.parse(task.at))
            val end = start.plusMinutes(task.min.toLong())
            val previousEnd = chosen.getOrNull(i - 1)?.let { date.atTime(LocalTime.parse(it.at)).plusMinutes(it.min.toLong()) }
            if (previousEnd == null || !joins(previousEnd, start)) {
                result += Reminder("$date/before/${task.id}", start.minusMinutes(MINUTES_BEFORE), date, nextTaskId = task.id)
            }
            val next = chosen.getOrNull(i + 1)
            val nextJoins = next != null && joins(end, date.atTime(LocalTime.parse(next.at)))
            result += Reminder("$date/after/${task.id}", end, date, endedTaskId = task.id, nextTaskId = if (nextJoins) next!!.id else null)
        }
        // An alarm rings at the start time, whether or not the task is one of the key ones.
        sorted.filter { it.id in alarmIds && it.id !in tickedIds }.forEach {
            result += Reminder("$date$ALARM_MARK${it.id}", date.atTime(LocalTime.parse(it.at)), date, nextTaskId = it.id)
        }
        lastReminderAt?.let { result += Reminder("$date/last", date.atTime(LocalTime.parse(it)), date) }
        return result.sortedBy { it.at }
    }

    /** Only what is still ahead, and never more than 48 hours. */
    fun upcoming(reminders: List<Reminder>, now: LocalDateTime): List<Reminder> =
        reminders.filter { it.at > now && it.at <= now.plusHours(HOURS_AHEAD) }.distinctBy { it.key }

    private fun joins(end: LocalDateTime, nextStart: LocalDateTime): Boolean =
        ChronoUnit.MINUTES.between(end, nextStart) in 0..JOIN_WITHIN_MINUTES
}
