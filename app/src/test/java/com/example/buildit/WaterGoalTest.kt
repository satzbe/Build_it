package com.example.buildit

import com.example.buildit.data.UserSettings
import com.example.buildit.domain.WaterGoal
import org.junit.Assert.assertEquals
import org.junit.Test

class WaterGoalTest {
    @Test
    fun withoutWeightTheSexSetsTheGoal() {
        assertEquals(8, WaterGoal.suggestedGlasses(male = true, weightKg = null))
        assertEquals(7, WaterGoal.suggestedGlasses(male = false, weightKg = null))
        assertEquals(8, WaterGoal.suggestedGlasses(male = null, weightKg = null))
    }

    @Test
    fun aHeavierBodyRaisesTheGoalInWholeGlasses() {
        assertEquals(10, WaterGoal.suggestedGlasses(male = true, weightKg = 80f))
        assertEquals(8, WaterGoal.suggestedGlasses(male = false, weightKg = 60f))
    }

    @Test
    fun theGoalIsCapped() {
        assertEquals(14, WaterGoal.suggestedGlasses(male = true, weightKg = 200f))
    }

    @Test
    fun aChosenGoalWinsOverTheSuggestion() {
        assertEquals(10, UserSettings().waterGoal(80f))
        assertEquals(6, UserSettings(waterGoalGlasses = 6, waterGoalManual = true).waterGoal(80f))
        // A goal changed before this setting existed stays.
        assertEquals(12, UserSettings(waterGoalGlasses = 12).waterGoal(80f))
    }
}
