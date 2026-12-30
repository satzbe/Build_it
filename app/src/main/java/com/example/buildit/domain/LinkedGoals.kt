package com.example.buildit.domain

/** Goals that tick themselves. [category] is what is saved with the goal. */
enum class GoalLink(val category: String) {
    MANUAL("must_finish"), WEIGHT("weight"), STEPS("steps");

    companion object {
        fun of(category: String) = entries.firstOrNull { it.category == category } ?: MANUAL
    }
}

object LinkedGoals {
    const val STEP_DAYS = 7
    const val MIN_STEP_DAYS = 3

    /** Direction comes from the start weight: above the target means losing, below means gaining. */
    fun weightReached(start: Float?, latest: Float?, target: Float): Boolean = when {
        latest == null -> false
        start != null && start < target -> latest >= target
        else -> latest <= target
    }

    /** Average of the last days that have steps. Too few days is not enough to say. */
    fun recentSteps(filled: List<Int>): Int? =
        filled.takeLast(STEP_DAYS).takeIf { it.size >= MIN_STEP_DAYS }?.average()?.toInt()

    fun stepsReached(filled: List<Int>, target: Int): Boolean = (recentSteps(filled) ?: 0) >= target
}
