package com.example.buildit.domain

import java.time.LocalDate
import kotlin.math.abs

/** Kind words for Today. There is none for falling behind. */
sealed interface Cheer {
    data object GoodDay : Cheer
    data class FewMoreTicks(val left: Int) : Cheer
    data object WeekDone : Cheer
    data class WeekPush(val left: Int) : Cheer
    data object QuarterDone : Cheer
    data object OwnWeekGoalsDone : Cheer
    data object OwnMonthGoalsDone : Cheer

    /** Any real move towards the goal weight is a win. */
    data class WeightMoved(val from: Float, val now: Float, val left: Float) : Cheer
    data class WeightReached(val from: Float, val now: Float, val early: Boolean) : Cheer
}

object Cheers {
    const val DEFAULT_WEEK_TARGET = 5
    private const val NEARLY = 2
    private const val REAL_MOVE_KG = 0.5f

    fun day(ticks: Int, need: Int, isGood: Boolean): Cheer? = when {
        isGood -> Cheer.GoodDay
        need - ticks in 1..NEARLY && ticks > 0 -> Cheer.FewMoreTicks(need - ticks)
        else -> null
    }

    fun week(goodDays: Int, target: Int): Cheer? = when {
        target <= 0 -> null
        goodDays >= target -> Cheer.WeekDone
        target - goodDays <= NEARLY && goodDays > 0 -> Cheer.WeekPush(target - goodDays)
        else -> null
    }

    fun quarter(goodDays: Int, target: Int): Cheer? = if (target in 1..goodDays) Cheer.QuarterDone else null

    /** Works for losing and for gaining. Reaching the goal before its date is a bigger win. */
    fun weight(start: Float?, goal: Float?, latest: Float?, today: LocalDate, goalDate: LocalDate?): Cheer? {
        if (start == null || goal == null || latest == null || abs(start - goal) < REAL_MOVE_KG) return null
        val losing = goal < start
        val moved = if (losing) start - latest else latest - start
        val reached = if (losing) latest <= goal else latest >= goal
        return when {
            reached -> Cheer.WeightReached(start, latest, early = goalDate != null && today < goalDate)
            moved >= REAL_MOVE_KG -> Cheer.WeightMoved(start, latest, abs(latest - goal))
            else -> null
        }
    }

    /** The same quote all day, a different one tomorrow. */
    fun quoteIndex(date: LocalDate, count: Int): Int = date.toEpochDay().mod(count.toLong()).toInt()
}
