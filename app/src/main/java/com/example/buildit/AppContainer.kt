package com.example.buildit

import android.content.Context
import com.example.buildit.data.BackupManager
import com.example.buildit.data.PlanImporter
import com.example.buildit.data.PlanRepository
import com.example.buildit.data.UserSettingsRepository
import com.example.buildit.data.db.BuildItDatabase
import com.example.buildit.data.health.HealthConnectSource
import com.example.buildit.data.health.HealthSource
import com.example.buildit.data.health.HealthSync
import com.example.buildit.reminders.ReminderScheduler
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Follows the phone when the time zone changes while the app is running. */
private object PhoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}

class AppContainer(
    context: Context,
    val clock: Clock = PhoneClock,
    database: BuildItDatabase? = null,
    healthSource: HealthSource? = null
) {
    val database: BuildItDatabase = database ?: BuildItDatabase.getDatabase(context.applicationContext)
    val settings = UserSettingsRepository(context.applicationContext)

    private val importer = PlanImporter(this.database, context.applicationContext)
    private val importMutex = Mutex()
    private var imported = false

    val repository = PlanRepository(this.database, settings, clock, ::ensureImported)
    val scheduler = ReminderScheduler(context, repository, settings, clock)
    val backup = BackupManager(this.database, settings)
    val healthConnect = HealthConnectSource(context)
    val health = HealthSync(this.database, healthSource ?: healthConnect, repository, clock)

    private suspend fun ensureImported() = importMutex.withLock {
        if (!imported) {
            importer.importIfNeeded()
            imported = true
        }
    }
}
