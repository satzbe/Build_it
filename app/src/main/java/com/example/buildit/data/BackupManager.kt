package com.example.buildit.data

import android.database.Cursor
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.buildit.data.db.BuildItDatabase
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.time.LocalDate

@Serializable
data class BackupTable(val columns: List<String>, val rows: List<JsonArray>)

@Serializable
data class BackupFile(
    val format: String,
    val version: Int,
    val date: String,
    val settings: UserSettings,
    val tables: Map<String, BackupTable>
)

data class BackupSummary(val date: String, val firstTick: String?, val lastTick: String?, val ticks: Int, val plans: List<String>)

class BackupException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { DAMAGED, NEWER }
}

/**
 * Saves every table by reading the list of tables from the database itself, so a table added in a
 * later version is included without changing this class.
 */
class BackupManager(private val db: BuildItDatabase, private val settings: UserSettingsRepository) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun export(today: LocalDate): String = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        val saved = settings.current().copy(lastBackupDate = today.toString())
        json.encodeToString(
            BackupFile(FORMAT, BuildItDatabase.VERSION, today.toString(), saved, tableNames(sql).associateWith { read(sql, it) })
        )
    }

    /** Checks the whole file before anything is touched. */
    fun parse(text: String): BackupFile {
        val file = runCatching { json.decodeFromString<BackupFile>(text) }.getOrNull() ?: damaged()
        if (file.format != FORMAT) damaged()
        if (file.version > BuildItDatabase.VERSION) throw BackupException(BackupException.Reason.NEWER)
        val valid = REQUIRED.all { !file.tables[it]?.rows.isNullOrEmpty() } &&
            file.tables.values.all { table -> table.rows.all { it.size == table.columns.size && it.all { v -> v is JsonPrimitive } } } &&
            runCatching { LocalDate.parse(file.date) }.isSuccess
        if (!valid) damaged()
        return file
    }

    fun summary(file: BackupFile): BackupSummary {
        val ticks = file.tables["task_ticks"]
        val dateColumn = ticks?.columns?.indexOf("date") ?: -1
        val dates = if (dateColumn < 0) emptyList() else ticks!!.rows.map { (it[dateColumn] as JsonPrimitive).content }.sorted()
        val plans = file.tables.getValue("plans")
        val title = plans.columns.indexOf("title")
        return BackupSummary(file.date, dates.firstOrNull(), dates.lastOrNull(), dates.size, plans.rows.mapNotNull { row ->
            (row.getOrNull(title) as? JsonPrimitive)?.content
        })
    }

    /** One transaction: if any row does not fit, all of the old data is still there. */
    suspend fun restore(file: BackupFile) {
        try {
            db.withTransaction {
                val sql = db.openHelper.writableDatabase
                sql.execSQL("PRAGMA defer_foreign_keys = ON")
                val names = tableNames(sql)
                names.forEach { sql.execSQL("DELETE FROM `$it`") }
                names.forEach { name -> file.tables[name]?.let { insert(sql, name, it) } }
                sql.query("PRAGMA foreign_key_check").use { if (it.count > 0) damaged() }
                // Read it back the way the app will, so an unreadable plan is refused here.
                db.planDao().getPlans().ifEmpty { damaged() }.forEach {
                    PlanLibraryParser.parse(it.libraryJson)
                    LocalDate.parse(it.start)
                    LocalDate.parse(it.end)
                    db.metadataDao().getMetadata(PlanCustom.key(it.id))?.let(PlanCustom::decode)
                }
            }
        } catch (e: BackupException) {
            throw e
        } catch (e: Exception) {
            throw BackupException(BackupException.Reason.DAMAGED)
        }
        // The phone decides whether it has asked for notifications, never the file.
        settings.update { current -> file.settings.copy(notificationAsked = current.notificationAsked) }
    }

    private fun insert(sql: SupportSQLiteDatabase, name: String, table: BackupTable) {
        // Column names come from the file, so only names this table really has are used.
        val known = sql.query("PRAGMA table_info(`$name`)").use { c ->
            generateSequence { if (c.moveToNext()) c.getString(c.getColumnIndexOrThrow("name")) else null }.toSet()
        }
        val used = table.columns.withIndex().filter { it.value in known }
        if (used.isEmpty()) return
        val statement = "INSERT INTO `$name` (${used.joinToString { "`${it.value}`" }}) VALUES (${used.joinToString { "?" }})"
        table.rows.forEach { row -> sql.execSQL(statement, used.map { value(row[it.index] as JsonPrimitive) }.toTypedArray()) }
    }

    private fun value(v: JsonPrimitive): Any? = when {
        v is JsonNull -> null
        v.isString -> v.content
        else -> v.longOrNull ?: v.doubleOrNull ?: damaged()
    }

    private fun read(sql: SupportSQLiteDatabase, name: String): BackupTable = sql.query("SELECT * FROM `$name`").use { c ->
        BackupTable(c.columnNames.toList(), buildList {
            while (c.moveToNext()) add(JsonArray((0 until c.columnCount).map { i ->
                when (c.getType(i)) {
                    Cursor.FIELD_TYPE_NULL -> JsonNull
                    Cursor.FIELD_TYPE_INTEGER -> JsonPrimitive(c.getLong(i))
                    Cursor.FIELD_TYPE_FLOAT -> JsonPrimitive(c.getDouble(i))
                    else -> JsonPrimitive(c.getString(i))
                }
            }))
        })
    }

    private fun tableNames(sql: SupportSQLiteDatabase): List<String> =
        sql.query("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name").use { c ->
            generateSequence { if (c.moveToNext()) c.getString(0) else null }.toList()
        }.filter { it != "room_master_table" && it != "android_metadata" && !it.startsWith("sqlite_") }

    private fun damaged(): Nothing = throw BackupException(BackupException.Reason.DAMAGED)

    private companion object {
        const val FORMAT = "buildit-backup"
        val REQUIRED = listOf("plans", "plan_days", "plan_tasks")
    }
}
