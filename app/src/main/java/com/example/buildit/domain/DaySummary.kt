package com.example.buildit.domain

data class DayMealInfo(val kcal: Int, val proteinG: Int)

/** Food for one day, with ticked meals added up against the day's plan. Missing meals stay null, never 0. */
data class DayMealSummary(
    val caloriesPlanned: Int,
    val caloriesTicked: Int,
    val proteinPlanned: Int,
    val proteinTicked: Int
)

class DayMealCalculator {
    fun sum(meals: List<Pair<DayMealInfo, Boolean>>): DayMealSummary? {
        if (meals.isEmpty()) return null
        val ticked = meals.filter { it.second }.map { it.first }
        return DayMealSummary(
            caloriesPlanned = meals.sumOf { it.first.kcal },
            caloriesTicked = ticked.sumOf { it.kcal },
            proteinPlanned = meals.sumOf { it.first.proteinG },
            proteinTicked = ticked.sumOf { it.proteinG }
        )
    }
}
