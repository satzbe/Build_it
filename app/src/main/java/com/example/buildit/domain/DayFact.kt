package com.example.buildit.domain

import java.time.LocalDate
import kotlin.math.roundToInt

/** Everything the screens need to know about one day. Built in one place so all screens agree. */
data class DayFact(
    val date: LocalDate,
    val hasPlan: Boolean,
    val isWarmup: Boolean,
    val isTimeOff: Boolean,
    val isGood: Boolean,
    val ticks: Int,
    val totals: GrandTotals,
    val strength: Int,
    val weight: Float? = null,
    val waist: Float? = null,
    val spendingPaise: Long = 0,
    val skippedTitles: List<String> = emptyList(),
    val mealSummary: DayMealSummary? = null,
    val steps: Int? = null,
    val waterGlasses: Int? = null,
    val sleepHours: Float? = null,
    val stepGoalMet: Boolean = false
)

data class PeriodStats(
    val goodDays: Int,
    val strength: Int,
    val studyMin: Int,
    val dsa: Int,
    val sql: Int,
    val averageWeight: Float?,
    val averageWaist: Float?,
    val weightChange: Float?,
    val spendingPaise: Long,
    val bestDay: LocalDate?,
    val mostSkipped: String?,
    /** Averages over the days that were filled in. A day left empty is missing, never 0. */
    val averageSteps: Int? = null,
    val averageWater: Float? = null,
    val averageSleep: Float? = null,
    val stepDays: Int = 0
) {
    companion object {
        /** Warm-up days are never part of totals. */
        fun of(facts: List<DayFact>): PeriodStats {
            val days = facts.filter { !it.isWarmup }
            val weights = days.filter { it.weight != null }.sortedBy { it.date }.map { it.weight!! }
            val waists = days.mapNotNull { it.waist }
            return PeriodStats(
                goodDays = days.count { it.isGood },
                strength = days.sumOf { it.strength },
                studyMin = days.sumOf { it.totals.totalStudyMin },
                dsa = days.sumOf { it.totals.totalDsa },
                sql = days.sumOf { it.totals.totalSql },
                averageWeight = weights.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
                averageWaist = waists.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
                weightChange = if (weights.size >= 2) weights.last() - weights.first() else null,
                spendingPaise = days.sumOf { it.spendingPaise },
                bestDay = days.filter { it.ticks > 0 }.maxByOrNull { it.ticks }?.date,
                mostSkipped = days.flatMap { it.skippedTitles }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
                averageSteps = days.mapNotNull { it.steps }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                averageWater = days.mapNotNull { it.waterGlasses }.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
                averageSleep = days.mapNotNull { it.sleepHours }.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
                stepDays = days.count { it.stepGoalMet }
            )
        }

        /** Average of the last 7 days ending on each weighed day. Missing days are a gap, never 0. */
        fun sevenDayAverage(points: List<Pair<LocalDate, Float>>): List<Pair<LocalDate, Float>> = points.map { (date, _) ->
            date to points.filter { it.first > date.minusDays(7) && it.first <= date }.map { it.second }.average().toFloat()
        }
    }
}
