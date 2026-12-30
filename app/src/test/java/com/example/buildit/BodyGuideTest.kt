package com.example.buildit

import com.example.buildit.domain.ActivityLevel
import com.example.buildit.domain.BodyGuide
import com.example.buildit.domain.CalorieAdvice.Fit
import com.example.buildit.domain.WaterGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyGuideTest {
    @Test
    fun aModeratelyActiveManLosingWeight() {
        val advice = BodyGuide.calories(true, 30, 175, 80f, 72f, ActivityLevel.MODERATE)!!
        assertEquals(2711, advice.maintenance)
        assertEquals(2300, advice.level)
        assertEquals(Fit.CLOSE, advice.fit)
    }

    @Test
    fun aSmallNeedNeverGoesBelow2000AndSaysSo() {
        val advice = BodyGuide.calories(false, 30, 160, 60f, 55f, ActivityLevel.LOW)!!
        assertEquals(2000, advice.level)
        assertEquals(Fit.PLAN_IS_MORE, advice.fit)
    }

    @Test
    fun aLargeNeedSaysThePlanIsLess() {
        val advice = BodyGuide.calories(true, 25, 190, 95f, null, ActivityLevel.HIGH)!!
        assertEquals(2300, advice.level)
        assertEquals(Fit.PLAN_IS_LESS, advice.fit)
    }

    @Test
    fun noAdviceForChildrenOrMissingDetails() {
        assertNull(BodyGuide.calories(true, 17, 175, 70f, null, ActivityLevel.LIGHT))
        assertNull(BodyGuide.calories(true, 30, null, 70f, null, ActivityLevel.LIGHT))
        assertNull(BodyGuide.calories(true, 30, 175, 70f, null, null))
    }

    @Test
    fun beingActiveAddsWater() {
        assertEquals(10, WaterGoal.suggestedGlasses(true, 80f, ActivityLevel.LIGHT))
        assertEquals(12, WaterGoal.suggestedGlasses(true, 80f, ActivityLevel.HIGH))
    }
}
