package com.example.buildit.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PlanLibraryJson(
    val start: String = "2027-01-04",
    val end: String = "2027-12-31",
    val rules: LibraryRulesJson = LibraryRulesJson(),
    val busyDay: List<BusyDayTaskJson> = emptyList(),
    val lastReminder: LastReminderJson? = null,
    val stepGoals: List<StepGoalJson> = emptyList(),
    val weeklyTargets: WeeklyTargetsJson? = null,
    val quarters: List<QuarterJson> = emptyList(),
    val sundayPrep: List<String> = emptyList(),
    val shoppingForTwo: List<ShoppingJson> = emptyList(),
    val rewards: List<RewardJson> = emptyList(),
    val workouts: Map<String, WorkoutJson> = emptyMap(),
    val dietBreak: DietBreakJson? = null,
    val defaultMealLevel: Int = 2300,
    val meals: Map<String, List<MealOptionJson>> = emptyMap()
)

@Serializable
data class LibraryRulesJson(
    val goodDayTicks: Int = 6,
    val busyDayTicks: Int = 3,
    val runBreaksAfterMissedDays: Int = 2,
    val minKcalLevel: Int = 2000
)

@Serializable
data class BusyDayTaskJson(
    val id: String,
    val at: String,
    val min: Int,
    val title: String,
    val sub: String? = null,
    val studyMin: Int? = null,
    val weekendTitle: String? = null,
    val weekendMin: Int? = null
)

@Serializable
data class LastReminderJson(
    val at: String,
    val title: String
)

@Serializable
data class StepGoalJson(
    val from: String,
    val steps: Int
)

@Serializable
data class WeeklyTargetsJson(
    val untilJune30: TargetValuesJson = TargetValuesJson(),
    val afterJune30: TargetValuesJson = TargetValuesJson()
)

@Serializable
data class TargetValuesJson(
    val goodDays: Int = 0,
    val strength: Int = 0,
    val stepDays: Int = 0,
    val studyHours: Int = 0,
    val dsa: Int = 0,
    val sql: Int = 0
)

@Serializable
data class QuarterJson(
    val id: String,
    val title: String,
    val start: String,
    val end: String,
    val dsaTotalByEnd: Int = 0,
    val sqlTotalByEnd: Int = 0,
    val goodDays: Int = 0,
    val strengthSessions: Int = 0,
    val mustFinish: List<MustFinishJson> = emptyList()
)

@Serializable
data class MustFinishJson(val id: String, val title: String)

@Serializable
data class ShoppingJson(val level: Int, val items: List<String> = emptyList())

@Serializable
data class RewardJson(val goodDays: Int, val title: String)

@Serializable
data class WorkoutJson(val title: String, val steps: List<String> = emptyList())

@Serializable
data class DietBreakJson(val from: String, val to: String, val note: String)

@Serializable
data class MealOptionJson(
    val level: Int,
    val summary: String,
    val items: List<String> = emptyList(),
    val kcal: Int = 0,
    val proteinG: Int = 0
)

object PlanLibraryParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(raw: String): PlanLibraryJson = json.decodeFromString<PlanLibraryJson>(raw)
}
