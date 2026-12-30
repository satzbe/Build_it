package com.example.buildit.domain

import java.time.LocalDate
import java.time.LocalTime

enum class DayPart { MORNING, AFTERNOON, EVENING }

/** Which greeting fits the time of day. */
fun dayPart(time: LocalTime): DayPart = when (time.hour) {
    in 4..11 -> DayPart.MORNING
    in 12..16 -> DayPart.AFTERNOON
    else -> DayPart.EVENING
}

/** First day of the calendar quarter that [date] is in. */
fun quarterStart(date: LocalDate): LocalDate = LocalDate.of(date.year, (date.monthValue - 1) / 3 * 3 + 1, 1)
