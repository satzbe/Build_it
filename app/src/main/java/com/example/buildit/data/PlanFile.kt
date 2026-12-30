package com.example.buildit.data

import com.example.buildit.data.db.PlanDayJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A whole yearly plan as one file the user can change and load for a later year. */
@Serializable
data class PlanFile(
    val format: String = FORMAT,
    val version: Int = 1,
    val title: String,
    val library: PlanLibraryJson,
    val days: List<PlanDayJson>
) {
    /** Moves every date by whole weeks, so weekdays stay, until the first day is on or after [earliest]. */
    fun startingFrom(earliest: LocalDate): PlanFile {
        val first = LocalDate.parse(days.first().date)
        val weeks = Math.floorDiv(ChronoUnit.DAYS.between(first, earliest) + 6, 7L)
        fun move(date: String) = LocalDate.parse(date).plusWeeks(weeks).toString()
        val newDays = days.map { it.copy(date = move(it.date)) }
        // A plan that stops just short of New Year owns the rest of that year, like the built-in one.
        val last = LocalDate.parse(newDays.last().date)
        val yearEnd = LocalDate.of(last.year, 12, 31)
        val end = if (ChronoUnit.DAYS.between(last, yearEnd) <= 7) yearEnd else last
        return copy(
            title = newDays.first().date.take(4),
            days = newDays,
            library = library.copy(
                start = newDays.first().date,
                end = end.toString(),
                stepGoals = library.stepGoals.map { it.copy(from = move(it.from)) },
                quarters = library.quarters.map { it.copy(start = move(it.start), end = move(it.end)) },
                dietBreak = library.dietBreak?.let { it.copy(from = move(it.from), to = move(it.to)) }
            )
        )
    }

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        const val FORMAT = "buildit-plan"
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
        private val time = Regex("([01]\\d|2[0-3]):[0-5]\\d")

        /** Returns the plan, or throws with a short reason. [original] is the built-in plan, for the calorie floor. */
        fun parse(text: String, original: PlanLibraryJson): PlanFile {
            val file = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()
                ?: throw IllegalArgumentException("not a plan file")
            require(file.format == FORMAT && file.version == 1) { "not a plan file" }
            require(file.days.size in 7..400) { "needs 7 to 400 days" }
            val dates = file.days.map { LocalDate.parse(it.date) }
            require(dates.zipWithNext().all { it.first < it.second }) { "dates must be in order, each once" }
            require(ChronoUnit.DAYS.between(dates.first(), dates.last()) < 400) { "longer than a year" }
            file.days.forEach { day ->
                require(day.tasks.size in 1..30) { "${day.date}: 1 to 30 tasks a day" }
                require(day.tasks.map { it.id }.toSet().size == day.tasks.size) { "${day.date}: a task id is used twice" }
                day.tasks.forEach {
                    require(it.id.isNotBlank() && it.title.isNotBlank()) { "${day.date}: a task has no id or title" }
                    require(time.matches(it.at)) { "${day.date}: time must look like 07:30" }
                    require(it.min in 1..600) { "${day.date}: length must be 1 to 600 minutes" }
                }
            }
            file.library.quarters.forEach { LocalDate.parse(it.start); LocalDate.parse(it.end) }
            file.library.stepGoals.forEach { LocalDate.parse(it.from) }
            file.library.dietBreak?.let { LocalDate.parse(it.from); LocalDate.parse(it.to) }
            file.library.lastReminder?.let { require(time.matches(it.at)) { "last reminder time" } }
            file.library.busyDay.forEach { require(time.matches(it.at)) { "busy day time" } }
            require(file.library.defaultMealLevel >= MIN_KCAL && MealRules.allowed(original.meals, file.library.meals)) {
                "meals are below the calorie floor"
            }
                    return file.copy(library = file.library.copy(start = file.days.first().date, end = file.days.last().date))
        }
    }
}
