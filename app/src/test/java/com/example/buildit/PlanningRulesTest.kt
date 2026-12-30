package com.example.buildit

import com.example.buildit.domain.FreeBlock
import com.example.buildit.domain.FreeTime
import com.example.buildit.domain.LinkedGoals
import com.example.buildit.domain.PlannedTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanningRulesTest {
    private val monday = LocalDate.of(2027, 1, 4)
    private val evening = listOf(FreeBlock(1, "18:00", "20:00"))

    @Test
    fun warnsOnlyOutsideFreeTimeThatWasFilledIn() {
        assertFalse(FreeTime.isOutside(monday, "18:30", 60, evening))
        assertTrue(FreeTime.isOutside(monday, "19:30", 60, evening))
        assertFalse(FreeTime.isOutside(monday.plusDays(1), "05:00", 60, evening))
        assertFalse(FreeTime.isOutside(monday, "05:00", 60, emptyList()))
    }

    @Test
    fun offersTheNearestSlotThatIsFreeAndOverlapsNothing() {
        val gym = PlannedTask("gym", "18:00", 45, "Gym")
        assertEquals("18:45", FreeTime.nearestSlot(monday, listOf(gym), null, "18:00", 30, evening))
        assertEquals("18:00", FreeTime.nearestSlot(monday, listOf(gym), "gym", "17:00", 45, evening))
        assertNull(FreeTime.nearestSlot(monday, listOf(gym), null, "18:00", 100, evening))
    }

    @Test
    fun weightGoalsWorkForLosingAndGaining() {
        assertTrue(LinkedGoals.weightReached(90f, 80f, 80f))
        assertFalse(LinkedGoals.weightReached(90f, 80.5f, 80f))
        assertFalse(LinkedGoals.weightReached(50f, 54f, 55f))
        assertTrue(LinkedGoals.weightReached(50f, 55f, 55f))
        assertFalse(LinkedGoals.weightReached(90f, null, 80f))
    }

    @Test
    fun stepGoalsNeedThreeDaysAndUseTheLastSeven() {
        assertFalse(LinkedGoals.stepsReached(listOf(20_000, 20_000), 8000))
        assertTrue(LinkedGoals.stepsReached(listOf(8000, 9000, 8500), 8000))
        assertEquals(9000, LinkedGoals.recentSteps(listOf(1) + List(7) { 9000 }))
    }
}
