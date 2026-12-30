package com.example.buildit.domain

/** Tick counts come from the plan's own rules, so a later year can use different ones. */
class GoodDayCalculator(
    private val normalTicks: Int = 6,
    private val warmupTicks: Int = 2
) {
    fun isGoodDay(
        isWarmup: Boolean,
        tickedTaskIds: Set<String>,
        busyDayTaskIds: Set<String>
    ): Boolean {
        if (isWarmup) return tickedTaskIds.size >= warmupTicks
        // The busy-day tasks always count, so switching modes never takes a good day away.
        val allBusyTicked = busyDayTaskIds.isNotEmpty() && tickedTaskIds.containsAll(busyDayTaskIds)
        return tickedTaskIds.size >= normalTicks || allBusyTicked
    }
}
