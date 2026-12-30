package com.example.buildit.data

import androidx.room.withTransaction
import com.example.buildit.data.db.AppMetadataEntity
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.domain.DayJournal
import com.example.buildit.domain.FreeBlock
import com.example.buildit.domain.MoneyBook
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate

/**
 * Smaller things the user keeps: free time, interests, ticked prep items, next year's goals and money.
 * Each is one row of app_metadata, so backups include them.
 */
class ExtrasStore(private val db: BuildItDatabase, private val changed: suspend () -> Unit) {
    private val json = Json { ignoreUnknownKeys = true }
    private val texts = ListSerializer(String.serializer())
    private val blocks = ListSerializer(FreeBlock.serializer())

    private suspend fun <T> read(key: String, serializer: KSerializer<T>, empty: T): T =
        db.metadataDao().getMetadata(key)?.let { json.decodeFromString(serializer, it) } ?: empty

    private suspend fun <T> update(key: String, serializer: KSerializer<T>, empty: T, change: (T) -> T) {
        db.withTransaction {
            val new = change(read(key, serializer, empty))
            db.metadataDao().setMetadata(AppMetadataEntity(key, json.encodeToString(serializer, new)))
        }
        changed()
    }

    suspend fun freeBlocks(): List<FreeBlock> = read("free_time", blocks, emptyList())
    suspend fun updateFreeBlocks(change: (List<FreeBlock>) -> List<FreeBlock>) = update("free_time", blocks, emptyList(), change)

    suspend fun interests(): List<String> = read("interests", texts, emptyList())
    suspend fun updateInterests(change: (List<String>) -> List<String>) = update("interests", texts, emptyList(), change)

    suspend fun prepTicks(monday: LocalDate): Set<String> = read("prep:$monday", texts, emptyList()).toSet()
    suspend fun togglePrep(monday: LocalDate, item: String) =
        update("prep:$monday", texts, emptyList()) { if (item in it) it - item else it + item }

    suspend fun nextGoals(year: Int): List<String> = read("next_goals:$year", texts, emptyList())
    suspend fun saveNextGoals(year: Int, goals: List<String>) = update("next_goals:$year", texts, emptyList()) { goals }

    suspend fun journal(date: LocalDate): DayJournal = read("journal:$date", DayJournal.serializer(), DayJournal())
    suspend fun updateJournal(date: LocalDate, change: (DayJournal) -> DayJournal) =
        update("journal:$date", DayJournal.serializer(), DayJournal(), change)

    /** Tasks that ring like an alarm when they start, on every day that has them. */
    suspend fun alarmTasks(): Set<String> = read("alarm_tasks", texts, emptyList()).toSet()
    suspend fun setAlarmTask(taskId: String, on: Boolean) =
        update("alarm_tasks", texts, emptyList()) { if (on) (it - taskId) + taskId else it - taskId }

    suspend fun money(): MoneyBook = read("money", MoneyBook.serializer(), MoneyBook())
    suspend fun updateMoney(change: (MoneyBook) -> MoneyBook) = update("money", MoneyBook.serializer(), MoneyBook(), change)
}
