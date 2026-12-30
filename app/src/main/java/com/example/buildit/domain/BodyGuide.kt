package com.example.buildit.domain

import kotlin.math.abs
import kotlin.math.roundToInt

enum class ActivityLevel(val key: String, val factor: Float, val extraGlasses: Int) {
    LOW("low", 1.2f, 0),
    LIGHT("light", 1.375f, 0),
    MODERATE("moderate", 1.55f, 1),
    HIGH("high", 1.725f, 2);

    companion object {
        fun of(key: String?): ActivityLevel? = entries.firstOrNull { it.key == key }
    }
}

/** [maintenance] is the estimate for keeping the same weight. [level] is one of the plan's three. */
data class CalorieAdvice(val maintenance: Int, val level: Int, val fit: Fit) {
    enum class Fit { CLOSE, PLAN_IS_MORE, PLAN_IS_LESS }
}

/**
 * General starting points for a healthy adult, not medical advice. Calories use the Mifflin-St Jeor
 * equation times an activity factor, less a small amount when the goal weight is lower.
 */
object BodyGuide {
    const val ADULT_AGE = 18
    const val MIN_SLEEP_HOURS = 7
    private val LEVELS = listOf(2300, 2150, 2000)
    private const val LOSS_KCAL = 400
    private const val TOLERANCE = 100

    /** Null until age, height, weight and activity are known, and under [ADULT_AGE]. */
    fun calories(
        male: Boolean?, age: Int?, heightCm: Int?, weightKg: Float?, goalKg: Float?, activity: ActivityLevel?
    ): CalorieAdvice? {
        if (age == null || age < ADULT_AGE || heightCm == null || weightKg == null || activity == null) return null
        // Halfway between the two constants when the user has not said.
        val constant = when (male) { true -> 5f; false -> -161f; null -> -78f }
        val maintenance = ((10 * weightKg + 6.25f * heightCm - 5 * age + constant) * activity.factor).roundToInt()
        val target = if (goalKg != null && goalKg < weightKg) maintenance - LOSS_KCAL else maintenance
        val level = LEVELS.minBy { abs(it - target) }
        val fit = when {
            level - target > TOLERANCE -> CalorieAdvice.Fit.PLAN_IS_MORE
            target - level > TOLERANCE -> CalorieAdvice.Fit.PLAN_IS_LESS
            else -> CalorieAdvice.Fit.CLOSE
        }
        return CalorieAdvice(maintenance, level, fit)
    }
}
