package com.example.buildit

import com.example.buildit.domain.SleepSpan
import org.junit.Assert.assertEquals
import org.junit.Test

class SleepSpanTest {
    @Test
    fun aNightAcrossMidnight() = assertEquals(7.5f, SleepSpan.hours("23:30", "07:00"), 0.001f)

    @Test
    fun bedTimeAfterMidnight() = assertEquals(6f, SleepSpan.hours("01:00", "07:00"), 0.001f)

    @Test
    fun theSameTimeIsNoSleep() = assertEquals(0f, SleepSpan.hours("07:00", "07:00"), 0.001f)

    @Test
    fun veryLongSpansAreCapped() = assertEquals(16f, SleepSpan.hours("08:00", "07:00"), 0.001f)
}
