package com.example.buildit.data

import com.example.buildit.domain.PlanRenewal
import com.example.buildit.domain.QuarterTarget
import com.example.buildit.domain.RenewalMode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Moves the dated parts of a plan library to a new year. Meals, workouts, shopping and rewards are
 * copied unchanged. Last year's must-finish items are not: they belong to that year.
 */
object LibraryRenewal {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** "Keep going" keeps only the last goal; "start over" moves every goal with its week. */
    fun carryStepGoals(goals: List<StepGoalJson>, oldStart: LocalDate, newStart: LocalDate, mode: RenewalMode): List<StepGoalJson> {
        if (mode == RenewalMode.KEEP_GOING) return goals.takeLast(1).map { it.copy(from = newStart.toString()) }
        val weeks = ChronoUnit.WEEKS.between(oldStart.with(DayOfWeek.MONDAY), PlanRenewal.firstWeek(newStart))
        fun move(date: String) = LocalDate.parse(date).plusWeeks(weeks).toString()
        return goals.mapIndexed { i, goal -> goal.copy(from = if (i == 0) newStart.toString() else move(goal.from)) }
    }

    fun renew(
        raw: String,
        oldStart: LocalDate,
        newStart: LocalDate,
        newEnd: LocalDate,
        quarters: List<QuarterTarget>,
        mode: RenewalMode
    ): String {
        val old = json.decodeFromString<PlanLibraryJson>(raw)
        val weeks = ChronoUnit.WEEKS.between(oldStart.with(DayOfWeek.MONDAY), PlanRenewal.firstWeek(newStart))
        fun move(date: String) = LocalDate.parse(date).plusWeeks(weeks).toString()

        val stepGoals = carryStepGoals(old.stepGoals, oldStart, newStart, mode)
        val targets = old.weeklyTargets?.let {
            if (mode == RenewalMode.KEEP_GOING) it.copy(untilJune30 = it.afterJune30) else it
        }
        val dietBreak = old.dietBreak?.takeIf { mode == RenewalMode.START_OVER }
            ?.let { it.copy(from = move(it.from), to = move(it.to)) }

        val changes = mapOf<String, JsonElement>(
            "start" to JsonPrimitive(newStart.toString()),
            "end" to JsonPrimitive(newEnd.toString()),
            "stepGoals" to json.encodeToJsonElement(stepGoals),
            "weeklyTargets" to (targets?.let { json.encodeToJsonElement(it) } ?: JsonNull),
            "quarters" to json.encodeToJsonElement(quarters.map {
                QuarterJson(it.id, it.title, it.start.toString(), it.end.toString(), it.dsaTotalByEnd, it.sqlTotalByEnd, it.goodDays, it.strength)
            }),
            "dietBreak" to (dietBreak?.let { json.encodeToJsonElement(it) } ?: JsonNull),
            "dates" to json.encodeToJsonElement(emptyList<String>())
        )
        return json.encodeToString(JsonObject(json.parseToJsonElement(raw).jsonObject + changes))
    }
}
