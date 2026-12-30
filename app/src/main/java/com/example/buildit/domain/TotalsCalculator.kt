package com.example.buildit.domain

data class TaskTotalInfo(
    val studyMin: Int = 0,
    val dsa: Int = 0,
    val sql: Int = 0,
    val isTicked: Boolean = false,
    val isWarmup: Boolean = false,
    val dsaCorrection: Int? = null,
    val sqlCorrection: Int? = null
)

data class GrandTotals(
    val totalStudyMin: Int,
    val totalDsa: Int,
    val totalSql: Int
)

class TotalsCalculator {
    fun calculateTotals(tasks: List<TaskTotalInfo>): GrandTotals {
        val counted = tasks.filter { it.isTicked && !it.isWarmup }
        return GrandTotals(
            totalStudyMin = counted.sumOf { it.studyMin },
            totalDsa = counted.sumOf { it.dsaCorrection ?: it.dsa },
            totalSql = counted.sumOf { it.sqlCorrection ?: it.sql }
        )
    }
}
