package com.example.buildit.data

import com.example.buildit.domain.RenewalMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** A good-day rule from a date on, so changing it never changes a day that has passed. */
@Serializable
data class TicksFrom(val from: String, val ticks: Int)

@Serializable
data class QuarterNumbers(val goodDays: Int, val strength: Int, val dsa: Int, val sql: Int)

/**
 * The user's own changes to one plan's rules, targets, meals and lists. Stored beside the imported
 * plan, never inside it, so the original can always come back. Empty or null means "as the plan says".
 */
@Serializable
data class PlanCustom(
    val goodDayTicks: List<TicksFrom> = emptyList(),
    val stepGoals: List<StepGoalJson>? = null,
    val weeklyTargets: WeeklyTargetsJson? = null,
    val quarters: Map<String, QuarterNumbers> = emptyMap(),
    val rewards: List<RewardJson>? = null,
    val sundayPrep: List<String>? = null,
    val shopping: Map<Int, List<String>> = emptyMap(),
    val meals: Map<String, List<MealOptionJson>> = emptyMap(),
    val workouts: Map<String, WorkoutJson> = emptyMap()
) {
    fun applyTo(base: PlanLibraryJson): PlanLibraryJson = base.copy(
        stepGoals = stepGoals ?: base.stepGoals,
        weeklyTargets = weeklyTargets ?: base.weeklyTargets,
        quarters = base.quarters.map { q ->
            quarters[q.id]?.let { q.copy(goodDays = it.goodDays, strengthSessions = it.strength, dsaTotalByEnd = it.dsa, sqlTotalByEnd = it.sql) } ?: q
        },
        rewards = rewards ?: base.rewards,
        sundayPrep = sundayPrep ?: base.sundayPrep,
        shoppingForTwo = base.shoppingForTwo.map { list -> shopping[list.level]?.let { list.copy(items = it) } ?: list },
        meals = base.meals + meals,
        workouts = base.workouts + workouts
    )

    fun ticksFor(date: LocalDate, planDefault: Int): Int =
        goodDayTicks.filter { LocalDate.parse(it.from) <= date }.maxByOrNull { it.from }?.ticks ?: planDefault

    fun withTicks(from: LocalDate, ticks: Int): PlanCustom {
        val value = ticks.coerceIn(MIN_TICKS, MAX_TICKS)
        return copy(goodDayTicks = goodDayTicks.filter { it.from < from.toString() } + TicksFrom(from.toString(), value))
    }

    /** What moves on to next year. Dated targets do not: the new year has its own dates. */
    fun carriedTo(newStart: LocalDate, oldStart: LocalDate, mode: RenewalMode): PlanCustom {
        val latest = goodDayTicks.maxByOrNull { it.from }
        return copy(
            goodDayTicks = latest?.let { listOf(TicksFrom(newStart.toString(), it.ticks)) }.orEmpty(),
            stepGoals = stepGoals?.let { LibraryRenewal.carryStepGoals(it, oldStart, newStart, mode) },
            quarters = emptyMap()
        )
    }

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        const val MIN_TICKS = 1
        const val MAX_TICKS = 12
        private val json = Json { ignoreUnknownKeys = true }
        fun decode(text: String): PlanCustom = json.decodeFromString(serializer(), text)
        fun key(planId: String) = "custom:$planId"
    }
}

/**
 * Keeps calorie edits safe. The plan's lightest day at the 2000 level is the floor: no edit may
 * take a day's meals below it.
 */
object MealRules {
    private const val LOWEST_LEVEL = 2000

    private fun daySums(meals: Map<String, List<MealOptionJson>>): Map<Pair<String, Int>, Int> =
        meals.entries.flatMap { (key, options) -> options.map { Triple(key.substringBefore('.'), it.level, it.kcal) } }
            .groupBy({ it.first to it.second }, { it.third })
            .mapValues { it.value.sum() }

    fun floor(original: Map<String, List<MealOptionJson>>): Int =
        daySums(original).filterKeys { it.second == LOWEST_LEVEL }.values.minOrNull() ?: LOWEST_LEVEL

    /** True if no day ends up both below the floor and below what the original already had. */
    fun allowed(original: Map<String, List<MealOptionJson>>, changed: Map<String, List<MealOptionJson>>): Boolean {
        val floor = floor(original)
        val before = daySums(original)
        return daySums(changed).all { (day, sum) -> day.second >= LOWEST_LEVEL && sum >= minOf(floor, before[day] ?: floor) }
    }
}
