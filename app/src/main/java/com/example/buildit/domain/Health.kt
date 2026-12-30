package com.example.buildit.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** The kinds of data read from Health Connect. Each one works on its own. */
enum class HealthType { STEPS, DISTANCE, EXERCISE, SLEEP, WEIGHT, HEART_RATE, RESTING_HEART_RATE, BLOOD_PRESSURE, CALORIES }

/** [CARDIO] covers walking, running and cycling. */
enum class ExerciseKind { STRENGTH, CARDIO, OTHER }

@Serializable
data class ExerciseSession(val kind: ExerciseKind, val minutes: Int)

/** What other apps recorded for one day. Null means no data, which is never shown as 0. */
data class HealthDay(
    val date: LocalDate,
    val steps: Long? = null,
    val distanceM: Double? = null,
    val kcalBurned: Double? = null,
    val sleepHours: Float? = null,
    val weightKg: Float? = null,
    val heartRate: Long? = null,
    val restingHeartRate: Long? = null,
    val systolic: Int? = null,
    val diastolic: Int? = null,
    val exercises: List<ExerciseSession> = emptyList()
)

/** Whether a recorded exercise session does today's training task. */
object ExerciseMatch {
    const val MIN_MINUTES = 20

    fun trainingTask(tasks: List<PlannedTask>): PlannedTask? = tasks.firstOrNull { wanted(it.kind) != null }

    /** True when a long enough session of the right type was recorded. */
    fun fits(task: PlannedTask, sessions: List<ExerciseSession>): Boolean =
        sessions.any { it.minutes >= MIN_MINUTES && it.kind == wanted(task.kind) }

    private fun wanted(taskKind: String?): ExerciseKind? = when (taskKind) {
        "strength" -> ExerciseKind.STRENGTH
        "cardio", "walk" -> ExerciseKind.CARDIO
        else -> null
    }
}
