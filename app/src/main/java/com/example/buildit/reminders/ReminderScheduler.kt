package com.example.buildit.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.buildit.data.PlanRepository
import com.example.buildit.data.UserSettingsRepository
import com.example.buildit.domain.Reminder
import com.example.buildit.domain.ReminderPlanner
import com.example.buildit.domain.ReminderStyle
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDateTime

/**
 * Sets exact alarms for the next 48 hours. Every call removes the old alarms first, so there is never
 * a duplicate or one left over from an earlier plan.
 */
class ReminderScheduler(
    context: Context,
    private val repository: PlanRepository,
    private val settings: UserSettingsRepository,
    private val clock: Clock
) {
    private val appContext = context.applicationContext
    private val alarms = appContext.getSystemService(AlarmManager::class.java)
    private val saved = appContext.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    suspend fun reschedule() = mutex.withLock {
        saved.getStringSet(KEYS, emptySet()).orEmpty().forEach { key ->
            PendingIntent.getBroadcast(appContext, 0, intent(key), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let { alarms.cancel(it); it.cancel() }
        }
        val upcoming = upcoming()
        saved.edit().putStringSet(KEYS, upcoming.map { it.key }.toSet()).commit()
        upcoming.forEach { set(it.at, intent(it.key, it)) }
    }

    suspend fun upcoming(): List<Reminder> {
        val style = settings.current().reminders
        if (style == ReminderStyle.OFF) return emptyList()
        val now = LocalDateTime.now(clock)
        val alarmIds = repository.extras.alarmTasks()
        val reminders = repository.days(now.toLocalDate(), now.toLocalDate().plusDays(2))
            .filter { it.hasPlan && !it.isTimeOff }
            .flatMap { day ->
                ReminderPlanner.forDay(
                    day.date, day.tasks, day.ticks.filterValues { it.done }.keys, style, day.plan.library.lastReminder?.at, alarmIds
                )
            }
        return ReminderPlanner.upcoming(reminders, now)
    }

    fun snooze(original: Intent, minutes: Long) {
        val key = "snooze/" + (original.getStringExtra(EXTRA_KEY) ?: return)
        set(LocalDateTime.now(clock).plusMinutes(minutes), intent(key).putExtras(original).putExtra(EXTRA_KEY, key))
    }

    fun sendTestIn(minutes: Long, alarm: Boolean = false) =
        set(LocalDateTime.now(clock).plusMinutes(minutes), intent(if (alarm) TEST_ALARM_KEY else TEST_KEY))

    private fun set(at: LocalDateTime, intent: Intent) {
        val pending = PendingIntent.getBroadcast(appContext, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(clock.zone).toInstant().toEpochMilli(), pending)
    }

    private fun intent(key: String, reminder: Reminder? = null) = Intent(appContext, ReminderReceiver::class.java)
        .setAction(ACTION_SHOW)
        // The address makes each alarm different from the others.
        .setData(Uri.fromParts("buildit", key, null))
        .putExtra(EXTRA_KEY, key)
        .putExtra(EXTRA_DATE, reminder?.date?.toString())
        .putExtra(EXTRA_ENDED, reminder?.endedTaskId)
        .putExtra(EXTRA_NEXT, reminder?.nextTaskId)

    companion object {
        const val ACTION_SHOW = "com.example.buildit.SHOW_REMINDER"
        const val EXTRA_KEY = "key"
        const val EXTRA_DATE = "date"
        const val EXTRA_ENDED = "ended"
        const val EXTRA_NEXT = "next"
        const val TEST_KEY = "test"
        const val TEST_ALARM_KEY = "test/alarm/"
        private const val KEYS = "alarm_keys"
    }
}
