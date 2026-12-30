package com.example.buildit.domain

import java.time.LocalDate

object GoalRules {
    /**
     * "Why this matters" is a nudge, so it shows only when an unfinished goal is slipping: its quarter
     * is over, or it is this quarter and a target of the quarter is behind.
     */
    fun showWhy(completed: Boolean, quarter: QuarterTarget, today: LocalDate, quarterIsBehind: Boolean): Boolean = when {
        completed -> false
        today > quarter.end -> true
        else -> today >= quarter.start && quarterIsBehind
    }

    /** Rewards earned and not yet celebrated, by the number of good days they need. */
    fun newRewards(goodDays: Int, rewardDays: List<Int>, seen: Set<Int>): List<Int> =
        rewardDays.filter { it <= goodDays && it !in seen }.sorted()
}
