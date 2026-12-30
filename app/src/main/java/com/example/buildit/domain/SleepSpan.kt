package com.example.buildit.domain

import java.time.Duration
import java.time.LocalTime

/** Hours slept between a bed time and a wake time, both "HH:mm". Bed time may be before midnight. */
object SleepSpan {
    const val MAX_HOURS = 16f

    fun hours(bed: String, wake: String): Float {
        val minutes = Duration.between(LocalTime.parse(bed), LocalTime.parse(wake)).toMinutes()
        val overNight = if (minutes < 0) minutes + 24 * 60 else minutes
        return (overNight / 60f).coerceAtMost(MAX_HOURS)
    }
}
