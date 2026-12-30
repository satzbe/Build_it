package com.example.buildit.data

import android.content.Context
import androidx.room.withTransaction
import com.example.buildit.data.db.AppMetadataEntity
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.data.db.PlanDayEntity
import com.example.buildit.data.db.PlanDayJson
import com.example.buildit.data.db.PlanEntity
import com.example.buildit.data.db.PlanTaskEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream

/** Loads the plan that ships with the app. All of it or nothing: a stopped import leaves no half plan. */
class PlanImporter(
    private val database: BuildItDatabase,
    private val context: Context,
    private val openAsset: (String) -> InputStream = { context.assets.open(it) }
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun importIfNeeded() {
        database.withTransaction {
            if (database.metadataDao().getMetadata("imported") == "true") return@withTransaction

            val raw = openAsset("plan_library.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val library = PlanLibraryParser.parse(raw)
            database.planDao().insertPlan(
                PlanEntity(library.start, library.end.take(4), library.start, library.end, "imported", raw)
            )
            openAsset("plan_days.json").bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine()?.trim() ?: break
                    if (line.isEmpty() || line == "[" || line == "]") continue
                    importDay(json.decodeFromString<PlanDayJson>(line.removeSuffix(",")))
                }
            }
            database.metadataDao().setMetadata(AppMetadataEntity("imported", "true"))
        }
    }

    private suspend fun importDay(day: PlanDayJson) {
        database.planDao().insertDay(PlanDayEntity(day.date, day.warmup ?: false, day.need))
        database.planDao().insertTasks(day.tasks.map { task ->
            PlanTaskEntity(
                date = day.date,
                id = task.id,
                at = task.at,
                min = task.min,
                title = task.title,
                sub = task.sub,
                stepsJson = json.encodeToString(task.steps),
                kind = task.kind,
                studyMin = task.studyMin,
                dsa = task.dsa,
                sql = task.sql,
                meal = task.meal
            )
        })
    }
}
