package com.example.buildit.domain

/**
 * A starting water goal for drinks, in whole glasses. It is a suggestion the user can override.
 *
 * The floor is EFSA's adequate intake (2.5 L men, 2.0 L women, food included), of which about 80%
 * comes from drinks. Heavier people get 30 ml per kg instead, and active people a glass or two more.
 * Both are rules of thumb, and there is a cap.
 */
object WaterGoal {
    const val GLASS_ML = 250
    const val MAX_ML = 3500
    private const val MEN_DRINKS_ML = 2000
    private const val WOMEN_DRINKS_ML = 1600
    private const val ML_PER_KG = 30

    /** [male] is null when the user has not said, which uses the higher floor. */
    fun suggestedGlasses(male: Boolean?, weightKg: Float?, activity: ActivityLevel? = null): Int {
        val floor = if (male == false) WOMEN_DRINKS_ML else MEN_DRINKS_ML
        val byWeight = weightKg?.let { (it * ML_PER_KG).toInt() } ?: 0
        val active = (activity?.extraGlasses ?: 0) * GLASS_ML
        val ml = (maxOf(floor, byWeight) + active).coerceAtMost(MAX_ML)
        return (ml + GLASS_ML - 1) / GLASS_ML
    }

    fun ml(glasses: Int): Int = glasses * GLASS_ML
}
