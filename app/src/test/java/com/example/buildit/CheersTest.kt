package com.example.buildit

import com.example.buildit.domain.Cheer
import com.example.buildit.domain.Cheers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CheersTest {
    private val march = LocalDate.of(2027, 3, 1)
    private val june = LocalDate.of(2027, 6, 30)

    @Test
    fun aPartialLossIsAWinAndReachingEarlyIsMore() {
        assertEquals(Cheer.WeightMoved(110f, 102f, 2f), Cheers.weight(110f, 100f, 102f, march, june))
        // Still a win after the date has passed.
        assertEquals(Cheer.WeightMoved(110f, 102f, 2f), Cheers.weight(110f, 100f, 102f, june.plusDays(5), june))
        assertEquals(Cheer.WeightReached(110f, 98f, early = true), Cheers.weight(110f, 100f, 98f, march, june))
        assertEquals(Cheer.WeightReached(110f, 100f, early = false), Cheers.weight(110f, 100f, 100f, june, june))
        assertEquals(Cheer.WeightReached(50f, 56f, early = false), Cheers.weight(50f, 55f, 56f, march, null))
    }

    @Test
    fun nothingIsSaidAboutWeightGoingTheOtherWayOrMissingNumbers() {
        assertNull(Cheers.weight(110f, 100f, 111f, march, june))
        assertNull(Cheers.weight(110f, 100f, 109.8f, march, june))
        assertNull(Cheers.weight(null, 100f, 100f, march, june))
        assertNull(Cheers.weight(110f, null, 100f, march, june))
    }

    @Test
    fun encouragesWhenClose() {
        assertEquals(Cheer.FewMoreTicks(2), Cheers.day(4, 6, false))
        assertEquals(Cheer.GoodDay, Cheers.day(6, 6, true))
        assertNull(Cheers.day(1, 6, false))
        assertNull(Cheers.day(0, 2, false))
        assertEquals(Cheer.WeekPush(1), Cheers.week(5, 6))
        assertEquals(Cheer.WeekDone, Cheers.week(6, 6))
        assertNull(Cheers.week(1, 6))
        assertEquals(Cheer.QuarterDone, Cheers.quarter(70, 70))
        assertNull(Cheers.quarter(0, 0))
    }

    @Test
    fun theQuoteChangesEachDayAndComesRound() {
        assertEquals((Cheers.quoteIndex(march, 14) + 1) % 14, Cheers.quoteIndex(march.plusDays(1), 14))
        assertEquals(Cheers.quoteIndex(march, 14), Cheers.quoteIndex(march.plusDays(14), 14))
    }
}
