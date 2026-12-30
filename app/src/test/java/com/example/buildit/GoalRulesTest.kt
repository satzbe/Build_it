package com.example.buildit

import com.example.buildit.domain.GoalRules
import com.example.buildit.domain.QuarterTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalRulesTest {
    private fun d(text: String) = LocalDate.parse(text)
    private val quarter = QuarterTarget("q1", "Quarter 1", d("2027-01-04"), d("2027-03-31"), 70, 35, 46, 24)

    @Test fun whyShowsOnlyWhenAnUnfinishedGoalSlips() {
        assertFalse("on pace", GoalRules.showWhy(false, quarter, d("2027-02-01"), quarterIsBehind = false))
        assertTrue("behind", GoalRules.showWhy(false, quarter, d("2027-02-01"), quarterIsBehind = true))
        assertFalse("finished", GoalRules.showWhy(true, quarter, d("2027-02-01"), quarterIsBehind = true))
        assertFalse("not started", GoalRules.showWhy(false, quarter, d("2026-12-29"), quarterIsBehind = true))
        assertTrue("quarter over", GoalRules.showWhy(false, quarter, d("2027-04-01"), quarterIsBehind = false))
    }

    @Test fun aRewardIsNewOnlyOnceItIsEarnedAndNotSeen() {
        val rewards = listOf(60, 30, 100)
        assertEquals(emptyList<Int>(), GoalRules.newRewards(29, rewards, emptySet()))
        assertEquals(listOf(30, 60), GoalRules.newRewards(60, rewards, emptySet()))
        assertEquals(listOf(60), GoalRules.newRewards(60, rewards, setOf(30)))
    }
}
