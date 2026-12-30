package com.example.buildit.data

import androidx.room.withTransaction
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.data.db.PlanDayEntity
import com.example.buildit.data.db.PlanDayJson
import com.example.buildit.data.db.PlanEntity
import com.example.buildit.data.db.PlanTaskJson
import com.example.buildit.domain.PlanEdits
import com.example.buildit.domain.PlannedTask
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Saves a plan as a file, checks a file back in, and adds it as a later year. */
class PlanFileStore(
    private val db: BuildItDatabase,
    private val plans: suspend () -> List<PlanInfo>,
    private val today: () -> LocalDate,
    private val invalidatePlans: () -> Unit,
    private val changed: suspend () -> Unit
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun export(planId: String): String {
        val plan = plans().first { it.id == planId }
        val from = plan.start.toString()
        val to = plan.end.toString()
        val tasks = db.planDao().getTasksInRange(from, to).groupBy { it.date }
        val edits = db.userPlanEditDao().getEditsInRange(from, to).groupBy { it.date }
        val days = db.planDao().getDaysInRange(from, to).filter { !it.warmup }.map { day ->
            val list = PlanEdits.apply(tasks[day.date].orEmpty().map(PlanMapping::toTask), edits[day.date].orEmpty().map(PlanMapping::toEdit)).map { PlanMapping.withMyWorkout(it, plan) }
            PlanDayJson(day.date, null, day.need, list.map {
                PlanTaskJson(it.id, it.at, it.min, it.title, it.sub, it.steps, it.kind, it.studyMin, it.dsa, it.sql, it.meal)
            })
        }.filter { it.tasks.isNotEmpty() }
        return PlanFile(title = plan.title, library = plan.library, days = days).encode()
    }

    /** Checks a plan file and moves it to start after the last plan. Nothing is saved yet. */
    suspend fun read(text: String): PlanFile {
        val last = plans().last()
        val file = PlanFile.parse(text, plans().first().original)
        return file.startingFrom(maxOf(last.end.plusDays(1), today()))
    }

    suspend fun add(file: PlanFile) {
        require(LocalDate.parse(file.days.first().date) > plans().last().end) { "The new plan must start after the last one" }
        val id = file.library.start
        db.withTransaction {
            db.planDao().insertPlan(PlanEntity(id, file.title, id, file.library.end, "file", json.encodeToString(PlanLibraryJson.serializer(), file.library)))
            file.days.forEach { day ->
                db.planDao().insertDay(PlanDayEntity(day.date, warmup = false, need = day.need))
                db.planDao().insertTasks(day.tasks.map {
                    PlanMapping.toEntity(LocalDate.parse(day.date), PlannedTask(it.id, it.at, it.min, it.title, it.sub, it.steps, it.kind, it.studyMin, it.dsa, it.sql, it.meal))
                })
            }
        }
        invalidatePlans()
        changed()
    }
}
