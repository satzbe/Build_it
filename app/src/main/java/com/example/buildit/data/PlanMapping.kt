package com.example.buildit.data

import com.example.buildit.data.db.PlanTaskEntity
import com.example.buildit.data.db.UserPlanEditEntity
import com.example.buildit.domain.EditScope
import com.example.buildit.domain.PlannedTask
import com.example.buildit.domain.TaskEdit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Turns task and edit rows into the plain shapes the app works with, and back. */
internal object PlanMapping {
    private val json = Json { ignoreUnknownKeys = true }

    /** A workout the user rewrote replaces the plan's text in the sessions that use it. */
    fun withMyWorkout(task: PlannedTask, plan: PlanInfo): PlannedTask {
        plan.custom.workouts.forEach { (key, mine) ->
            val before = plan.original.workouts[key]?.title ?: return@forEach
            if (task.title.startsWith(before)) return task.copy(title = mine.title, steps = mine.steps)
        }
        return task
    }

    fun toTask(e: PlanTaskEntity) = PlannedTask(
        e.id, e.at, e.min, e.title, e.sub,
        runCatching { json.decodeFromString<List<String>>(e.stepsJson) }.getOrDefault(emptyList()),
        e.kind, e.studyMin, e.dsa, e.sql, e.meal
    )

    fun toEntity(date: LocalDate, t: PlannedTask) = PlanTaskEntity(
        date.toString(), t.id, t.at, t.min, t.title, t.sub, json.encodeToString(t.steps), t.kind, t.studyMin, t.dsa, t.sql, t.meal
    )

    fun toEdit(e: UserPlanEditEntity) = TaskEdit(
        LocalDate.parse(e.date), e.taskId, e.newAt, e.newMin, e.newTitle, e.newSub, e.skipped, e.isAdded, EditScope.of(e.scope)
    )
}
